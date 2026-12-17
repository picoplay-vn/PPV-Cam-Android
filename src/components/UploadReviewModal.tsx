/**
 * Màn hình duyệt nhiều ảnh tải lên từ album (#uploadReviewModal) và trình xem phóng to (#uploadViewer)
 * hỗ trợ vuốt trái/phải (đúng trục cả khi xoay giả 90°) và phím mũi tên.
 */

import { useEffect, useRef } from 'react';
import { translate } from '../i18n';
import type { Lang, UploadBatchItem } from '../types';

interface UploadReviewModalProps {
  items: UploadBatchItem[];
  viewerIndex: number | null;
  lang: Lang;
  isIosSafari: boolean;
  isForcedLandscape: () => boolean;
  onOpenViewer: (index: number) => void;
  onCloseViewer: () => void;
  onChangeViewerIndex: (index: number) => void;
  onRemoveItem: (index: number) => void;
  onDiscard: () => void;
  onConfirm: () => void;
  onShare: () => void;
}

export function UploadReviewModal({
  items,
  viewerIndex,
  lang,
  isIosSafari,
  isForcedLandscape,
  onOpenViewer,
  onCloseViewer,
  onChangeViewerIndex,
  onRemoveItem,
  onDiscard,
  onConfirm,
  onShare,
}: UploadReviewModalProps) {
  const touchStartRef = useRef<{ x: number; y: number } | null>(null);
  const reviewOpen = items.length > 0;
  const viewerOpen = viewerIndex !== null && items[viewerIndex] !== undefined;
  const currentIdx = viewerOpen ? viewerIndex : 0;
  const currentItem = viewerOpen ? items[currentIdx] : null;

  useEffect(() => {
    if (!viewerOpen) return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'ArrowLeft') {
        onChangeViewerIndex(Math.max(0, currentIdx - 1));
      } else if (e.key === 'ArrowRight') {
        onChangeViewerIndex(Math.min(items.length - 1, currentIdx + 1));
      } else if (e.key === 'Escape') {
        onCloseViewer();
      }
    };
    document.addEventListener('keydown', handleKeyDown);
    return () => document.removeEventListener('keydown', handleKeyDown);
  }, [viewerOpen, currentIdx, items.length, onChangeViewerIndex, onCloseViewer]);

  return (
    <>
      <div id="uploadReviewModal" className={reviewOpen ? 'show' : ''}>
        <div className="gallery-card">
          <div className="gallery-header">
            <div className="modal-title">
              <span id="uploadReviewTitle">{translate(lang, 'uploadReviewTitle')}</span>
              <span id="uploadReviewCount" className="upload-count">
                {translate(lang, 'uploadCountLabel').replace('{n}', String(items.length))}
              </span>
            </div>
          </div>

          <div id="uploadReviewHint" className="upload-hint">
            {translate(lang, isIosSafari ? 'uploadHintIos' : 'uploadHint')}
          </div>

          <div id="uploadReviewGrid" className="gallery-grid">
            {items.map((item, i) => (
              <div key={item.id} className="gallery-thumb">
                <img
                  src={item.objectUrl}
                  alt={translate(lang, 'altPhoto')}
                  onClick={() => onOpenViewer(i)}
                />
                <div className="thumbIndex">{i + 1}</div>
                <button
                  type="button"
                  className="thumbDelete"
                  aria-label={translate(lang, 'uploadRemove')}
                  onClick={(e) => {
                    e.stopPropagation();
                    onRemoveItem(i);
                  }}
                >
                  ✕
                </button>
              </div>
            ))}
          </div>

          <div className="gallery-actions">
            <button
              id="uploadDiscard"
              type="button"
              className="modal-btn cancel"
              onClick={onDiscard}
            >
              {translate(lang, 'uploadDiscard')}
            </button>
            <button id="uploadShare" type="button" className="modal-btn share" onClick={onShare}>
              {isIosSafari ? translate(lang, 'shareAsDownload') : translate(lang, 'modalShare')}
            </button>
            <button
              id="uploadConfirm"
              type="button"
              className="modal-btn ok"
              disabled={items.length === 0}
              onClick={onConfirm}
            >
              {translate(lang, 'uploadConfirm')} ({items.length})
            </button>
          </div>
        </div>
      </div>

      <div id="uploadViewer" className={viewerOpen ? 'show' : ''}>
        <div className="uv-top">
          <div id="uvCounter" className="upload-count">
            {items.length ? `${currentIdx + 1} / ${items.length}` : '0 / 0'}
          </div>
          <button
            id="uvClose"
            type="button"
            className="uv-close"
            aria-label={translate(lang, 'closeLabel')}
            onClick={onCloseViewer}
          >
            ✕
          </button>
        </div>

        <div
          id="uvStage"
          className="uv-stage"
          onTouchStart={(e) => {
            const tc = e.touches[0];
            if (tc) touchStartRef.current = { x: tc.clientX, y: tc.clientY };
          }}
          onTouchEnd={(e) => {
            if (!touchStartRef.current) return;
            const tc = e.changedTouches[0];
            if (!tc) {
              touchStartRef.current = null;
              return;
            }
            const d = isForcedLandscape()
              ? tc.clientY - touchStartRef.current.y
              : tc.clientX - touchStartRef.current.x;
            touchStartRef.current = null;
            if (Math.abs(d) > 50) {
              const next = Math.max(0, Math.min(items.length - 1, currentIdx + (d < 0 ? 1 : -1)));
              onChangeViewerIndex(next);
            }
          }}
        >
          <button
            id="uvPrev"
            type="button"
            className="uv-nav uv-prev"
            aria-label={translate(lang, 'uploadPrev')}
            disabled={currentIdx === 0}
            onClick={() => onChangeViewerIndex(Math.max(0, currentIdx - 1))}
          >
            ‹
          </button>
          {currentItem && (
            <img
              id="uvImg"
              src={currentItem.objectUrl}
              alt={translate(lang, 'altPhoto')}
              draggable={false}
            />
          )}
          <button
            id="uvNext"
            type="button"
            className="uv-nav uv-next"
            aria-label={translate(lang, 'uploadNext')}
            disabled={currentIdx >= items.length - 1}
            onClick={() => onChangeViewerIndex(Math.min(items.length - 1, currentIdx + 1))}
          >
            ›
          </button>
        </div>

        <div className="uv-bottom">
          <button
            id="uvRemove"
            type="button"
            className="modal-btn danger"
            onClick={() => onRemoveItem(currentIdx)}
          >
            {translate(lang, 'uploadRemove')}
          </button>
          <button id="uvDone" type="button" className="modal-btn ok" onClick={onCloseViewer}>
            {translate(lang, 'uploadDone')}
          </button>
        </div>
      </div>
    </>
  );
}
