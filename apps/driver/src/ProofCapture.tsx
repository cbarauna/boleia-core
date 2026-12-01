import { useEffect, useRef, useState } from 'react';
import { compressPhoto, toBlob } from './image';

/** Comprovantes escolhidos no formulário, ainda não guardados na fila. */
export interface CapturedProofs {
  photos: Blob[];
  signature?: Blob;
}

const MAX_PHOTOS = 3;

/**
 * Foto do canhoto e assinatura de quem recebeu, no formulário de baixa. Tudo opcional: sem
 * câmera ou com o recebedor com pressa, o motorista confirma só com o nome.
 */
export function ProofCapture(props: {
  value: CapturedProofs;
  onChange: (value: CapturedProofs) => void;
  withSignature: boolean;
}) {
  const { value, onChange, withSignature } = props;
  const [signing, setSigning] = useState(false);
  const [error, setError] = useState<string>();
  const [working, setWorking] = useState(false);

  const onPhoto = async (file: File | undefined) => {
    if (!file) return;
    setError(undefined);
    setWorking(true);
    try {
      onChange({ ...value, photos: [...value.photos, await compressPhoto(file)] });
    } catch {
      setError('Não deu para ler a foto. Tente de novo.');
    } finally {
      setWorking(false);
    }
  };

  return (
    <div className="proofs">
      <div className="thumbs">
        {value.photos.map((photo, i) => (
          <Thumb
            key={i}
            blob={photo}
            label={`Foto ${i + 1}`}
            onRemove={() => onChange({ ...value, photos: value.photos.filter((_, j) => j !== i) })}
          />
        ))}
        {value.signature && (
          <Thumb blob={value.signature} label="Assinatura" onRemove={() => onChange({ ...value, signature: undefined })} />
        )}
      </div>
      <div className="actions">
        {value.photos.length < MAX_PHOTOS && (
          <label className={`button secondary ${working ? 'disabled' : ''}`}>
            {working ? 'Preparando foto...' : value.photos.length ? 'Outra foto' : 'Foto do canhoto'}
            {/* capture: abre direto a câmera traseira no celular; no computador, escolhe um arquivo. */}
            <input
              type="file"
              accept="image/*"
              capture="environment"
              hidden
              disabled={working}
              onChange={(e) => {
                void onPhoto(e.target.files?.[0]);
                e.target.value = '';
              }}
            />
          </label>
        )}
        {withSignature && !value.signature && (
          <button type="button" className="secondary" onClick={() => setSigning(true)}>
            Assinatura
          </button>
        )}
      </div>
      {error && <p className="error">{error}</p>}
      {signing && (
        <SignaturePad
          onCancel={() => setSigning(false)}
          onDone={(blob) => {
            onChange({ ...value, signature: blob });
            setSigning(false);
          }}
        />
      )}
    </div>
  );
}

function Thumb({ blob, label, onRemove }: { blob: Blob; label: string; onRemove: () => void }) {
  const [url, setUrl] = useState<string>();
  useEffect(() => {
    const objectUrl = URL.createObjectURL(blob);
    setUrl(objectUrl);
    return () => URL.revokeObjectURL(objectUrl);
  }, [blob]);
  return (
    <figure className="thumb">
      {url && <img src={url} alt={label} />}
      <button type="button" className="remove" aria-label={`Remover ${label.toLowerCase()}`} onClick={onRemove}>
        ×
      </button>
    </figure>
  );
}

/**
 * Quem recebe assina com o dedo. Tela cheia para caber a assinatura; fundo branco e traço preto
 * (o PNG fica legível em qualquer visualizador). Desenha com Pointer Events: dedo, caneta ou mouse.
 */
export function SignaturePad({ onDone, onCancel }: { onDone: (png: Blob) => void; onCancel: () => void }) {
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const drawing = useRef(false);
  const [empty, setEmpty] = useState(true);

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    const ratio = Math.min(window.devicePixelRatio || 1, 2);
    const { width, height } = canvas.getBoundingClientRect();
    canvas.width = Math.round(width * ratio);
    canvas.height = Math.round(height * ratio);
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.scale(ratio, ratio);
    ctx.fillStyle = '#fff';
    ctx.fillRect(0, 0, width, height);
    ctx.lineWidth = 2.5;
    ctx.lineCap = 'round';
    ctx.lineJoin = 'round';
    ctx.strokeStyle = '#0f172a';
  }, []);

  const point = (e: React.PointerEvent<HTMLCanvasElement>) => {
    const rect = e.currentTarget.getBoundingClientRect();
    return { x: e.clientX - rect.left, y: e.clientY - rect.top };
  };

  const clear = () => {
    const canvas = canvasRef.current;
    const ctx = canvas?.getContext('2d');
    if (!canvas || !ctx) return;
    ctx.save();
    ctx.setTransform(1, 0, 0, 1, 0, 0);
    ctx.fillStyle = '#fff';
    ctx.fillRect(0, 0, canvas.width, canvas.height);
    ctx.restore();
    setEmpty(true);
  };

  return (
    <div className="overlay signature" role="dialog" aria-modal="true" aria-labelledby="sig-title">
      <div className="sheet">
        <h2 id="sig-title">Assinatura de quem recebeu</h2>
        <canvas
          ref={canvasRef}
          className="pad"
          aria-label="Área para assinar"
          onPointerDown={(e) => {
            e.currentTarget.setPointerCapture(e.pointerId);
            drawing.current = true;
            const ctx = e.currentTarget.getContext('2d');
            const { x, y } = point(e);
            ctx?.beginPath();
            ctx?.moveTo(x, y);
          }}
          onPointerMove={(e) => {
            if (!drawing.current) return;
            const ctx = e.currentTarget.getContext('2d');
            const { x, y } = point(e);
            ctx?.lineTo(x, y);
            ctx?.stroke();
            setEmpty(false);
          }}
          onPointerUp={() => (drawing.current = false)}
          onPointerCancel={() => (drawing.current = false)}
        />
        <div className="actions">
          <button
            type="button"
            className="primary"
            disabled={empty}
            onClick={() => canvasRef.current && void toBlob(canvasRef.current, 'image/png').then(onDone)}
          >
            Usar assinatura
          </button>
          <button type="button" className="secondary" onClick={clear}>
            Limpar
          </button>
          <button type="button" className="link" onClick={onCancel}>
            Voltar
          </button>
        </div>
      </div>
    </div>
  );
}
