/**
 * Thư viện ảnh lưu bằng IndexedDB (dạng Blob nhị phân) thay cho localStorage (giới hạn 5MB).
 * Tối ưu tốc độ đọc/ghi và bộ nhớ cho iOS Safari & Android Chrome, đồng thời tự di chuyển
 * dữ liệu cũ từ ppv_gallery_v1 (nếu có) và tự xoá ảnh của ngày hôm trước.
 */

import type { GalleryItem, StoredGalleryRecord } from '../types';
import { todayKey } from './device';

export const MAX_GALLERY_ITEMS = 24;
const DB_NAME = 'ppv_photos_db';
const DB_VERSION = 1;
const STORE_NAME = 'photos';
const LEGACY_GALLERY_KEY = 'ppv_gallery_v1';

let dbPromise: Promise<IDBDatabase | null> | null = null;

function openDb(): Promise<IDBDatabase | null> {
  if (dbPromise) return dbPromise;
  if (typeof indexedDB === 'undefined') {
    dbPromise = Promise.resolve(null);
    return dbPromise;
  }
  dbPromise = new Promise((resolve) => {
    try {
      const req = indexedDB.open(DB_NAME, DB_VERSION);
      req.onupgradeneeded = () => {
        const db = req.result;
        if (!db.objectStoreNames.contains(STORE_NAME)) {
          db.createObjectStore(STORE_NAME, { keyPath: 'id' });
        }
      };
      req.onsuccess = () => resolve(req.result);
      req.onerror = () => resolve(null);
    } catch {
      resolve(null);
    }
  });
  return dbPromise;
}

function dataUrlToBlob(dataUrl: string): Blob | null {
  try {
    const [header, b64] = dataUrl.split(',');
    if (!header || !b64) return null;
    const mimeMatch = header.match(/data:([^;]+)/);
    const mime = mimeMatch ? mimeMatch[1] : 'image/jpeg';
    const bin = atob(b64);
    const bytes = new Uint8Array(bin.length);
    for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
    return new Blob([bytes], { type: mime });
  } catch {
    return null;
  }
}

export async function putPhotoRecord(record: StoredGalleryRecord): Promise<void> {
  const db = await openDb();
  if (!db) return;
  await new Promise<void>((resolve) => {
    try {
      const tx = db.transaction(STORE_NAME, 'readwrite');
      tx.objectStore(STORE_NAME).put(record);
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    } catch {
      resolve();
    }
  });
}

export async function deletePhotoRecords(ids: string[]): Promise<void> {
  if (!ids.length) return;
  const db = await openDb();
  if (!db) return;
  await new Promise<void>((resolve) => {
    try {
      const tx = db.transaction(STORE_NAME, 'readwrite');
      const store = tx.objectStore(STORE_NAME);
      for (const id of ids) store.delete(id);
      tx.oncomplete = () => resolve();
      tx.onerror = () => resolve();
    } catch {
      resolve();
    }
  });
}

/**
 * Tải danh sách ảnh của NGÀY HÔM NAY từ IndexedDB (mới nhất đứng trước).
 * Tự xoá các ảnh ngày cũ khỏi IndexedDB và tự chuyển dữ liệu cũ từ localStorage nếu có.
 */
export async function loadTodayGallery(): Promise<GalleryItem[]> {
  const today = todayKey(new Date());
  const db = await openDb();
  let records: StoredGalleryRecord[] = [];

  if (db) {
    records = await new Promise<StoredGalleryRecord[]>((resolve) => {
      try {
        const tx = db.transaction(STORE_NAME, 'readonly');
        const req = tx.objectStore(STORE_NAME).getAll();
        req.onsuccess = () => resolve((req.result as StoredGalleryRecord[]) || []);
        req.onerror = () => resolve([]);
      } catch {
        resolve([]);
      }
    });
  }

  // Di chuyển dữ liệu cũ từ localStorage (nếu bản HTML cũ từng lưu) sang IndexedDB
  try {
    const legacyRaw = localStorage.getItem(LEGACY_GALLERY_KEY);
    if (legacyRaw) {
      const legacyList = JSON.parse(legacyRaw) as Array<{
        id?: string;
        dataUrl?: string;
        ts?: number;
        no?: number;
      }>;
      if (Array.isArray(legacyList)) {
        for (const item of legacyList) {
          if (!item?.id || !item.dataUrl || !item.ts) continue;
          if (todayKey(new Date(item.ts)) !== today) continue;
          if (records.some((r) => r.id === item.id)) continue;
          const blob = dataUrlToBlob(item.dataUrl);
          if (!blob) continue;
          const rec: StoredGalleryRecord = {
            id: item.id,
            blob,
            ts: item.ts,
            no: item.no ?? 1,
          };
          records.push(rec);
          await putPhotoRecord(rec);
        }
      }
      localStorage.removeItem(LEGACY_GALLERY_KEY);
    }
  } catch {
    // Bỏ qua lỗi đọc localStorage cũ
  }

  // Lọc chỉ giữ ảnh hôm nay và tối đa MAX_GALLERY_ITEMS
  const expiredIds: string[] = [];
  const valid: StoredGalleryRecord[] = [];
  for (const r of records) {
    if (todayKey(new Date(r.ts)) === today && r.blob instanceof Blob) {
      valid.push(r);
    } else {
      expiredIds.push(r.id);
    }
  }

  valid.sort((a, b) => b.ts - a.ts);
  const kept = valid.slice(0, MAX_GALLERY_ITEMS);
  const overflowIds = valid.slice(MAX_GALLERY_ITEMS).map((r) => r.id);

  if (expiredIds.length || overflowIds.length) {
    await deletePhotoRecords([...expiredIds, ...overflowIds]);
  }

  return kept.map((rec) => ({
    ...rec,
    objectUrl: URL.createObjectURL(rec.blob),
  }));
}
