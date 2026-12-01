import { IDBFactory } from 'fake-indexeddb';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { HttpError, type Api, type ActionResponse } from './api';
import { resetDbForTests, setKv } from './db';
import { enqueue, listActions, sync } from './queue';
import { getToken } from './session';
import type { PendingAction, SessionToken } from './types';
import { applyPending } from './view';

const inMinutes = (m: number): string => new Date(Date.now() + m * 60_000).toISOString();

/** API falsa: cada teste diz o que acontece em cada chamada. */
function fakeApi(overrides: Partial<Api> = {}): Api & { sent: string[] } {
  const sent: string[] = [];
  return {
    sent,
    exchange: vi.fn(async (): Promise<SessionToken> => ({ accessToken: 'novo', expiresAt: inMinutes(15) })),
    refresh: vi.fn(async (): Promise<SessionToken> => ({ accessToken: 'renovado', expiresAt: inMinutes(15) })),
    getTrip: vi.fn(),
    postAction: vi.fn(async (_t: string, a: PendingAction): Promise<ActionResponse> => {
      sent.push(a.actionId);
      return { status: 200, body: { outcome: 'APLICADA' } };
    }),
    requestProofUpload: vi.fn(),
    uploadToBucket: vi.fn(),
    completeProof: vi.fn(),
    ...overrides,
  };
}

beforeEach(async () => {
  await resetDbForTests();
  globalThis.indexedDB = new IDBFactory();
  await setKv('linkCode', 'codigo-do-link');
  await setKv('token', { accessToken: 'valido', expiresAt: inMinutes(10) });
});

describe('fila offline', () => {
  it('envia na ordem em que as ações aconteceram e tira da fila', async () => {
    const a = await enqueue({ stopId: 's1', type: 'INICIAR' }, new Date(1000));
    const b = await enqueue({ stopId: 's1', type: 'CONCLUIR' }, new Date(2000));
    const api = fakeApi();

    expect(await sync(api)).toEqual({ sent: 2, refused: 0 });
    expect(api.sent).toEqual([a.actionId, b.actionId]);
    expect(await listActions()).toEqual([]);
  });

  it('sem sinal: para, guarda tudo e envia quando o sinal volta', async () => {
    await enqueue({ stopId: 's1', type: 'CONCLUIR' });
    await enqueue({ stopId: 's2', type: 'CONCLUIR' });
    const semSinal = fakeApi({ postAction: vi.fn(async () => Promise.reject(new TypeError('Failed to fetch'))) });

    expect(await sync(semSinal)).toEqual({ sent: 0, refused: 0, stoppedBy: 'offline' });
    expect((await listActions()).map((x) => x.state)).toEqual(['pendente', 'pendente']);

    expect(await sync(fakeApi())).toEqual({ sent: 2, refused: 0 });
  });

  it('requisição pendurada que estoura o tempo conta como sem sinal', async () => {
    await enqueue({ stopId: 's1', type: 'CONCLUIR' });
    const lento = fakeApi({
      postAction: vi.fn(async () => Promise.reject(new DOMException('signal timed out', 'TimeoutError'))),
    });
    expect((await sync(lento)).stoppedBy).toBe('offline');
    expect(await listActions()).toHaveLength(1);
  });

  it('servidor com erro 5xx conta como sem sinal e não pula a ação', async () => {
    await enqueue({ stopId: 's1', type: 'CONCLUIR' });
    const api = fakeApi({ postAction: vi.fn(async () => ({ status: 503, body: {} })) });
    expect((await sync(api)).stoppedBy).toBe('offline');
    expect(await listActions()).toHaveLength(1);
  });

  it('conflito (409) fica marcado com o motivo e não é reenviado', async () => {
    await enqueue({ stopId: 's1', type: 'CONCLUIR' });
    const api = fakeApi({
      postAction: vi.fn(async () => ({ status: 409, body: { message: 'A parada já foi registrada como CONCLUIDA' } })),
    });

    expect(await sync(api)).toEqual({ sent: 0, refused: 1 });
    const [action] = await listActions();
    expect(action.state).toBe('conflito');
    expect(action.message).toBe('A parada já foi registrada como CONCLUIDA');

    await sync(api);
    expect(api.postAction).toHaveBeenCalledTimes(1);
  });

  it('token vencido (401): pede outro e reenvia a mesma ação, com a mesma chave', async () => {
    const a = await enqueue({ stopId: 's1', type: 'CONCLUIR' });
    let calls = 0;
    const api = fakeApi({
      postAction: vi.fn(async (_token: string, action: PendingAction) => {
        calls++;
        expect(action.actionId).toBe(a.actionId);
        return calls === 1 ? { status: 401, body: {} } : { status: 200, body: { outcome: 'APLICADA' as const } };
      }),
    });
    expect(await sync(api)).toEqual({ sent: 1, refused: 0 });
    expect(api.refresh).toHaveBeenCalledOnce();
  });

  it('link revogado: para e mantém as ações guardadas no aparelho', async () => {
    await setKv('token', { accessToken: 'vencido', expiresAt: inMinutes(-1) });
    await enqueue({ stopId: 's1', type: 'CONCLUIR' });
    const api = fakeApi({ exchange: vi.fn(async () => Promise.reject(new HttpError(401, 'Link inválido'))) });

    expect((await sync(api)).stoppedBy).toBe('revoked');
    expect((await listActions())[0].state).toBe('pendente');
  });

  it('várias chamadas ao mesmo tempo não enviam a mesma ação duas vezes', async () => {
    await enqueue({ stopId: 's1', type: 'CONCLUIR' });
    const api = fakeApi();
    await Promise.all([sync(api), sync(api), sync(api)]);
    expect(api.postAction).toHaveBeenCalledTimes(1);
  });
});

describe('token do motorista', () => {
  it('usa o token guardado enquanto faltar mais de um minuto', async () => {
    const api = fakeApi();
    expect(await getToken(api)).toBe('valido');
    expect(api.refresh).not.toHaveBeenCalled();
  });

  it('renova quando está perto de vencer', async () => {
    await setKv('token', { accessToken: 'quase', expiresAt: inMinutes(0.5) });
    expect(await getToken(fakeApi())).toBe('renovado');
  });

  it('depois de muito tempo sem sinal (token vencido), troca o código guardado de novo', async () => {
    await setKv('token', { accessToken: 'vencido', expiresAt: inMinutes(-30) });
    const api = fakeApi();
    expect(await getToken(api)).toBe('novo');
    expect(api.exchange).toHaveBeenCalledWith('codigo-do-link');
  });
});

describe('tela', () => {
  it('mostra as ações ainda na fila como feitas, marcadas como aguardando sinal', () => {
    const stop = { sequence: 1, type: 'ENTREGA' as const, status: 'PENDENTE' as const, trackingCode: 'BOL-1',
      customerName: 'X', packages: 1, address: 'Rua', latitude: null, longitude: null };
    const trip = { id: 't', plannedDate: '2026-12-02', status: 'EM_ANDAMENTO' as const,
      stops: [{ ...stop, id: 'a' }, { ...stop, id: 'b', sequence: 2 }] };
    const pendente: PendingAction = { actionId: '1', stopId: 'a', type: 'CONCLUIR', occurredAt: '', state: 'pendente', createdAt: 1 };

    const view = applyPending(trip, [pendente]);
    expect(view.map((s) => [s.status, s.waitingSync])).toEqual([['CONCLUIDA', true], ['PENDENTE', false]]);
  });
});
