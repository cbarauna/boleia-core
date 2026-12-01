import { isNetworkError, type Api } from './api';
import { db, getKv, setKv } from './db';
import { AccessRevoked, Offline, getToken } from './session';
import type { PendingProof, ProofKind } from './types';

const SENT_KEY = 'proofsSent';
/** Arquivo que chega ao bucket e não confere tantas vezes seguidas: algo está errado, avisa o motorista. */
export const MAX_ATTEMPTS = 5;

/** Guarda o comprovante no aparelho; ele sai depois das ações, quando houver sinal (ADR-019). */
export async function addProof(
  stopId: string,
  kind: ProofKind,
  file: Blob,
  now: Date = new Date(),
): Promise<PendingProof> {
  const data = await file.arrayBuffer();
  const proof: PendingProof = {
    id: crypto.randomUUID(),
    stopId,
    kind,
    contentType: file.type,
    data,
    sizeBytes: data.byteLength,
    capturedAt: now.toISOString(),
    state: 'pendente',
    attempts: 0,
    createdAt: now.getTime(),
  };
  await (await db()).put('proofs', proof);
  return proof;
}

export async function listProofs(): Promise<PendingProof[]> {
  return (await db()).getAllFromIndex('proofs', 'byCreatedAt');
}

export async function dismissProof(id: string): Promise<void> {
  await (await db()).delete('proofs', id);
}

/** Quantos comprovantes de cada parada o servidor já confirmou (os arquivos já saíram do aparelho). */
export async function sentCounts(): Promise<Record<string, number>> {
  return (await getKv<Record<string, number>>(SENT_KEY)) ?? {};
}

export interface ProofSyncReport {
  sent: number;
  refused: number;
  stoppedBy?: 'offline' | 'revoked';
}

let running: Promise<ProofSyncReport> | undefined;

/**
 * Envia os comprovantes pendentes, um de cada vez, em três passos:
 *
 * 1. pede ao core-api a URL assinada (ENVIADO: já confirmado antes, só apaga do aparelho);
 * 2. envia o arquivo direto ao bucket (PUT na URL);
 * 3. pede ao core-api para conferir. 200: apaga do aparelho.
 *
 * Sem sinal ou servidor com erro: para e tenta na próxima vez. Recusa do core-api (400, 404, 422,
 * limite de comprovantes): marca para o motorista ver. Bucket recusando o PUT (URL vencida) ou
 * conferência com 409 (arquivo não chegou): tenta de novo, até MAX_ATTEMPTS.
 */
export function syncProofs(api: Api): Promise<ProofSyncReport> {
  running ??= doSync(api).finally(() => {
    running = undefined;
  });
  return running;
}

async function doSync(api: Api): Promise<ProofSyncReport> {
  const report: ProofSyncReport = { sent: 0, refused: 0 };
  const pending = (await listProofs()).filter((p) => p.state === 'pendente');

  for (const proof of pending) {
    try {
      const outcome = await sendOne(api, proof);
      if (outcome === 'enviado') report.sent++;
      else if (outcome === 'recusado') report.refused++;
      else if (outcome === 'tentar-depois') continue;
      else return { ...report, stoppedBy: outcome };
    } catch (e) {
      if (e instanceof AccessRevoked) return { ...report, stoppedBy: 'revoked' };
      if (e instanceof Offline || isNetworkError(e)) return { ...report, stoppedBy: 'offline' };
      throw e;
    }
  }
  return report;
}

type Outcome = 'enviado' | 'recusado' | 'tentar-depois' | 'offline' | 'revoked';

async function sendOne(api: Api, proof: PendingProof): Promise<Outcome> {
  let ticket = await api.requestProofUpload(await getToken(api), proof);
  if (ticket.status === 401) {
    ticket = await api.requestProofUpload(await getToken(api, { forceNew: true }), proof);
  }
  if (ticket.status === 401) return 'revoked';
  if (ticket.status >= 500) return 'offline';
  if (ticket.status !== 200) return refuse(proof, ticket.body.error ?? 'Comprovante recusado');
  if (ticket.body.status === 'ENVIADO' || !ticket.body.upload) return confirmed(proof);

  const put = await api.uploadToBucket(ticket.body.upload, proof);
  if (put >= 500) return 'offline';
  if (put < 200 || put >= 300) return retryLater(proof, `O armazenamento recusou o arquivo (HTTP ${put})`);

  const done = await api.completeProof(await getToken(api), proof.id);
  if (done.status === 200) return confirmed(proof);
  if (done.status === 409) return retryLater(proof, done.body.error ?? 'O arquivo não chegou');
  if (done.status === 401) return 'revoked';
  if (done.status >= 500) return 'offline';
  return refuse(proof, done.body.error ?? 'Comprovante recusado');
}

async function confirmed(proof: PendingProof): Promise<Outcome> {
  const store = await db();
  await store.delete('proofs', proof.id);
  const counts = await sentCounts();
  counts[proof.stopId] = (counts[proof.stopId] ?? 0) + 1;
  await setKv(SENT_KEY, counts);
  return 'enviado';
}

async function refuse(proof: PendingProof, message: string): Promise<Outcome> {
  await (await db()).put('proofs', { ...proof, state: 'recusada', message });
  return 'recusado';
}

async function retryLater(proof: PendingProof, message: string): Promise<Outcome> {
  const attempts = proof.attempts + 1;
  if (attempts >= MAX_ATTEMPTS) return refuse({ ...proof, attempts }, message);
  await (await db()).put('proofs', { ...proof, attempts });
  return 'tentar-depois';
}
