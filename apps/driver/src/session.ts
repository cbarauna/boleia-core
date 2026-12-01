import { HttpError, type Api } from './api';
import { deleteKv, getKv, setKv } from './db';
import type { SessionToken } from './types';

const CODE_KEY = 'linkCode';
const TOKEN_KEY = 'token';

/** O link foi revogado, expirou ou a viagem acabou: só o operador resolve. */
export class AccessRevoked extends Error {}
/** Sem sinal (ou servidor fora do ar): tenta de novo depois. */
export class Offline extends Error {}

/**
 * Lê o código do fragmento da URL (#código), guarda no aparelho e apaga da barra de endereço
 * (ADR-006 e ADR-016). O código fica guardado para pedir um token novo depois de um tempo sem
 * sinal: o token dura 15 minutos e a renovação exige um token ainda válido.
 */
export async function captureCodeFromUrl(location: Location, history: History): Promise<void> {
  const code = location.hash.slice(1);
  if (!code) return;
  await setKv(CODE_KEY, code);
  await deleteKv(TOKEN_KEY); // link novo: o token de uma viagem anterior não serve
  history.replaceState(null, '', location.pathname + location.search);
}

export async function hasCode(): Promise<boolean> {
  return Boolean(await getKv<string>(CODE_KEY));
}

/**
 * Devolve um token válido: o guardado, se ainda tiver mais de um minuto; senão renova;
 * se não der para renovar, troca o código de novo.
 */
export async function getToken(api: Api, options: { forceNew?: boolean } = {}): Promise<string> {
  const saved = await getKv<SessionToken>(TOKEN_KEY);
  const remaining = saved ? new Date(saved.expiresAt).getTime() - Date.now() : 0;
  if (saved && !options.forceNew && remaining > 60_000) return saved.accessToken;

  try {
    let fresh: SessionToken | undefined;
    if (saved && remaining > 5_000) {
      fresh = await api.refresh(saved.accessToken).catch((e) => {
        if (e instanceof HttpError && e.status === 401) return undefined; // tenta o código
        throw e;
      });
    }
    if (!fresh) {
      const code = await getKv<string>(CODE_KEY);
      if (!code) throw new AccessRevoked('Sem link de acesso');
      fresh = await api.exchange(code);
    }
    await setKv(TOKEN_KEY, fresh);
    return fresh.accessToken;
  } catch (e) {
    if (e instanceof AccessRevoked) throw e;
    if (e instanceof HttpError && e.status === 401) {
      await deleteKv(TOKEN_KEY);
      throw new AccessRevoked(e.message);
    }
    if (e instanceof HttpError && e.status < 500) throw e;
    throw new Offline(e instanceof Error ? e.message : String(e));
  }
}
