/**
 * Popup xem trước ảnh sau khi chụp hoặc tải lên 1 ảnh.
 */

import { translate } from '../i18n';
import type { Lang, PendingPreview } from '../types';

interface PreviewModalProps {
  pending: PendingPreview | null;
  lang: Lang;
  isIosSafari: boolean;
  onShootAgain: () => void;
  onSave: () => void;
  onShare: () => void;
}

export function PreviewModal({
  pending,
  lang,
  isIosSafari,
  onShootAgain,
  onSave,
  onShare,
}: PreviewModalProps) {
  const titleSuffix =
    pending && pending.total && pending.total > 1 && pending.index
      ? ` (${pending.index}/${pending.total})`
      : '';

  return (
    <div id="previewModal" className={pending ? 'show' : ''}>
      <div className="modal-stack">
        <div className="modal-card">
          <div id="modalTitle" className="modal-title">
            {translate(lang, 'modalTitle')}
            {titleSuffix}
          </div>
          <div className="modal-imgWrap">
            {pending && (
              <img id="previewImg" src={pending.objectUrl} alt={translate(lang, 'altPhoto')} />
            )}
          </div>
        </div>
        <div className="modal-actions">
          <button
            id="previewCancel"
            type="button"
            className="modal-btn cancel"
            onClick={onShootAgain}
          >
            {translate(lang, 'modalCancel')}
          </button>
          <button id="previewOk" type="button" className="modal-btn ok" onClick={onSave}>
            {translate(lang, 'modalOk')}
          </button>
          <button id="previewShare" type="button" className="modal-btn share" onClick={onShare}>
            {isIosSafari ? translate(lang, 'shareAsDownload') : translate(lang, 'modalShare')}
          </button>
        </div>
      </div>
    </div>
  );
}
