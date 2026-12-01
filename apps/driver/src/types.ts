// Formatos da API do core-api (veja docs/api/openapi.yaml).

export type StopType = 'COLETA' | 'ENTREGA';
export type StopStatus = 'PENDENTE' | 'CONCLUIDA' | 'FALHOU';
export type ActionType = 'INICIAR' | 'CONCLUIR' | 'OCORRENCIA';

export interface Stop {
  id: string;
  sequence: number;
  type: StopType;
  status: StopStatus;
  trackingCode: string;
  customerName: string | null;
  packages: number;
  address: string;
  latitude: number | null;
  longitude: number | null;
}

export interface Trip {
  id: string;
  plannedDate: string;
  status: 'PLANEJADA' | 'EM_ANDAMENTO' | 'FINALIZADA';
  stops: Stop[];
}

export interface SessionToken {
  accessToken: string;
  expiresAt: string;
}

export interface ActionResult {
  actionId: string;
  outcome: 'APLICADA' | 'CONFLITO' | 'INVALIDA';
  message: string;
  stopId: string;
  stopStatus: StopStatus | null;
  shipmentStatus: string | null;
  tripStatus: string;
  replayed: boolean;
}

/** Ação guardada no aparelho até o servidor confirmar (ADR-007). */
export interface PendingAction {
  /** UUID gerado no aparelho; vai como Idempotency-Key. */
  actionId: string;
  stopId: string;
  type: ActionType;
  /** Horário do aparelho, em ISO 8601. */
  occurredAt: string;
  note?: string;
  receiverName?: string;
  latitude?: number;
  longitude?: number;
  accuracy?: number;
  /** pendente: aguardando envio; conflito/invalida: o servidor recusou e o motorista precisa ver. */
  state: 'pendente' | 'conflito' | 'invalida';
  message?: string;
  createdAt: number;
}
