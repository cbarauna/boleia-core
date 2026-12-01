import { openDB, type DBSchema, type IDBPDatabase } from 'idb';
import type { PendingAction } from './types';

interface DriverDb extends DBSchema {
  kv: { key: string; value: unknown };
  actions: { key: string; value: PendingAction; indexes: { byCreatedAt: number } };
}

let dbPromise: Promise<IDBPDatabase<DriverDb>> | undefined;

/** Banco local do aparelho: chave-valor (código, token, viagem) e a fila de ações. */
export function db(): Promise<IDBPDatabase<DriverDb>> {
  dbPromise ??= openDB<DriverDb>('boleia-motorista', 1, {
    upgrade(database) {
      database.createObjectStore('kv');
      database.createObjectStore('actions', { keyPath: 'actionId' }).createIndex('byCreatedAt', 'createdAt');
    },
  });
  return dbPromise;
}

export async function getKv<T>(key: string): Promise<T | undefined> {
  return (await (await db()).get('kv', key)) as T | undefined;
}

export async function setKv(key: string, value: unknown): Promise<void> {
  await (await db()).put('kv', value, key);
}

export async function deleteKv(key: string): Promise<void> {
  await (await db()).delete('kv', key);
}

/** Só para testes: fecha e esquece a conexão. */
export async function resetDbForTests(): Promise<void> {
  if (dbPromise) (await dbPromise).close();
  dbPromise = undefined;
}
