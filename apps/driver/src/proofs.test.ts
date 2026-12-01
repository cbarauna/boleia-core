import { IDBFactory } from 'fake-indexeddb';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import type { Api, ApiResponse } from './api';
import { resetDbForTests, setKv } from './db';
import { MAX_ATTEMPTS, addProof, listProofs, sentCounts, syncProofs } from './proofs';
import type { PendingProof, UploadTicket } from './types';

const inMinutes = (m: number): string => new Date(Date.now() + m * 60_000).toISOString();
const jpeg = (bytes: number) => new Blob([new Uint8Array(bytes)], { type: 'image/jpeg' });

const ticket = (p: PendingProof): ApiResponse<UploadTicket> => ({
  status: 200,
  body: {
    proofId: p.id,
    status: 'PENDENTE',
    upload: { url: `https://bucket.teste/${p.id}.jpg`, method: 'PUT', headers: { 'Content-Type': p.contentType }, expiresAt: inMinutes(10) },
  },
});

/** API falsa: por padrão o servidor assina, o bucket aceita e a conferência passa. */
function fakeApi(overrides: Partial<Api> = {}): Api & { log: string[] } {
  const log: string[] = [];
  return {
    log,
    exchange: vi.fn(async () => ({ accessToken: 'novo', expiresAt: inMinutes(15) })),
    refresh: vi.fn(async () => ({ accessToken: 'renovado', expiresAt: inMinutes(15) })),
    getTrip: vi.fn(),
    postAction: vi.fn(),
    requestProofUpload: vi.fn(async (_t: string, p: PendingProof) => {
      log.push(`pedir ${p.kind}`);
      return ticket(p);
    }),
    uploadToBucket: vi.fn(async (u, p: PendingProof) => {
      log.push(`PUT ${u.url} ${p.sizeBytes}`);
      return 200;
    }),
    completeProof: vi.fn(async (_t: string, id: string) => {
      log.push(`confirmar ${id}`);
      return { status: 200, body: { status: 'ENVIADO' } };
    }),
    ...overrides,
  };
}

beforeEach(async () => {
  await resetDbForTests();
  globalThis.indexedDB = new IDBFactory();
  await setKv('linkCode', 'codigo-do-link');
  await setKv('token', { accessToken: 'valido', expiresAt: inMinutes(10) });
});

describe('comprovantes', () => {
  it('pede a URL, envia direto ao bucket, confirma e tira do aparelho', async () => {
    const foto = await addProof('s1', 'FOTO', jpeg(1234));
    const api = fakeApi();

    expect(await syncProofs(api)).toEqual({ sent: 1, refused: 0 });
    expect(api.log).toEqual(['pedir FOTO', `PUT https://bucket.teste/${foto.id}.jpg 1234`, `confirmar ${foto.id}`]);
    expect(await listProofs()).toEqual([]);
    expect(await sentCounts()).toEqual({ s1: 1 });
  });

  it('guarda os bytes e o tipo da imagem no aparelho', async () => {
    const foto = await addProof('s1', 'FOTO', jpeg(10), new Date('2026-12-01T10:00:00Z'));
    expect(foto).toMatchObject({ contentType: 'image/jpeg', sizeBytes: 10, capturedAt: '2026-12-01T10:00:00.000Z', state: 'pendente' });
    expect((await listProofs())[0].data.byteLength).toBe(10);
  });

  it('já confirmado antes (resposta perdida): só apaga do aparelho, sem reenviar o arquivo', async () => {
    await addProof('s1', 'FOTO', jpeg(10));
    const api = fakeApi({
      requestProofUpload: vi.fn(async (_t, p) => ({ status: 200, body: { proofId: p.id, status: 'ENVIADO' as const, upload: null } })),
    });

    expect(await syncProofs(api)).toEqual({ sent: 1, refused: 0 });
    expect(api.uploadToBucket).not.toHaveBeenCalled();
    expect(await listProofs()).toEqual([]);
  });

  it('sem sinal no envio ao bucket: para e guarda para depois', async () => {
    await addProof('s1', 'FOTO', jpeg(10));
    await addProof('s1', 'ASSINATURA', new Blob([new Uint8Array(5)], { type: 'image/png' }));
    const semSinal = fakeApi({ uploadToBucket: vi.fn(async () => Promise.reject(new TypeError('Failed to fetch'))) });

    expect(await syncProofs(semSinal)).toEqual({ sent: 0, refused: 0, stoppedBy: 'offline' });
    expect((await listProofs()).map((p) => p.state)).toEqual(['pendente', 'pendente']);

    expect(await syncProofs(fakeApi())).toEqual({ sent: 2, refused: 0 });
  });

  it('recusa do core-api fica marcada para o motorista ver', async () => {
    await addProof('s1', 'FOTO', jpeg(10));
    const api = fakeApi({
      requestProofUpload: vi.fn(async () => ({ status: 409, body: { error: 'Limite de 6 comprovantes por parada' } })),
    });

    expect(await syncProofs(api)).toEqual({ sent: 0, refused: 1 });
    expect(await listProofs()).toMatchObject([{ state: 'recusada', message: 'Limite de 6 comprovantes por parada' }]);
  });

  it('arquivo que não chegou ao bucket: tenta de novo e desiste depois de algumas vezes', async () => {
    await addProof('s1', 'FOTO', jpeg(10));
    const api = fakeApi({
      completeProof: vi.fn(async () => ({ status: 409, body: { error: 'O arquivo ainda não chegou' } })),
    });

    for (let i = 1; i < MAX_ATTEMPTS; i++) {
      expect(await syncProofs(api)).toEqual({ sent: 0, refused: 0 });
      expect(await listProofs()).toMatchObject([{ state: 'pendente', attempts: i }]);
    }
    expect(await syncProofs(api)).toEqual({ sent: 0, refused: 1 });
    expect(await listProofs()).toMatchObject([{ state: 'recusada', message: 'O arquivo ainda não chegou' }]);
  });

  it('URL vencida (bucket responde 403): tenta no próximo envio com URL nova', async () => {
    await addProof('s1', 'FOTO', jpeg(10));
    const vencida = fakeApi({ uploadToBucket: vi.fn(async () => 403) });

    expect(await syncProofs(vencida)).toEqual({ sent: 0, refused: 0 });
    expect(vencida.completeProof).not.toHaveBeenCalled();

    const api = fakeApi();
    expect(await syncProofs(api)).toEqual({ sent: 1, refused: 0 });
    expect(api.requestProofUpload).toHaveBeenCalledTimes(1);
  });

  it('token vencido: renova e pede de novo', async () => {
    await addProof('s1', 'FOTO', jpeg(10));
    const tokens: string[] = [];
    const api = fakeApi({
      requestProofUpload: vi.fn(async (t: string, p: PendingProof) => {
        tokens.push(t);
        return t === 'valido' ? { status: 401, body: {} } : ticket(p);
      }),
    });

    expect(await syncProofs(api)).toEqual({ sent: 1, refused: 0 });
    expect(tokens).toEqual(['valido', 'renovado']);
  });

  it('servidor com erro: para sem marcar como recusado', async () => {
    await addProof('s1', 'FOTO', jpeg(10));
    const api = fakeApi({ requestProofUpload: vi.fn(async () => ({ status: 502, body: {} })) });

    expect(await syncProofs(api)).toEqual({ sent: 0, refused: 0, stoppedBy: 'offline' });
    expect(await listProofs()).toMatchObject([{ state: 'pendente', attempts: 0 }]);
  });
});
