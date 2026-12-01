import type { PendingAction, Stop, StopStatus, Trip } from './types';

export interface StopView extends Stop {
  /** A ação já foi registrada no aparelho, mas ainda não chegou ao servidor. */
  waitingSync: boolean;
}

/**
 * O que o motorista vê: a viagem do servidor com as ações ainda na fila já aplicadas.
 * Assim ele segue para a próxima parada sem esperar o sinal voltar.
 */
export function applyPending(trip: Trip, actions: PendingAction[]): StopView[] {
  const pending = actions.filter((a) => a.state === 'pendente');
  return trip.stops.map((stop) => {
    let status: StopStatus = stop.status;
    let waitingSync = false;
    for (const a of pending.filter((p) => p.stopId === stop.id)) {
      waitingSync = true;
      if (status === 'PENDENTE' && a.type === 'CONCLUIR') status = 'CONCLUIDA';
      if (status === 'PENDENTE' && a.type === 'OCORRENCIA') status = 'FALHOU';
    }
    return { ...stop, status, waitingSync };
  });
}

/** Próxima parada pendente, na ordem da rota. */
export function nextStop(stops: StopView[]): StopView | undefined {
  return stops.find((s) => s.status === 'PENDENTE');
}
