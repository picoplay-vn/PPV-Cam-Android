/**
 * Khối phóng to cho Progress (%): ô nhập số lớn đồng bộ 2 chiều với thanh trượt.
 * Không tự đóng khi mất focus để kéo thanh trượt mượt mà trên di động.
 */

import { useEffect, useRef, type CSSProperties } from 'react';
import { translate } from '../i18n';
import type { Lang } from '../types';

interface BigProgressOverlayProps {
  open: boolean;
  value: number;
  lang: Lang;
  onChange: (nextVal: number) => void;
  onCancel: () => void;
  onConfirm: () => void;
}

export function BigProgressOverlay({
  open,
  value,
  lang,
  onChange,
  onCancel,
  onConfirm,
}: BigProgressOverlayProps) {
  const inputRef = useRef<HTMLInputElement>(null);

  useEffect(() => {
    if (!open) return;
    const timer = setTimeout(() => {
      inputRef.current?.focus();
    }, 20);
    return () => clearTimeout(timer);
  }, [open]);

  const clampPct = (raw: string | number) => {
    let n = Math.round(Number(raw));
    if (Number.isNaN(n)) n = 0;
    return Math.max(0, Math.min(100, n));
  };

  const sliderStyle = {
    '--big-progress-pct': `${value}%`,
  } as CSSProperties;

  return (
    <div id="bigProgressWrap" className={open ? 'show' : ''}>
      <div id="bigProgressCard">
        <div id="bigProgressLabel">{translate(lang, 'phProgress')}</div>
        <div id="bigProgressValue">
          <input
            id="bigProgressInput"
            ref={inputRef}
            type="number"
            min={0}
            max={100}
            step={1}
            inputMode="numeric"
            value={value}
            onChange={(e) => onChange(clampPct(e.target.value))}
            onKeyDown={(e) => {
              if (e.key === 'Enter') {
                e.preventDefault();
                inputRef.current?.blur();
                onConfirm();
              }
            }}
          />
          <span id="bigProgressPercentSign">%</span>
        </div>
        <input
          id="bigProgressSlider"
          type="range"
          min={0}
          max={100}
          step={1}
          value={value}
          style={sliderStyle}
          onChange={(e) => onChange(clampPct(e.target.value))}
        />
      </div>
      <div id="bigProgressActions">
        <button
          type="button"
          id="bigProgressCancel"
          className="bigEditBtn"
          onPointerDown={(e) => e.preventDefault()}
          onClick={() => {
            inputRef.current?.blur();
            onCancel();
          }}
        >
          ✕ <span id="bigProgressCancelLabel">{translate(lang, 'cancelLabel')}</span>
        </button>
        <button
          type="button"
          id="bigProgressOk"
          className="bigEditBtn"
          onPointerDown={(e) => e.preventDefault()}
          onClick={() => {
            inputRef.current?.blur();
            onConfirm();
          }}
        >
          ✓ <span id="bigProgressOkLabel">{translate(lang, 'confirmLabel')}</span>
        </button>
      </div>
    </div>
  );
}
