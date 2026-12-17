/**
 * Bộ xử lý Canvas 2D hiệu năng cao (WYSIWYG chung cho preview, chụp ảnh và tải ảnh từ album).
 * Giữ nguyên layout chữ màu 2 cột, bóng mềm và logo công ty góc trên-phải.
 */

import { stageForPhoto } from '../data/suggestions';
import type { OverlayFields } from '../types';
import { getCurrentTimeString } from './device';

export const LOGO_URL = 'https://i.ibb.co/SwW8gKJK/Pico-Play-We-Create-Fun-Colour-White.png';

export interface CropRect {
  sx: number;
  sy: number;
  sw: number;
  sh: number;
}

/**
 * Tính vùng crop từ nguồn (video) để lấp đầy khung đích mà KHÔNG méo hình
 * (thay thế CSS object-fit vốn không hỗ trợ cho canvas trên Safari).
 */
export function computeCoverCrop(
  srcW: number,
  srcH: number,
  dstW: number,
  dstH: number
): CropRect {
  const srcRatio = srcW / srcH;
  const dstRatio = dstW / dstH;
  let sx: number;
  let sy: number;
  let sw: number;
  let sh: number;
  if (srcRatio > dstRatio) {
    sh = srcH;
    sw = srcH * dstRatio;
    sx = (srcW - sw) / 2;
    sy = 0;
  } else {
    sw = srcW;
    sh = srcW / dstRatio;
    sx = 0;
    sy = (srcH - sh) / 2;
  }
  return { sx, sy, sw, sh };
}

/**
 * Vẽ vùng crop của video lên canvas đích; tự xoay 90° ngược chiều kim đồng hồ
 * khi đang ở chế độ xoay giả mà video trả về khung dọc.
 */
export function drawVideoCrop(
  context: CanvasRenderingContext2D,
  video: HTMLVideoElement,
  vw: number,
  vh: number,
  dstW: number,
  dstH: number,
  crop: CropRect,
  rot: boolean
): void {
  if (!rot) {
    context.drawImage(video, crop.sx, crop.sy, crop.sw, crop.sh, 0, 0, dstW, dstH);
    return;
  }
  context.save();
  context.scale(dstW / crop.sw, dstH / crop.sh);
  context.translate(-crop.sx, -crop.sy);
  context.transform(0, -1, 1, 0, 0, vw);
  context.drawImage(video, 0, 0, vw, vh);
  context.restore();
}

interface TextPart {
  text: string;
  color: string;
}

/**
 * Vẽ 6 trường thông tin "Nhãn : giá trị" ở đáy ảnh (2 cột trái/phải), tự xuống dòng khi dài.
 */
export function drawOverlayText(
  context: CanvasRenderingContext2D,
  w: number,
  h: number,
  fields: OverlayFields,
  timeStr: string = getCurrentTimeString()
): void {
  const item = fields.item.trim();
  const project = fields.project.trim();
  const team = fields.team.trim();
  const stage = stageForPhoto(fields.stage.trim());
  const progress = `${fields.progress}%`;
  const time = timeStr;

  const fontSize = Math.max(9, Math.round(w * 0.026));
  const lineHeight = fontSize * 1.3;
  context.textBaseline = 'alphabetic';
  context.font = `800 ${fontSize}px Arial, sans-serif`;

  const leftX = w * 0.035;
  const rightEdgeX = w * 0.965;
  const colDivider = w * 0.46;
  const colGap = w * 0.02;
  const maxWidthLeft = Math.max(fontSize * 3, colDivider - leftX - colGap);
  const maxWidthRight = Math.max(fontSize * 3, rightEdgeX - colDivider - colGap);
  const VALUE_COLOR = '#ffffff';

  function wrapVarying(text: string, firstMax: number, restMax: number): string[] {
    const lines: string[] = [];
    let currentMax = firstMax;

    function hardBreak(str: string): string {
      let chunk = '';
      for (const ch of str) {
        const test = chunk + ch;
        if (chunk && context.measureText(test).width > currentMax) {
          lines.push(chunk);
          chunk = ch;
          currentMax = restMax;
        } else {
          chunk = test;
        }
      }
      return chunk;
    }

    const words = text.split(' ');
    let line = '';
    for (const word of words) {
      if (context.measureText(word).width > currentMax) {
        if (line) {
          lines.push(line);
          line = '';
          currentMax = restMax;
        }
        line = hardBreak(word);
        continue;
      }
      const test = line ? `${line} ${word}` : word;
      if (context.measureText(test).width > currentMax) {
        lines.push(line);
        line = word;
        currentMax = restMax;
      } else {
        line = test;
      }
    }
    if (line) lines.push(line);
    return lines;
  }

  function buildFieldLines(
    label: string,
    value: string,
    maxWidth: number,
    labelColor: string
  ): TextPart[][] {
    if (!value) return [];
    const labelText = `${label} : `;
    const labelWidth = context.measureText(labelText).width;
    const firstMax = Math.max(fontSize * 2, maxWidth - labelWidth);
    const valueLines = wrapVarying(value, firstMax, maxWidth);
    return valueLines.map((lineText, idx) => {
      if (idx === 0) {
        return [
          { text: labelText, color: labelColor },
          { text: lineText, color: VALUE_COLOR },
        ];
      }
      return [{ text: lineText, color: VALUE_COLOR }];
    });
  }

  function drawParts(parts: TextPart[], xRef: number, y: number, align: 'left' | 'right'): void {
    context.textAlign = 'left';
    let totalWidth = 0;
    for (const p of parts) totalWidth += context.measureText(p.text).width;
    let cx = align === 'right' ? xRef - totalWidth : xRef;

    context.shadowColor = 'rgba(0,0,0,.8)';
    context.shadowBlur = fontSize * 0.26;
    context.shadowOffsetX = 0;
    context.shadowOffsetY = fontSize * 0.05;
    for (const p of parts) {
      context.fillStyle = p.color;
      context.fillText(p.text, cx, y);
      cx += context.measureText(p.text).width;
    }
    context.shadowColor = 'transparent';
    context.shadowBlur = 0;
  }

  const itemLines = buildFieldLines('Item', item, maxWidthLeft, '#ff2d2d');
  const teamLines = buildFieldLines('Team', team, maxWidthRight, '#ffc800');
  const stageLines = buildFieldLines('Stage', stage, maxWidthLeft, '#ff8000');
  const progressLines = buildFieldLines('Progress', progress, maxWidthLeft, '#3aaaff');
  const projectLines = buildFieldLines('Project', project, maxWidthRight, '#ff8000');
  const timeLines = buildFieldLines('Time', time, maxWidthRight, '#3aaaff');

  const leftLineCount = itemLines.length + stageLines.length + progressLines.length;
  const rightLineCount = teamLines.length + projectLines.length + timeLines.length;
  const maxLineCount = Math.max(leftLineCount, rightLineCount, 1);

  const bottomPad = fontSize * 0.9;
  const startY = h - bottomPad - (maxLineCount - 1) * lineHeight;

  function drawColumn(
    x: number,
    groups: { lines: TextPart[][] }[],
    align: 'left' | 'right'
  ): void {
    let y = startY;
    for (const group of groups) {
      for (const lineParts of group.lines) {
        drawParts(lineParts, x, y, align);
        y += lineHeight;
      }
    }
  }

  drawColumn(
    leftX,
    [{ lines: itemLines }, { lines: stageLines }, { lines: progressLines }],
    'left'
  );

  // Cột phải: căn TRÁI các dòng theo dòng dài nhất và dồn sát lề phải 96.5%
  const rightGroups = [{ lines: teamLines }, { lines: projectLines }, { lines: timeLines }];
  let rightBlockWidth = 0;
  for (const g of rightGroups) {
    for (const parts of g.lines) {
      let wLine = 0;
      for (const p of parts) wLine += context.measureText(p.text).width;
      if (wLine > rightBlockWidth) rightBlockWidth = wLine;
    }
  }
  drawColumn(rightEdgeX - rightBlockWidth, rightGroups, 'left');
}

/**
 * Vẽ logo công ty ở góc trên-phải (chiếm 22% chiều rộng ảnh).
 */
export function drawLogo(
  context: CanvasRenderingContext2D,
  w: number,
  h: number,
  logoImg: HTMLImageElement | null
): void {
  if (!logoImg || !logoImg.complete || !logoImg.naturalWidth) return;
  const logoW = w * 0.22;
  const logoH = logoW * (logoImg.naturalHeight / logoImg.naturalWidth);
  const marginX = w * 0.03;
  const marginY = h * 0.025;
  context.drawImage(logoImg, w - logoW - marginX, marginY, logoW, logoH);
}

/**
 * Xuất canvas sang Blob JPEG bất đồng bộ (nhẹ bộ nhớ và mượt hơn toDataURL trên iOS/Android).
 */
export function canvasToJpegBlob(canvas: HTMLCanvasElement, quality = 0.95): Promise<Blob | null> {
  return new Promise((resolve) => {
    canvas.toBlob((blob) => resolve(blob), 'image/jpeg', quality);
  });
}

/**
 * Đóng dấu chữ + logo lên ảnh tải từ album (cạnh dài tối đa 2400px, JPEG 0.95).
 */
export async function stampUploadedFile(
  file: File,
  fields: OverlayFields,
  logoImg: HTMLImageElement | null
): Promise<Blob | null> {
  const MAX_SIDE = 2400;

  // Ưu tiên createImageBitmap (giải mã ngoài main thread, tự xoay đúng hướng EXIF)
  if (typeof createImageBitmap === 'function') {
    try {
      const bitmap = await createImageBitmap(file);
      const scale = Math.min(1, MAX_SIDE / Math.max(bitmap.width, bitmap.height));
      const out = document.createElement('canvas');
      out.width = Math.max(1, Math.round(bitmap.width * scale));
      out.height = Math.max(1, Math.round(bitmap.height * scale));
      const octx = out.getContext('2d', { alpha: false });
      if (!octx) {
        bitmap.close();
        return null;
      }
      octx.drawImage(bitmap, 0, 0, out.width, out.height);
      bitmap.close();
      drawOverlayText(octx, out.width, out.height, fields);
      drawLogo(octx, out.width, out.height, logoImg);
      return await canvasToJpegBlob(out, 0.95);
    } catch {
      // Fallback sang HTMLImageElement bên dưới
    }
  }

  return new Promise((resolve) => {
    const url = URL.createObjectURL(file);
    const img = new Image();
    img.onload = async () => {
      try {
        const scale = Math.min(1, MAX_SIDE / Math.max(img.naturalWidth, img.naturalHeight));
        const out = document.createElement('canvas');
        out.width = Math.max(1, Math.round(img.naturalWidth * scale));
        out.height = Math.max(1, Math.round(img.naturalHeight * scale));
        const octx = out.getContext('2d', { alpha: false });
        if (!octx) {
          URL.revokeObjectURL(url);
          resolve(null);
          return;
        }
        octx.drawImage(img, 0, 0, out.width, out.height);
        URL.revokeObjectURL(url);
        drawOverlayText(octx, out.width, out.height, fields);
        drawLogo(octx, out.width, out.height, logoImg);
        resolve(await canvasToJpegBlob(out, 0.95));
      } catch {
        URL.revokeObjectURL(url);
        resolve(null);
      }
    };
    img.onerror = () => {
      URL.revokeObjectURL(url);
      resolve(null);
    };
    img.src = url;
  });
}
