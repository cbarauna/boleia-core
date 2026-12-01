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

export type ProofKind = 'FOTO' | 'ASSINATURA';

/**
 * Comprovante guardado no aparelho até o servidor confirmar (ADR-019): a foto do canhoto
 * (JPEG reduzido) ou a assinatura (PNG). Vai depois das ações, direto ao bucket.
 */
export interface PendingProof {
  /** UUID gerado no aparelho; pedir a URL de novo com ele não cria outro comprovante. */
  id: string;
  stopId: string;
  kind: ProofKind;
  contentType: string;
  /** Bytes do arquivo (ArrayBuffer: Blob no IndexedDB tem falhas em Safari antigo). */
  data: ArrayBuffer;
  sizeBytes: number;
  /** Quando foi tirada, em ISO 8601 (relógio do aparelho). */
  capturedAt: string;
  /** pendente: aguardando envio; recusada: o servidor recusou e o motorista precisa ver. */
  state: 'pendente' | 'recusada';
  message?: string;
  /** Envios que chegaram ao bucket mas não foram confirmados; desiste depois de alguns. */
  attempts: number;
  createdAt: number;
}

export interface PresignedRequest {
  url: string;
  method: string;
  headers: Record<string, string>;
  expiresAt: string;
}

export interface UploadTicket {
  proofId: string;
  status: 'PENDENTE' | 'ENVIADO';
  upload: PresignedRequest | null;
}
