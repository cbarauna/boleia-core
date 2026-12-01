import { useCallback, useEffect, useMemo, useState } from 'react';
import { HttpError, httpApi } from './api';
import { getKv, setKv } from './db';
import { currentPosition } from './geo';
import { dismiss, enqueue, listActions, sync } from './queue';
import { AccessRevoked, captureCodeFromUrl, getToken, hasCode } from './session';
import type { ActionType, PendingAction, Trip } from './types';
import { applyPending, nextStop, type StopView } from './view';

type Screen = 'carregando' | 'sem-link' | 'revogado' | 'viagem';

const TRIP_KEY = 'trip';
const LGPD_KEY = 'lgpdAceito';
const SYNC_INTERVAL_MS = 30_000;

const OCCURRENCE_REASONS = [
  'Destinatário ausente',
  'Endereço não encontrado',
  'Recusado pelo destinatário',
  'Mercadoria com avaria',
  'Local fechado',
];

export function App() {
  const [screen, setScreen] = useState<Screen>('carregando');
  const [trip, setTrip] = useState<Trip>();
  const [actions, setActions] = useState<PendingAction[]>([]);
  const [online, setOnline] = useState(navigator.onLine);
  const [lgpdOk, setLgpdOk] = useState(true);
  const [busyStop, setBusyStop] = useState<string>();

  const refreshLocal = useCallback(async () => setActions(await listActions()), []);

  /** Envia a fila e, se der, busca a viagem atualizada no servidor. */
  const syncNow = useCallback(async () => {
    const report = await sync(httpApi);
    await refreshLocal();
    if (report.stoppedBy === 'revoked') {
      setScreen('revogado');
      return;
    }
    if (report.stoppedBy === 'offline') {
      setOnline(false);
      return;
    }
    try {
      const fresh = await httpApi.getTrip(await getToken(httpApi));
      await setKv(TRIP_KEY, fresh);
      setTrip(fresh);
      setOnline(true);
      setScreen('viagem');
    } catch (e) {
      if (e instanceof AccessRevoked) setScreen('revogado');
      else if (e instanceof HttpError && e.status === 403) setScreen('revogado');
      else setOnline(false);
    }
  }, [refreshLocal]);

  // Abertura: guarda o código da URL, mostra a viagem guardada no aparelho e sincroniza.
  useEffect(() => {
    void (async () => {
      await captureCodeFromUrl(window.location, window.history);
      setLgpdOk(Boolean(await getKv<boolean>(LGPD_KEY)));
      if (!(await hasCode())) {
        setScreen('sem-link');
        return;
      }
      const cached = await getKv<Trip>(TRIP_KEY);
      if (cached) {
        setTrip(cached);
        setScreen('viagem');
      }
      await refreshLocal();
      await syncNow();
    })();
  }, [refreshLocal, syncNow]);

  // Sincroniza quando o sinal volta, quando o app volta para a frente e a cada 30 s.
  // (O iOS não tem Background Sync: com o app fechado, nada é enviado. ADR-007.)
  useEffect(() => {
    const onOnline = () => {
      setOnline(true);
      void syncNow();
    };
    const onOffline = () => setOnline(false);
    const onVisible = () => document.visibilityState === 'visible' && void syncNow();
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    document.addEventListener('visibilitychange', onVisible);
    const timer = window.setInterval(() => document.visibilityState === 'visible' && void syncNow(), SYNC_INTERVAL_MS);
    return () => {
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
      document.removeEventListener('visibilitychange', onVisible);
      window.clearInterval(timer);
    };
  }, [syncNow]);

  const register = async (stop: StopView, type: ActionType, extra: { note?: string; receiverName?: string } = {}) => {
    setBusyStop(stop.id);
    try {
      const position = await currentPosition();
      await enqueue({ stopId: stop.id, type, ...extra, ...position });
      await refreshLocal();
    } finally {
      setBusyStop(undefined);
    }
    void syncNow();
  };

  const stops = useMemo(() => (trip ? applyPending(trip, actions) : []), [trip, actions]);
  const waiting = actions.filter((a) => a.state === 'pendente').length;
  const refused = actions.filter((a) => a.state !== 'pendente');
  const next = nextStop(stops);

  if (screen === 'carregando') return <Centered title="Abrindo a viagem..." />;
  if (screen === 'sem-link')
    return <Centered title="Abra pelo link da viagem" text="Peça ao operador o link desta viagem pelo WhatsApp." />;
  if (screen === 'revogado')
    return (
      <Centered
        title="Este link não vale mais"
        text={
          waiting > 0
            ? `Há ${waiting} registro(s) guardado(s) neste celular. Não apague o app e fale com o operador.`
            : 'A viagem terminou ou o link foi trocado. Fale com o operador.'
        }
      />
    );

  return (
    <div className="app">
      {!lgpdOk && (
        <LgpdNotice
          onAccept={async () => {
            await setKv(LGPD_KEY, true);
            setLgpdOk(true);
          }}
        />
      )}
      <header className="top">
        <div>
          <h1>Viagem {trip && formatDate(trip.plannedDate)}</h1>
          <p className="muted">
            {stops.filter((s) => s.status !== 'PENDENTE').length} de {stops.length} paradas
          </p>
        </div>
        <span className={`pill ${online ? 'ok' : 'off'}`}>{online ? 'Com sinal' : 'Sem sinal'}</span>
      </header>

      <div className={`sync ${waiting ? 'waiting' : ''}`} role="status">
        {waiting
          ? `${waiting} registro(s) guardado(s) no celular, aguardando sinal`
          : 'Tudo enviado'}
        {waiting > 0 && online && (
          <button className="link" onClick={() => void syncNow()}>
            Enviar agora
          </button>
        )}
      </div>

      {refused.map((a) => (
        <div key={a.actionId} className="alert" role="alert">
          <strong>Não registrado:</strong> {a.message}
          <button className="link" onClick={() => void dismiss(a.actionId).then(refreshLocal)}>
            Entendi
          </button>
        </div>
      ))}

      {trip?.status === 'FINALIZADA' && <div className="done">Viagem finalizada. Obrigado!</div>}

      <ol className="stops">
        {stops.map((stop) => (
          <StopCard
            key={stop.id}
            stop={stop}
            highlighted={stop.id === next?.id}
            busy={busyStop === stop.id}
            locked={trip?.status === 'FINALIZADA'}
            onAction={register}
          />
        ))}
      </ol>
    </div>
  );
}

function StopCard(props: {
  stop: StopView;
  highlighted: boolean;
  busy: boolean;
  locked: boolean;
  onAction: (stop: StopView, type: ActionType, extra?: { note?: string; receiverName?: string }) => Promise<void>;
}) {
  const { stop, highlighted, busy, locked, onAction } = props;
  const [mode, setMode] = useState<'idle' | 'concluir' | 'ocorrencia'>('idle');
  const [receiver, setReceiver] = useState('');
  const [reason, setReason] = useState(OCCURRENCE_REASONS[0]);
  const [detail, setDetail] = useState('');
  const isPickup = stop.type === 'COLETA';
  const pending = stop.status === 'PENDENTE' && !locked;
  const mapsUrl = `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(
    stop.latitude != null ? `${stop.latitude},${stop.longitude}` : stop.address,
  )}`;

  return (
    <li className={`stop ${highlighted ? 'next' : ''} ${stop.status.toLowerCase()}`}>
      <div className="stop-head">
        <span className="seq">{stop.sequence}</span>
        <span className={`tag ${isPickup ? 'pickup' : 'delivery'}`}>{isPickup ? 'Coleta' : 'Entrega'}</span>
        <span className="status">{statusLabel(stop)}</span>
      </div>
      <p className="customer">{stop.customerName ?? 'Cliente'}</p>
      <p className="address">{stop.address}</p>
      <p className="muted">
        {stop.trackingCode} · {stop.packages} volume(s) ·{' '}
        <a href={mapsUrl} target="_blank" rel="noreferrer noopener">
          Abrir no mapa
        </a>
      </p>

      {pending && mode === 'idle' && (
        <div className="actions">
          <button className="primary" disabled={busy} onClick={() => setMode('concluir')}>
            {isPickup ? 'Coletei' : 'Entreguei'}
          </button>
          <button className="secondary" disabled={busy} onClick={() => void onAction(stop, 'INICIAR')}>
            Cheguei
          </button>
          <button className="danger" disabled={busy} onClick={() => setMode('ocorrencia')}>
            Não deu
          </button>
        </div>
      )}

      {pending && mode === 'concluir' && (
        <form
          className="form"
          onSubmit={(e) => {
            e.preventDefault();
            void onAction(stop, 'CONCLUIR', isPickup ? {} : { receiverName: receiver.trim() || undefined });
            setMode('idle');
          }}
        >
          {!isPickup && (
            <label>
              Quem recebeu
              <input value={receiver} onChange={(e) => setReceiver(e.target.value)} maxLength={120} autoComplete="off" />
            </label>
          )}
          <button className="primary" type="submit" disabled={busy}>
            Confirmar {isPickup ? 'coleta' : 'entrega'}
          </button>
          <button className="link" type="button" onClick={() => setMode('idle')}>
            Voltar
          </button>
        </form>
      )}

      {pending && mode === 'ocorrencia' && (
        <form
          className="form"
          onSubmit={(e) => {
            e.preventDefault();
            const note = detail.trim() ? `${reason}: ${detail.trim()}` : reason;
            void onAction(stop, 'OCORRENCIA', { note });
            setMode('idle');
          }}
        >
          <label>
            O que aconteceu
            <select value={reason} onChange={(e) => setReason(e.target.value)}>
              {OCCURRENCE_REASONS.map((r) => (
                <option key={r}>{r}</option>
              ))}
              <option>Outro</option>
            </select>
          </label>
          <label>
            Detalhe (opcional)
            <input value={detail} onChange={(e) => setDetail(e.target.value)} maxLength={300} autoComplete="off" />
          </label>
          <button className="danger" type="submit" disabled={busy}>
            Registrar ocorrência
          </button>
          <button className="link" type="button" onClick={() => setMode('idle')}>
            Voltar
          </button>
        </form>
      )}
    </li>
  );
}

function LgpdNotice({ onAccept }: { onAccept: () => void }) {
  return (
    <div className="overlay" role="dialog" aria-modal="true" aria-labelledby="lgpd-title">
      <div className="sheet">
        <h2 id="lgpd-title">Sobre sua localização</h2>
        <p>
          Quando você toca em <strong>Cheguei</strong>, <strong>Coletei</strong>, <strong>Entreguei</strong> ou{' '}
          <strong>Não deu</strong>, o app registra onde você estava, para a transportadora comprovar a coleta ou a
          entrega.
        </p>
        <p>
          A localização só é registrada nesses toques e durante a viagem. Não há rastreio contínuo, e os registros são
          apagados depois de 90 dias.
        </p>
        <button className="primary" onClick={onAccept}>
          Entendi
        </button>
      </div>
    </div>
  );
}

function Centered({ title, text }: { title: string; text?: string }) {
  return (
    <div className="centered">
      <h1>{title}</h1>
      {text && <p>{text}</p>}
    </div>
  );
}

function statusLabel(stop: StopView): string {
  const base = { PENDENTE: 'Pendente', CONCLUIDA: 'Feita', FALHOU: 'Ocorrência' }[stop.status];
  return stop.waitingSync ? `${base} · aguardando sinal` : base;
}

function formatDate(iso: string): string {
  const [y, m, d] = iso.split('-');
  return `${d}/${m}/${y}`;
}
