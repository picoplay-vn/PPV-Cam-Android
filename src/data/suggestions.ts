/**
 * Danh sách gợi ý Project và cây 2 cấp Công đoạn (Stage)
 * Chữ in lên ảnh luôn là tiếng Anh nhờ hàm stageForPhoto().
 */

import type { Lang } from '../types';

export type BilingualPair = readonly [en: string, vi: string];

export interface StageNode {
  n: BilingualPair;
  kids: readonly BilingualPair[];
}

export const STAGE_TREE: readonly StageNode[] = [
  {
    n: ['GRC', 'Xi măng'],
    kids: [
      ['Carving Coat', 'Đắp lớp phủ'],
      ['Mesh Assembly', 'Bắn Lưới'],
      ['Scratch Coat', 'Đắp vữa'],
      ['Touch up', 'Dặm lại'],
      ['Sanding', 'Mài'],
    ],
  },
  {
    n: ['FRP', 'Nhựa'],
    kids: [
      ['Master', 'Mẫu'],
      ['Silicone Moulding', 'Khuôn silicon'],
      ['Moulding', 'Khuôn nhựa'],
      ['Casting', 'Đổ nhựa'],
      ['Assembly', 'Lắp ráp'],
      ['Grinding', 'Mài'],
      ['Touch up', 'Dặm'],
    ],
  },
  {
    n: ['Steel', 'Thép'],
    kids: [
      ['Cutting', 'Cắt'],
      ['Tack Welding', 'Hàn Đính'],
      ['Welding', 'Hàn chết'],
      ['Cleaning', 'Vệ sinh'],
      ['Install', 'Lắp đặt'],
      ['Assembly', 'Lắp ráp'],
    ],
  },
  {
    n: ['Joinery', 'Mộc'],
    kids: [
      ['Cutting', 'Xẻ gỗ'],
      ['Assembly', 'Lắp ráp'],
      ['Grinding', 'Mài'],
      ['Apply Laminate', 'Dán Laminate'],
    ],
  },
  {
    n: ['CNC', 'CNC'],
    kids: [
      ['Cutting', 'Phay'],
      ['Programming', 'Làm trình'],
    ],
  },
  {
    n: ['Painting', 'Sơn'],
    kids: [
      ['Primer', 'Sơn lót'],
      ['Top coat', 'Sơn hoàn thiện'],
    ],
  },
  {
    n: ['Primer', 'Sơn lót'],
    kids: [
      ['Package', 'Khung hàng'],
      ['Item', 'Sản Phẩm'],
    ],
  },
  {
    n: ['Forklift', 'Xe nâng'],
    kids: [
      ['Install', 'Lắp đặt'],
      ['Wrapping', 'Bọc hàng'],
      ['Load into the frame', 'Đóng hàng vào khung'],
      ['Loading container', 'Đóng khung vào container'],
      ['Transportation', 'Vận chuyển hàng'],
      ['Attach wood to the frame', 'Bắn gỗ vào khung'],
    ],
  },
];

export const PROJECT_SUGGESTIONS: readonly string[] = [
  'SEV656',
  'SEV657',
  'SEV656,657',
  'VRL562',
  'SEV655',
  'SEV658',
  'SEV659',
  'SEV660',
];

export const STAGE_SEP = ' - ';
export const STAGE_SPLIT = /\s+-\s*/;

export function stageText(pair: BilingualPair, lang: Lang): string {
  return lang === 'vi' ? pair[1] : pair[0];
}

function sameText(pair: BilingualPair, lowerVal: string): boolean {
  return lowerVal === pair[0].toLowerCase() || lowerVal === pair[1].toLowerCase();
}

export function findStageNode(value: string): StageNode | null {
  const low = value.toLowerCase();
  return STAGE_TREE.find((node) => sameText(node.n, low)) || null;
}

/**
 * Chữ in lên ảnh luôn là tiếng Anh, dạng "GRC - Mesh Assembly".
 * Phần nào khớp gợi ý thì đổi về tiếng Anh; chữ người dùng tự gõ thì giữ nguyên.
 */
export function stageForPhoto(value: string): string {
  const parts = value.split(STAGE_SPLIT).map((x) => x.trim());
  if (parts.length > 1 && parts[parts.length - 1] === '') parts.pop();
  const node = findStageNode(parts[0]);
  if (!node) return value;
  parts[0] = node.n[0];
  if (parts.length > 1) {
    const kid = node.kids.find((k) => sameText(k, parts[1].toLowerCase()));
    if (kid) parts[1] = kid[0];
  }
  return parts.join(STAGE_SEP);
}

/**
 * Đổi giá trị công đoạn (nếu khớp gợi ý) sang ngôn ngữ giao diện hiện tại.
 */
export function translateStage(value: string, lang: Lang): string {
  const parts = value.split(STAGE_SPLIT).map((x) => x.trim());
  const node = findStageNode(parts[0]);
  if (!node) return value;
  parts[0] = stageText(node.n, lang);
  if (parts.length > 1) {
    const kid = node.kids.find((k) => sameText(k, parts[1].toLowerCase()));
    if (kid) parts[1] = stageText(kid, lang);
  }
  return parts.join(STAGE_SEP);
}

/**
 * Quy tắc tự điền: Tên tổ trưởng là "Nhuần" (không phân biệt hoa/thường, có hay không dấu)
 * thì Công đoạn tự đặt thành "Xe nâng" / "Forklift" (giữ nguyên mục con nếu đã thuộc Xe nâng).
 */
const TEAM_AUTO_STAGE: Record<string, string> = {
  nhuan: 'Forklift',
};

function normKey(v: string): string {
  return v
    .trim()
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .replace(/đ/g, 'd');
}

export function resolveTeamAutoStage(
  teamValue: string,
  currentStageValue: string,
  lang: Lang
): string | null {
  const stageEn = TEAM_AUTO_STAGE[normKey(teamValue)];
  if (!stageEn) return null;
  const node = STAGE_TREE.find((n) => n.n[0] === stageEn);
  if (!node) return null;
  // Nếu Công đoạn đã thuộc Xe nâng thì giữ nguyên mục con
  if (findStageNode(currentStageValue.split(STAGE_SPLIT)[0].trim()) === node) {
    return null;
  }
  return stageText(node.n, lang);
}
