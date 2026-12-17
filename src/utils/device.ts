/**
 * Tiện ích phát hiện thiết bị, định dạng tên file, tải xuống và chia sẻ gốc (Web Share API)
 */

import type { GalleryItem } from '../types';

const IMG_COUNTER_KEY = 'ppv_img_counter_v1';

/**
 * Phát hiện Safari trên iPhone/iPod (không tải file như máy tính; lưu qua menu Chia sẻ -> Lưu hình ảnh).
 */
export function isIPhoneSafari(): boolean {
  if (typeof navigator === 'undefined') return false;
  const ua = navigator.userAgent || '';
  const iPhone = /iPhone|iPod/.test(ua);
  const safari =
    /Safari\//.test(ua) &&
    !/CriOS|FxiOS|EdgiOS|OPiOS|GSA\/|DuckDuckGo|Instagram|FBAN|FBAV|Line\/|Zalo/i.test(ua);
  return iPhone && safari;
}

export function isAndroid(): boolean {
  if (typeof navigator === 'undefined') return false;
  return /Android/i.test(navigator.userAgent || '');
}

export function todayKey(d: Date = new Date()): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`;
}

export function getCurrentTimeString(): string {
  const d = new Date();
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(d.getHours())}:${pad(d.getMinutes())}-${pad(d.getDate())}/${pad(d.getMonth() + 1)}`;
}

/**
 * Số thứ tự ảnh tăng dần trong ngày, sang ngày mới đếm lại từ 1.
 */
export function nextImageNumber(): number {
  const today = todayKey(new Date());
  let n = 0;
  try {
    const raw = localStorage.getItem(IMG_COUNTER_KEY);
    const parsed = raw ? (JSON.parse(raw) as { date?: string; n?: number }) : null;
    if (parsed && parsed.date === today && typeof parsed.n === 'number' && Number.isFinite(parsed.n)) {
      n = parsed.n;
    }
  } catch {
    // Bỏ qua lỗi bộ nhớ
  }
  n += 1;
  try {
    localStorage.setItem(IMG_COUNTER_KEY, JSON.stringify({ date: today, n }));
  } catch {
    // Bỏ qua lỗi bộ nhớ
  }
  return n;
}

export function imageFileName(no: number, ts: number): string {
  const d = new Date(ts);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `img_${no}_${pad(d.getMonth() + 1)}_${pad(d.getDate())}_${pad(d.getFullYear() % 100)}.jpg`;
}

export function galleryFileName(item: Pick<GalleryItem, 'no' | 'ts'>): string {
  const no =
    item.no != null
      ? item.no
      : (() => {
          const d = new Date(item.ts);
          return d.getHours() * 3600 + d.getMinutes() * 60 + d.getSeconds();
        })();
  return imageFileName(no, item.ts);
}

export function triggerDownload(url: string, name: string): void {
  const a = document.createElement('a');
  a.href = url;
  a.download = name;
  document.body.appendChild(a);
  a.click();
  document.body.removeChild(a);
}

export async function sharePhotoItems(
  items: { blob: Blob; fileName: string; objectUrl: string }[],
  options: {
    fallbackDownload?: boolean;
    onUnsupported: () => void;
  }
): Promise<void> {
  if (!items.length) return;
  try {
    const files = items.map(
      (it) => new File([it.blob], it.fileName, { type: 'image/jpeg' })
    );
    if (navigator.canShare && navigator.canShare({ files })) {
      await navigator.share({ files });
    } else {
      if (options.fallbackDownload) {
        items.forEach((it, idx) => {
          setTimeout(() => triggerDownload(it.objectUrl, it.fileName), idx * 250);
        });
      }
      options.onUnsupported();
    }
  } catch (err) {
    if (err instanceof DOMException && err.name === 'AbortError') return;
    if (err && typeof err === 'object' && 'name' in err && err.name === 'AbortError') return;
    options.onUnsupported();
  }
}
