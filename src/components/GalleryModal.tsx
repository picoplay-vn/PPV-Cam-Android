/**
 * Modal Thư viện "Ảnh đã chụp" trong ngày (lưới 3 cột + chọn nhiều) và Lightbox xem phóng to.
 */

import { translate } from '../i18n';
import type { GalleryItem, Lang } from '../types';

interface GalleryModalProps {
  open: boolean;
  items: GalleryItem[];
  selectedIds: Set<string>;
  lightboxItem: GalleryItem | null;
  lang: Lang;
  isIosSafari: boolean;
  onClose: () => void;
  onToggleSelect: (id: string) => void;
  onToggleSelectAll: () => void;
  onDeleteOne: (id: string) => void;
  onDeleteSelected: () => void;
  onDownloadSelected: () => void;
  onShareSelected: () => void;
  onOpenLightbox: (id: string) => void;
  onCloseLightbox: () => void;
  onLightboxDelete: (id: string) => void;
  onLightboxDownload: (item: GalleryItem) => void;
  onLightboxShare: (item: GalleryItem) => void;
}

export function GalleryModal({
  open,
  items,
  selectedIds,
  lightboxItem,
  lang,
  isIosSafari,
  onClose,
  onToggleSelect,
  onToggleSelectAll,
  onDeleteOne,
  onDeleteSelected,
  onDownloadSelected,
  onShareSelected,
  onOpenLightbox,
  onCloseLightbox,
  onLightboxDelete,
  onLightboxDownload,
  onLightboxShare,
}: GalleryModalProps) {
  const selectedCount = selectedIds.size;
  const allSelected = items.length > 0 && selectedCount === items.length;
  const shareText = isIosSafari ? translate(lang, 'shareAsDownload') : translate(lang, 'modalShare');

  return (
    <>
      <div
        id="galleryModal"
        className={open ? 'show' : ''}
        onClick={(e) => {
          if (e.target === e.currentTarget) onClose();
        }}
      >
        <div className="gallery-card">
          <div className="gallery-header">
            <div id="galleryTitle" className="modal-title">
              {selectedCount > 0
                ? `${translate(lang, 'galleryTitle')} (${selectedCount}/${items.length})`
                : `${translate(lang, 'galleryTitle')} (${items.length})`}
            </div>
            <div className="gallery-headerBtns">
              <button
                id="gallerySelectAll"
                type="button"
                className="gallery-linkBtn"
                disabled={items.length === 0}
                onClick={onToggleSelectAll}
              >
                {allSelected
                  ? translate(lang, 'galleryDeselectAll')
                  : translate(lang, 'gallerySelectAll')}
              </button>
              <button
                id="galleryCloseX"
                type="button"
                aria-label={translate(lang, 'closeLabel')}
                onClick={onClose}
              >
                ✕
              </button>
            </div>
          </div>

          <div id="galleryGrid" className="gallery-grid">
            {items.length === 0 ? (
              <div className="gallery-empty">{translate(lang, 'galleryEmpty')}</div>
            ) : (
              items.map((item) => {
                const isSelected = selectedIds.has(item.id);
                return (
                  <div
                    key={item.id}
                    className={`gallery-thumb${isSelected ? ' selected' : ''}`}
                  >
                    <img
                      src={item.objectUrl}
                      alt={translate(lang, 'altPhoto')}
                      loading="lazy"
                      onClick={() => onOpenLightbox(item.id)}
                    />
                    <button
                      type="button"
                      className="thumbCheck"
                      aria-label={translate(lang, 'selectPhotoAria')}
                      onClick={(e) => {
                        e.stopPropagation();
                        onToggleSelect(item.id);
                      }}
                    >
                      ✓
                    </button>
                    <button
                      type="button"
                      className="thumbDelete"
                      aria-label={translate(lang, 'deletePhotoAria')}
                      onClick={(e) => {
                        e.stopPropagation();
                        onDeleteOne(item.id);
                      }}
                    >
                      ✕
                    </button>
                  </div>
                );
              })
            )}
          </div>

          <div className="gallery-actions">
            <button
              id="galleryDeleteSel"
              type="button"
              className="modal-btn danger"
              disabled={selectedCount === 0}
              onClick={onDeleteSelected}
            >
              {translate(lang, 'galleryDelete')}
            </button>
            <button
              id="galleryDownloadSel"
              type="button"
              className="modal-btn cancel"
              disabled={selectedCount === 0}
              onClick={onDownloadSelected}
            >
              {translate(lang, 'galleryDownload')}
            </button>
            <button
              id="galleryShareSel"
              type="button"
              className="modal-btn share"
              disabled={selectedCount === 0}
              onClick={onShareSelected}
            >
              {shareText}
            </button>
          </div>
        </div>
      </div>

      <div
        id="lightboxModal"
        className={lightboxItem ? 'show' : ''}
        onClick={(e) => {
          if (e.target === e.currentTarget) onCloseLightbox();
        }}
      >
        <div className="lightbox-card">
          <button
            id="lightboxClose"
            type="button"
            className="lightbox-closeX"
            aria-label={translate(lang, 'closeLabel')}
            onClick={onCloseLightbox}
          >
            ✕
          </button>
          <div className="lightbox-imgWrap">
            {lightboxItem && (
              <img
                id="lightboxImg"
                src={lightboxItem.objectUrl}
                alt={translate(lang, 'altPhoto')}
              />
            )}
          </div>
          <div className="gallery-actions">
            <button
              id="lightboxDelete"
              type="button"
              className="modal-btn danger"
              onClick={() => lightboxItem && onLightboxDelete(lightboxItem.id)}
            >
              {translate(lang, 'galleryDelete')}
            </button>
            <button
              id="lightboxDownload"
              type="button"
              className="modal-btn cancel"
              onClick={() => lightboxItem && onLightboxDownload(lightboxItem)}
            >
              {translate(lang, 'galleryDownload')}
            </button>
            <button
              id="lightboxShare"
              type="button"
              className="modal-btn share"
              onClick={() => lightboxItem && onLightboxShare(lightboxItem)}
            >
              {shareText}
            </button>
          </div>
        </div>
      </div>
    </>
  );
}
