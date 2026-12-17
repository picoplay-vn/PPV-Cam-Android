/**
 * Nút cài đặt PWA trong giao diện (tự ẩn khi đã chạy ở chế độ standalone).
 * Android/Chrome: gọi trực tiếp hộp thoại cài đặt hệ thống.
 * iOS Safari: mở hướng dẫn "Thêm vào Màn hình chính".
 */

import type { Lang } from '../types';
import { translate } from '../i18n';
import { InstallAppIcon } from './Icons';

interface PWAInstallButtonProps {
  lang: Lang;
  isInstallable: boolean;
  isInstalled: boolean;
  isIOS: boolean;
  onInstall: () => void;
  onShowIOSGuide: () => void;
}

export function PWAInstallButton({
  lang,
  isInstallable,
  isInstalled,
  isIOS,
  onInstall,
  onShowIOSGuide,
}: PWAInstallButtonProps) {
  if (isInstalled) return null;
  if (!isInstallable && !isIOS) return null;

  const handleClick = () => {
    if (isInstallable) {
      onInstall();
    } else if (isIOS) {
      onShowIOSGuide();
    }
  };

  return (
    <button
      id="pwaInstallBtn"
      className="pillBtn"
      type="button"
      title={translate(lang, 'installTooltip')}
      onPointerDown={(e) => e.preventDefault()}
      onClick={handleClick}
    >
      <InstallAppIcon />
      <span id="pwaInstallLabel">{translate(lang, 'installApp')}</span>
    </button>
  );
}

interface IOSInstallGuideModalProps {
  open: boolean;
  lang: Lang;
  onClose: () => void;
}

export function IOSInstallGuideModal({ open, lang, onClose }: IOSInstallGuideModalProps) {
  return (
    <div
      id="iosInstallModal"
      className={open ? 'show' : ''}
      onClick={(e) => {
        if (e.target === e.currentTarget) onClose();
      }}
    >
      <div className="modal-card">
        <div className="modal-title">{translate(lang, 'installIosTitle')}</div>
        <div className="ios-install-body">
          <div className="ios-install-step">
            <span className="ios-step-num">1</span>
            <span>{translate(lang, 'installIosStep1')}</span>
          </div>
          <div className="ios-install-step">
            <span className="ios-step-num">2</span>
            <span>{translate(lang, 'installIosStep2')}</span>
          </div>
          <div className="ios-install-step">
            <span className="ios-step-num">3</span>
            <span>{translate(lang, 'installIosStep3')}</span>
          </div>
          <button type="button" className="modal-btn ok" onClick={onClose}>
            {translate(lang, 'closeLabel')}
          </button>
        </div>
      </div>
    </div>
  );
}
