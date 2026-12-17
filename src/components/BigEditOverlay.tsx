/**
 * Ô nhập phóng to đè lên khung camera (#bigEditWrap) để tránh bàn phím che panel phía dưới.
 * Hỗ trợ gợi ý Project và cây 2 cấp Stage, không tự bật bàn phím ở ô có gợi ý.
 */

import { useEffect, useRef, useState } from 'react';
import {
  findStageNode,
  PROJECT_SUGGESTIONS,
  STAGE_SEP,
  STAGE_SPLIT,
  STAGE_TREE,
  stageText,
} from '../data/suggestions';
import { translate, type TranslationKey } from '../i18n';
import type { FieldKey, Lang } from '../types';

interface BigEditOverlayProps {
  activeField: FieldKey | null;
  value: string;
  lang: Lang;
  onChange: (nextVal: string) => void;
  onCancel: () => void;
  onConfirm: () => void;
  onCloseKeep: () => void;
}

const FIELD_META: Record<FieldKey, { colorClass: string; phKey: TranslationKey }> = {
  item: { colorClass: 'field-item', phKey: 'phItem' },
  project: { colorClass: 'field-project', phKey: 'phProject' },
  team: { colorClass: 'field-team', phKey: 'phTeam' },
  stage: { colorClass: 'field-stage', phKey: 'phStage' },
};

export function BigEditOverlay({
  activeField,
  value,
  lang,
  onChange,
  onCancel,
  onConfirm,
  onCloseKeep,
}: BigEditOverlayProps) {
  const wrapRef = useRef<HTMLDivElement>(null);
  const inputRef = useRef<HTMLInputElement>(null);
  const [stageView, setStageView] = useState<number>(-1);

  const isOpen = activeField !== null;
  const suggestMode =
    activeField === 'stage' ? 'stage' : activeField === 'project' ? 'project' : null;
  const meta = activeField ? FIELD_META[activeField] : FIELD_META.item;

  // Đồng bộ cây gợi ý Stage và trạng thái focus khi mở ô mới
  useEffect(() => {
    if (!activeField) return;
    if (activeField === 'stage') {
      const node = findStageNode(value.split(STAGE_SPLIT)[0].trim());
      setStageView(node ? STAGE_TREE.indexOf(node) : -1);
    } else {
      setStageView(-1);
    }

    // Chỉ tự bật bàn phím cho ô không có chip gợi ý (Item / Team)
    if (activeField === 'item' || activeField === 'team') {
      const timer = setTimeout(() => {
        inputRef.current?.focus();
      }, 20);
      return () => clearTimeout(timer);
    }
    inputRef.current?.blur();
  }, [activeField]); // eslint-disable-line react-hooks/exhaustive-deps

  // Đóng và giữ nội dung khi chạm ra ngoài (trừ nút ngôn ngữ và theme)
  useEffect(() => {
    if (!isOpen) return;
    const handlePointerDown = (e: PointerEvent) => {
      const target = e.target as Node | null;
      if (!target) return;
      if (wrapRef.current?.contains(target)) return;
      const langEl = document.getElementById('langBtn');
      const themeEl = document.getElementById('themeBtn');
      if (langEl?.contains(target) || themeEl?.contains(target)) return;
      onCloseKeep();
    };
    document.addEventListener('pointerdown', handlePointerDown, true);
    return () => document.removeEventListener('pointerdown', handlePointerDown, true);
  }, [isOpen, onCloseKeep]);

  const activeStageNode =
    suggestMode === 'stage' && stageView >= 0 ? STAGE_TREE[stageView] : null;

  return (
    <div id="bigEditWrap" ref={wrapRef} className={isOpen ? 'show' : ''}>
      <div id="bigEditBox" className={value.length > 0 ? 'hasText' : ''}>
        <input
          id="bigEdit"
          ref={inputRef}
          type="text"
          autoComplete="off"
          maxLength={40}
          className={meta.colorClass}
          placeholder={translate(lang, meta.phKey)}
          value={value}
          onChange={(e) => onChange(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === 'Enter') {
              e.preventDefault();
              inputRef.current?.blur();
              onConfirm();
            }
          }}
        />
        <button
          type="button"
          id="bigEditClear"
          aria-label={translate(lang, 'clearLabel')}
          title={translate(lang, 'clearLabel')}
          onPointerDown={(e) => e.preventDefault()}
          onClick={() => {
            onChange('');
            if (suggestMode === 'stage') setStageView(-1);
          }}
        >
          ✕
        </button>
      </div>

      <div id="bigEditSuggest" className={suggestMode !== null ? 'show' : ''}>
        {suggestMode === 'project' &&
          PROJECT_SUGGESTIONS.map((proj) => (
            <button
              key={proj}
              type="button"
              className="suggestChip"
              onPointerDown={(e) => e.preventDefault()}
              onClick={() => onChange(proj)}
            >
              {proj}
            </button>
          ))}

        {suggestMode === 'stage' && !activeStageNode &&
          STAGE_TREE.map((node, i) => {
            const label = stageText(node.n, lang);
            return (
              <button
                key={node.n[0]}
                type="button"
                className="suggestChip"
                onPointerDown={(e) => e.preventDefault()}
                onClick={() => {
                  onChange(label + STAGE_SEP);
                  setStageView(i);
                }}
              >
                {label}
              </button>
            );
          })}

        {suggestMode === 'stage' && activeStageNode && (
          <>
            <button
              type="button"
              className="suggestChip back"
              onPointerDown={(e) => e.preventDefault()}
              onClick={() => setStageView(-1)}
            >
              ‹ {stageText(activeStageNode.n, lang)}
            </button>
            {activeStageNode.kids.map((kid) => {
              const parentText = stageText(activeStageNode.n, lang);
              const kidText = stageText(kid, lang);
              return (
                <button
                  key={kid[0]}
                  type="button"
                  className="suggestChip"
                  onPointerDown={(e) => e.preventDefault()}
                  onClick={() => onChange(parentText + STAGE_SEP + kidText)}
                >
                  {kidText}
                </button>
              );
            })}
          </>
        )}
      </div>

      <div id="bigEditHint" className={suggestMode !== null ? 'show' : ''}>
        {translate(lang, 'bigEditHint')}
      </div>

      <div id="bigEditActions">
        <button
          type="button"
          id="bigEditCancel"
          className="bigEditBtn"
          onPointerDown={(e) => e.preventDefault()}
          onClick={() => {
            inputRef.current?.blur();
            onCancel();
          }}
        >
          ✕ <span id="bigEditCancelLabel">{translate(lang, 'cancelLabel')}</span>
        </button>
        <button
          type="button"
          id="bigEditOk"
          className="bigEditBtn"
          onPointerDown={(e) => e.preventDefault()}
          onClick={() => {
            inputRef.current?.blur();
            onConfirm();
          }}
        >
          ✓ <span id="bigEditOkLabel">{translate(lang, 'confirmLabel')}</span>
        </button>
      </div>
    </div>
  );
}
