import type { ActionResult, PendingAction, PendingProof, PresignedRequest, SessionToken, Trip, UploadTicket } from './types';

/** Resposta HTTP com status de erro. Falha de rede é outra coisa: o fetch lança TypeError. */
export class HttpError extends Error {
  constructor(readonly status: number, message: string) {
    super(message);
  }
}

export interface ActionResponse {
  status: number;
  body: Partial<ActionResult> & { error?: string };
}

export interface ApiResponse<T> {
  status: number;
  body: Partial<T> & { error?: string };
}

export interface Api {
  exchange(code: string): Promise<SessionToken>;
  refresh(token: string): Promise<SessionToken>;
  getTrip(token: string): Promise<Trip>;
  postAction(token: string, action: PendingAction): Promise<ActionResponse>;
  /** Pede a URL assinada para enviar o comprovante direto ao bucket. */
  requestProofUpload(token: string, proof: PendingProof): Promise<ApiResponse<UploadTicket>>;
  /** Envia o arquivo ao bucket (outro endereço, sem o token do Boleia). Devolve o status HTTP. */
  uploadToBucket(upload: PresignedRequest, proof: PendingProof): Promise<number>;
  /** Pede ao core-api para conferir o arquivo no bucket. */
  completeProof(token: string, proofId: string): Promise<ApiResponse<{ status: string }>>;
}

async function json<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const body = await response.json().catch(() => ({}));
    throw new HttpError(response.status, body.error ?? body.message ?? `HTTP ${response.status}`);
  }
  return response.json() as Promise<T>;
}

const auth = (token: string) => ({ Authorization: `Bearer ${token}` });

/**
 * Limite por chamada. Sinal ruim costuma deixar a requisição pendurada em vez de falhar:
 * sem limite, a sincronização ficaria parada e a tela mostraria "Com sinal".
 */
export const REQUEST_TIMEOUT_MS = 15_000;
const timeout = () => AbortSignal.timeout(REQUEST_TIMEOUT_MS);
/** A foto (~300 KB) num 3G fraco leva mais que uma chamada comum. */
export const UPLOAD_TIMEOUT_MS = 90_000;

async function asResponse<T>(response: Response): Promise<ApiResponse<T>> {
  return { status: response.status, body: await response.json().catch(() => ({})) };
}

/** Tempo esgotado ou falha de rede: tratar como "sem sinal". */
export function isNetworkError(e: unknown): boolean {
  return e instanceof TypeError || (e instanceof DOMException && (e.name === 'TimeoutError' || e.name === 'AbortError'));
}

/** Chamadas ao core-api no mesmo endereço da PWA (/v1). */
export const httpApi: Api = {
  async exchange(code) {
    return json(await fetch('/v1/driver/session', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ code }),
      signal: timeout(),
    }));
  },
  async refresh(token) {
    return json(await fetch('/v1/driver/session/refresh', { method: 'POST', headers: auth(token), signal: timeout() }));
  },
  async getTrip(token) {
    return json(await fetch('/v1/driver/trip', { headers: auth(token), signal: timeout() }));
  },
  async postAction(token, a) {
    const response = await fetch('/v1/driver/actions', {
      method: 'POST',
      headers: { ...auth(token), 'Content-Type': 'application/json', 'Idempotency-Key': a.actionId },
      body: JSON.stringify({
        stopId: a.stopId,
        type: a.type,
        occurredAt: a.occurredAt,
        note: a.note,
        receiverName: a.receiverName,
        latitude: a.latitude,
        longitude: a.longitude,
        accuracy: a.accuracy,
      }),
      signal: timeout(),
    });
    return { status: response.status, body: await response.json().catch(() => ({})) };
  },
  async requestProofUpload(token, p) {
    return asResponse(await fetch('/v1/driver/proofs', {
      method: 'POST',
      headers: { ...auth(token), 'Content-Type': 'application/json' },
      body: JSON.stringify({
        id: p.id,
        stopId: p.stopId,
        kind: p.kind,
        contentType: p.contentType,
        sizeBytes: p.sizeBytes,
        capturedAt: p.capturedAt,
      }),
      signal: timeout(),
    }));
  },
  async uploadToBucket(upload, p) {
    const response = await fetch(upload.url, {
      method: upload.method,
      headers: upload.headers,
      body: new Blob([p.data], { type: p.contentType }),
      // A URL assinada já autoriza: nada de cookies nem Referer para o bucket.
      credentials: 'omit',
      referrerPolicy: 'no-referrer',
      signal: AbortSignal.timeout(UPLOAD_TIMEOUT_MS),
    });
    return response.status;
  },
  async completeProof(token, proofId) {
    return asResponse(await fetch(`/v1/driver/proofs/${encodeURIComponent(proofId)}/complete`, {
      method: 'POST',
      headers: auth(token),
      signal: timeout(),
    }));
  },
};
