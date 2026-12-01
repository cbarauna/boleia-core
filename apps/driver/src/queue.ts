import { isNetworkError, type Api } from './api';
import { db } from './db';
import { AccessRevoked, Offline, getToken } from './session';
import type { PendingAction } from './types';

export type NewAction = Omit<PendingAction, 'actionId' | 'state' | 'createdAt' | 'occurredAt'>;

/** Guarda a ação no aparelho antes de qualquer envio: sem sinal, ela espera aqui (ADR-007). */
export async function enqueue(action: NewAction, now: Date = new Date()): Promise<PendingAction> {
  const pending: PendingAction = {
    ...action,
    actionId: crypto.randomUUID(),
    occurredAt: now.toISOString(),
    state: 'pendente',
    createdAt: now.getTime(),
  };
  await (await db()).put('actions', pending);
  return pending;
}

export async function listActions(): Promise<PendingAction[]> {
  return (await db()).getAllFromIndex('actions', 'byCreatedAt');
}

export async function dismiss(actionId: string): Promise<void> {
  await (await db()).delete('actions', actionId);
}

export interface SyncReport {
  sent: number;
  refused: number;
  /** Por que parou antes de enviar tudo, se parou. */
  stoppedBy?: 'offline' | 'revoked';
}

let running: Promise<SyncReport> | undefined;

/**
 * Envia as ações pendentes na ordem em que aconteceram, uma de cada vez.
 *
 * - 200: o servidor aplicou (ou já tinha aplicado: reenvio) e a ação sai da fila.
 * - 409 ou 422: recusada. Fica marcada para o motorista ver o motivo; reenviar não muda nada.
 * - 401: o token venceu; pede outro e tenta de novo uma vez.
 * - Sem sinal, tempo esgotado (15 s) ou servidor com erro: para e tenta na próxima vez, sem perder a ordem.
 *
 * Chamadas simultâneas (botão, evento "online", timer) esperam a mesma execução.
 */
export function sync(api: Api): Promise<SyncReport> {
  running ??= doSync(api).finally(() => {
    running = undefined;
  });
  return running;
}

async function doSync(api: Api): Promise<SyncReport> {
  const report: SyncReport = { sent: 0, refused: 0 };
  const store = await db();
  const pending = (await listActions()).filter((a) => a.state === 'pendente');

  for (const action of pending) {
    try {
      let response = await api.postAction(await getToken(api), action);
      if (response.status === 401) {
        response = await api.postAction(await getToken(api, { forceNew: true }), action);
      }
      if (response.status === 200) {
        await store.delete('actions', action.actionId);
        report.sent++;
      } else if (response.status === 409 || response.status === 422 || response.status === 400) {
        await store.put('actions', {
          ...action,
          state: response.status === 409 ? 'conflito' : 'invalida',
          message: response.body.message ?? response.body.error ?? 'Ação recusada',
        });
        report.refused++;
      } else if (response.status === 401) {
        return { ...report, stoppedBy: 'revoked' };
      } else {
        return { ...report, stoppedBy: 'offline' };
      }
    } catch (e) {
      if (e instanceof AccessRevoked) return { ...report, stoppedBy: 'revoked' };
      if (e instanceof Offline || isNetworkError(e)) return { ...report, stoppedBy: 'offline' };
      throw e;
    }
  }
  return report;
}
