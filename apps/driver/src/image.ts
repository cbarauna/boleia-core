/** Lado maior da foto do canhoto: legível e ~200-400 KB em JPEG. */
export const MAX_PHOTO_SIDE = 1600;
const JPEG_QUALITY = 0.7;

/**
 * Reduz a foto da câmera (3-8 MB) para JPEG de até 1600 px antes de guardar no aparelho.
 * Redesenhar no canvas também tira os metadados EXIF, inclusive a localização do GPS (LGPD):
 * o local da entrega já vai na ação, com a retenção de 90 dias.
 */
export async function compressPhoto(file: Blob): Promise<Blob> {
  const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
  try {
    const scale = Math.min(1, MAX_PHOTO_SIDE / Math.max(bitmap.width, bitmap.height));
    const width = Math.round(bitmap.width * scale);
    const height = Math.round(bitmap.height * scale);
    const canvas = document.createElement('canvas');
    canvas.width = width;
    canvas.height = height;
    const ctx = canvas.getContext('2d');
    if (!ctx) throw new Error('Canvas indisponível');
    ctx.drawImage(bitmap, 0, 0, width, height);
    return await toBlob(canvas, 'image/jpeg', JPEG_QUALITY);
  } finally {
    bitmap.close();
  }
}

export function toBlob(canvas: HTMLCanvasElement, type: string, quality?: number): Promise<Blob> {
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('Falha ao gerar a imagem'))), type, quality),
  );
}
