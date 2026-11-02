/**
 * DuoDiet AI - Image Optimizer
 * 
 * Przygotowuje i optymalizuje zdjęcia produktów:
 * - Kadrowanie do kwadratu 1:1 ze środka obrazu
 * - Skalowanie do docelowego rozmiaru 1200 x 1200 px
 * - Kompresja do formatu WebP (lub JPEG z jakością 0.85)
 * - Bezpieczny rozmiar danych dla bazy Firestore
 */

export interface OptimizeImageOptions {
  targetSize?: number; // domyślnie 1200 px
  quality?: number;    // domyślnie 0.85
  mimeType?: string;   // domyślnie 'image/webp'
}

export async function optimizeProductImage(
  input: File | Blob | string,
  options: OptimizeImageOptions = {}
): Promise<string> {
  const { targetSize = 1200, quality = 0.85, mimeType = 'image/webp' } = options;

  return new Promise((resolve, reject) => {
    let src = '';
    let objectUrlToRevoke: string | null = null;

    if (typeof input === 'string') {
      src = input;
    } else {
      src = URL.createObjectURL(input);
      objectUrlToRevoke = src;
    }

    const img = new Image();
    img.crossOrigin = 'anonymous';

    img.onload = () => {
      try {
        const { naturalWidth: width, naturalHeight: height } = img;
        if (!width || !height) {
          throw new Error('Nieprawidłowe wymiary zdjęcia');
        }

        // 1. Oblicz centralne kadrowanie 1:1 (kwadrat)
        const minDim = Math.min(width, height);
        const sourceX = (width - minDim) / 2;
        const sourceY = (height - minDim) / 2;

        // 2. Utwórz canvas o wymiarach 1200x1200px
        const canvas = document.createElement('canvas');
        canvas.width = targetSize;
        canvas.height = targetSize;

        const ctx = canvas.getContext('2d');
        if (!ctx) {
          throw new Error('Brak kontekstu 2D canvas');
        }

        // Wygładzanie krawędzi
        ctx.imageSmoothingEnabled = true;
        ctx.imageSmoothingQuality = 'high';

        // 3. Narysuj wykadrowany fragment
        ctx.drawImage(
          img,
          sourceX,
          sourceY,
          minDim,
          minDim,
          0,
          0,
          targetSize,
          targetSize
        );

        // 4. Konwersja do Base64 WebP / JPEG
        let dataUrl = '';
        try {
          dataUrl = canvas.toDataURL(mimeType, quality);
          // Jeśli przeglądarka nie wspiera WebP w toDataURL, użyj image/jpeg
          if (!dataUrl.startsWith(`data:${mimeType}`)) {
            dataUrl = canvas.toDataURL('image/jpeg', quality);
          }
        } catch {
          dataUrl = canvas.toDataURL('image/jpeg', quality);
        }

        if (objectUrlToRevoke) {
          URL.revokeObjectURL(objectUrlToRevoke);
        }

        resolve(dataUrl);
      } catch (err) {
        if (objectUrlToRevoke) {
          URL.revokeObjectURL(objectUrlToRevoke);
        }
        reject(err);
      }
    };

    img.onerror = (err) => {
      if (objectUrlToRevoke) {
        URL.revokeObjectURL(objectUrlToRevoke);
      }
      reject(new Error('Nie udało się wczytać pliku obrazu.'));
    };

    img.src = src;
  });
}
