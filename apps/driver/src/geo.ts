export interface Position {
  latitude: number;
  longitude: number;
  accuracy: number;
}

/**
 * Posição no momento da ação (ADR-011): não é rastreio contínuo. Se o GPS demorar, estiver
 * desligado ou a permissão for negada, a ação segue sem posição.
 */
export function currentPosition(timeoutMs = 6000): Promise<Position | undefined> {
  if (!('geolocation' in navigator)) return Promise.resolve(undefined);
  return new Promise((resolve) => {
    navigator.geolocation.getCurrentPosition(
      (p) => resolve({ latitude: p.coords.latitude, longitude: p.coords.longitude, accuracy: p.coords.accuracy }),
      () => resolve(undefined),
      { enableHighAccuracy: true, timeout: timeoutMs, maximumAge: 60_000 },
    );
  });
}
