/**
 * Kiểu dữ liệu dùng chung cho toàn bộ ứng dụng PPV - Progress Photo
 */

export type Lang = 'vi' | 'en';
export type Theme = 'dark' | 'light';
export type FieldKey = 'item' | 'project' | 'team' | 'stage';

export interface OverlayFields {
  item: string;
  project: string;
  team: string;
  stage: string;
  progress: number;
}

export interface StoredGalleryRecord {
  id: string;
  blob: Blob;
  ts: number;
  no: number;
}

export interface GalleryItem {
  id: string;
  blob: Blob;
  objectUrl: string;
  ts: number;
  no: number;
}

export interface UploadBatchItem {
  id: string;
  blob: Blob;
  objectUrl: string;
}

export interface PendingPreview {
  blob: Blob;
  objectUrl: string;
  deferred: boolean;
  item: GalleryItem | null;
  fileName: string | null;
  index?: number;
  total?: number;
}
