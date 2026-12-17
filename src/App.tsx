/**
 * @license
 * SPDX-License-Identifier: Apache-2.0
 */

import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { BigEditOverlay } from './components/BigEditOverlay';
import { BigProgressOverlay } from './components/BigProgressOverlay';
import { GalleryModal } from './components/GalleryModal';
import {
  FlagUSIcon,
  FlagVNIcon,
  GalleryStackIcon,
  ReloadCameraIcon,
  UploadAlbumIcon,
} from './components/Icons';
import { IOSInstallGuideModal, PWAInstallButton } from './components/PWAInstallButton';
import { PreviewModal } from './components/PreviewModal';
import { UploadReviewModal } from './components/UploadReviewModal';
import { resolveTeamAutoStage, translateStage } from './data/suggestions';
import { useOnlineStatus } from './hooks/useOnlineStatus';
import { usePWAInstall } from './hooks/usePWAInstall';
import { translate, type TranslationKey } from './i18n';
import type {
  FieldKey,
  GalleryItem,
  Lang,
  OverlayFields,
  PendingPreview,
  Theme,
  UploadBatchItem,
} from './types';
import {
  canvasToJpegBlob,
  computeCoverCrop,
  drawLogo,
  drawOverlayText,
  drawVideoCrop,
  LOGO_URL,
  stampUploadedFile,
} from './utils/canvasEngine';
import {
  galleryFileName,
  getCurrentTimeString,
  isAndroid,
  isIPhoneSafari,
  nextImageNumber,
  sharePhotoItems,
  todayKey,
  triggerDownload,
} from './utils/device';
import {
  deletePhotoRecords,
  loadTodayGallery,
  MAX_GALLERY_ITEMS,
  putPhotoRecord,
} from './utils/galleryDb';

const FIELDS_KEY = 'ppv_fields_v1';
const FORCE_LAND_KEY = 'ppv_force_landscape';
const THEME_KEY = 'cam_theme';
const LANG_KEY = 'cam_lang';

interface ExtendedTrackCapabilities extends MediaTrackCapabilities {
  frameRate?: { min?: number; max?: number };
  focusMode?: string[];
  exposureMode?: string[];
  whiteBalanceMode?: string[];
}

interface ImageCaptureLike {
  takePhoto: (photoSettings?: { imageWidth?: number; imageHeight?: number }) => Promise<Blob>;
}

interface WindowWithImageCapture extends Window {
  ImageCapture?: new (track: MediaStreamTrack) => ImageCaptureLike;
}

function getInitialTheme(): Theme {
  try {
    const saved = localStorage.getItem(THEME_KEY);
    if (saved === 'light' || saved === 'dark') return saved;
  } catch {
    // Bỏ qua lỗi bộ nhớ
  }
  try {
    if (window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches) {
      return 'light';
    }
  } catch {
    // Bỏ qua
  }
  return 'dark';
}

function getInitialLang(): Lang {
  try {
    const saved = localStorage.getItem(LANG_KEY);
    if (saved === 'vi' || saved === 'en') return saved;
  } catch {
    // Bỏ qua lỗi bộ nhớ
  }
  return 'vi';
}

function loadInitialFields(): OverlayFields {
  const base: OverlayFields = { item: '', project: '', team: '', stage: '', progress: 0 };
  try {
    const raw = localStorage.getItem(FIELDS_KEY);
    if (!raw) return base;
    const data = JSON.parse(raw) as Partial<OverlayFields>;
    if (typeof data.item === 'string') base.item = data.item;
    if (typeof data.project === 'string') base.project = data.project;
    if (typeof data.team === 'string') base.team = data.team;
    if (typeof data.stage === 'string') base.stage = data.stage;
  } catch {
    // Bỏ qua lỗi bộ nhớ
  }
  return base;
}

function getInitialForceLandscape(): boolean {
  try {
    return localStorage.getItem(FORCE_LAND_KEY) === '1';
  } catch {
    return false;
  }
}

export default function App() {
  const isIosSafari = useMemo(() => isIPhoneSafari(), []);
  const isAndroidDevice = useMemo(() => isAndroid(), []);
  const isOnline = useOnlineStatus();
  const pwaInstall = usePWAInstall();

  const [theme, setTheme] = useState<Theme>(getInitialTheme);
  const [lang, setLang] = useState<Lang>(getInitialLang);
  const [fields, setFields] = useState<OverlayFields>(loadInitialFields);
  const [forceWanted, setForceWanted] = useState<boolean>(getInitialForceLandscape);
  const [isLandscapeUI, setIsLandscapeUI] = useState<boolean>(false);

  // Camera status
  const [camStatusKey, setCamStatusKey] = useState<TranslationKey | null>('camLoading');

  // Big Edit & Big Progress overlays
  const [activeField, setActiveField] = useState<FieldKey | null>(null);
  const bigEditOrigRef = useRef<string>('');
  const [progressOverlayOpen, setProgressOverlayOpen] = useState(false);
  const bigProgressOrigRef = useRef<number>(0);

  // Toast & Flash
  const [toastMsg, setToastMsg] = useState('');
  const [toastVisible, setToastVisible] = useState(false);
  const toastTimerRef = useRef<number | null>(null);
  const [flashOn, setFlashOn] = useState(false);

  // Modals: Preview, Gallery, Lightbox, Batch Upload, iOS Install Guide
  const [pendingPreview, setPendingPreview] = useState<PendingPreview | null>(null);
  const [gallery, setGallery] = useState<GalleryItem[]>([]);
  const galleryRef = useRef<GalleryItem[]>([]);
  const [galleryOpen, setGalleryOpen] = useState(false);
  const [selectedIds, setSelectedIds] = useState<Set<string>>(new Set());
  const [lightboxId, setLightboxId] = useState<string | null>(null);

  const [uploadBatch, setUploadBatch] = useState<UploadBatchItem[]>([]);
  const [uploadViewerIdx, setUploadViewerIdx] = useState<number | null>(null);
  const uploadBusyRef = useRef(false);
  const [iosGuideOpen, setIosGuideOpen] = useState(false);

  // DOM & Canvas Refs
  const camAreaRef = useRef<HTMLDivElement>(null);
  const camWrapRef = useRef<HTMLDivElement>(null);
  const topLeftRef = useRef<HTMLDivElement>(null);
  const topCenterRef = useRef<HTMLDivElement>(null);
  const videoRef = useRef<HTMLVideoElement>(null);
  const stageRef = useRef<HTMLCanvasElement>(null);
  const uploadInputRef = useRef<HTMLInputElement>(null);

  // Camera & Render loop refs (không gây re-render React mỗi khung hình)
  const streamRef = useRef<MediaStream | null>(null);
  const videoDevicesRef = useRef<MediaDeviceInfo[]>([]);
  const currentDeviceIdxRef = useRef<number>(-1);
  const videoDimsRef = useRef<{ vw: number; vh: number }>({ vw: 0, vh: 0 });
  const fieldsRef = useRef<OverlayFields>(fields);
  const langRef = useRef<Lang>(lang);
  const logoImgRef = useRef<HTMLImageElement | null>(null);
  const logoLoadedRef = useRef<boolean>(false);
  const overlayLastKeyRef = useRef<string>('');

  fieldsRef.current = fields;
  langRef.current = lang;
  galleryRef.current = gallery;

  const showToast = useCallback((msg: string, ms = 1800) => {
    setToastMsg(msg);
    setToastVisible(true);
    if (toastTimerRef.current !== null) window.clearTimeout(toastTimerRef.current);
    toastTimerRef.current = window.setTimeout(() => {
      setToastVisible(false);
    }, ms);
  }, []);

  const hideToast = useCallback(() => {
    if (toastTimerRef.current !== null) window.clearTimeout(toastTimerRef.current);
    setToastVisible(false);
  }, []);

  // Vẽ lớp chữ + logo lên canvas #stage trong suốt (chỉ chạy khi nội dung/phút/kích thước đổi, 0fps khi đứng yên)
  const renderOverlay = useCallback((force = false) => {
    const stage = stageRef.current;
    if (!stage || !stage.width || !stage.height) return;

    const w = stage.width;
    const h = stage.height;
    const f = fieldsRef.current;
    const timeStr = getCurrentTimeString();
    const key = `${w}x${h}|${f.item}|${f.project}|${f.team}|${f.stage}|${f.progress}|${timeStr}|${logoLoadedRef.current}`;
    if (!force && key === overlayLastKeyRef.current) return;

    overlayLastKeyRef.current = key;
    const ctx = stage.getContext('2d');
    if (!ctx) return;

    ctx.clearRect(0, 0, w, h);
    drawOverlayText(ctx, w, h, f, timeStr);
    drawLogo(ctx, w, h, logoLoadedRef.current ? logoImgRef.current : null);
  }, []);

  // Gắn class ios-safari và is-android lên <html> để tối ưu giao diện & GPU từng nền tảng
  useEffect(() => {
    if (isIosSafari) {
      document.documentElement.classList.add('ios-safari');
    }
    if (isAndroidDevice) {
      document.documentElement.classList.add('is-android');
    }
    return () => {
      document.documentElement.classList.remove('ios-safari');
      document.documentElement.classList.remove('is-android');
    };
  }, [isIosSafari, isAndroidDevice]);

  // Đồng bộ Theme & thanh trạng thái PWA (theme-color)
  useEffect(() => {
    document.documentElement.setAttribute('data-theme', theme);
    const metaTheme = document.querySelector('meta[name="theme-color"]');
    if (metaTheme) {
      metaTheme.setAttribute('content', theme === 'dark' ? '#0a0a0c' : '#eef1ee');
    }
    try {
      localStorage.setItem(THEME_KEY, theme);
    } catch {
      // Bỏ qua
    }
  }, [theme]);

  // Đồng bộ ngôn ngữ
  useEffect(() => {
    document.documentElement.lang = lang;
    try {
      localStorage.setItem(LANG_KEY, lang);
    } catch {
      // Bỏ qua
    }
  }, [lang]);

  // Lưu 4 trường văn bản vào localStorage (KHÔNG lưu Progress) và vẽ lại overlay
  useEffect(() => {
    renderOverlay();
    try {
      localStorage.setItem(
        FIELDS_KEY,
        JSON.stringify({
          item: fields.item,
          project: fields.project,
          team: fields.team,
          stage: fields.stage,
        })
      );
    } catch {
      // Bỏ qua
    }
  }, [fields, renderOverlay]);

  // Tải logo công ty (hỗ trợ Workbox CacheFirst khi mất mạng)
  useEffect(() => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    img.onload = () => {
      logoImgRef.current = img;
      logoLoadedRef.current = true;
      renderOverlay(true);
    };
    img.onerror = () => {
      logoLoadedRef.current = false;
      console.warn('Không tải được logo PNG');
    };
    img.src = LOGO_URL;
  }, [renderOverlay]);

  // Kiểm tra đồng hồ mỗi giây — chỉ vẽ lại canvas khi phút thực sự đổi
  useEffect(() => {
    const id = window.setInterval(() => renderOverlay(false), 1000);
    return () => window.clearInterval(id);
  }, [renderOverlay]);

  const isForcedLandscape = useCallback(
    () => document.documentElement.classList.contains('force-land'),
    []
  );

  const isNativeLandscape = useCallback(() => {
    if (window.matchMedia) return window.matchMedia('(orientation: landscape)').matches;
    return window.innerWidth > window.innerHeight;
  }, []);

  // Căn chỉnh thanh nút trên khung camera để không bao giờ đè lên logo (25% bên phải)
  const layoutTopControls = useCallback(() => {
    const wrap = camWrapRef.current;
    const left = topLeftRef.current;
    const center = topCenterRef.current;
    if (!wrap || !left || !center) return;

    const width = isForcedLandscape() ? wrap.offsetWidth : wrap.getBoundingClientRect().width;
    if (width < 2) return;

    const compact = width < 460;
    wrap.classList.toggle('compactTop', compact);
    wrap.classList.remove('tinyTop');
    wrap.style.removeProperty('--topCenterLeft');
    if (!compact) return;

    const startX = left.offsetLeft + left.offsetWidth + 6;
    wrap.style.setProperty('--topCenterLeft', `${startX}px`);
    const logoLeft = width * 0.75;
    if (startX + center.offsetWidth > logoLeft - 6) {
      wrap.classList.add('tinyTop');
    }
  }, [isForcedLandscape]);

  // Đồng bộ xoay video phần cứng khi đang ở chế độ xoay giả (html.force-land) mà camera trả khung dọc
  const syncVideoTransform = useCallback(
    (width: number, height: number) => {
      const video = videoRef.current;
      const wrap = camWrapRef.current;
      if (!video || !wrap) return;
      const vw = video.videoWidth || videoDimsRef.current.vw;
      const vh = video.videoHeight || videoDimsRef.current.vh;
      if (vw && vh) videoDimsRef.current = { vw, vh };

      const needRot = isForcedLandscape() && vh > vw;
      wrap.style.setProperty('--cam-w', `${width}px`);
      wrap.style.setProperty('--cam-h', `${height}px`);
      video.classList.toggle('rot-ccw', needRot);
    },
    [isForcedLandscape]
  );

  // Resize canvas overlay (đồng bộ kích thước CSS TRƯỚC khi return sớm để tránh lệch khi xoay máy)
  const resizeCanvas = useCallback(() => {
    const wrap = camWrapRef.current;
    const stage = stageRef.current;
    if (!wrap || !stage) return;

    const rect = isForcedLandscape()
      ? { width: wrap.offsetWidth, height: wrap.offsetHeight }
      : wrap.getBoundingClientRect();
    if (rect.width < 2 || rect.height < 2) return;

    layoutTopControls();
    syncVideoTransform(rect.width, rect.height);

    stage.style.width = `${rect.width}px`;
    stage.style.height = `${rect.height}px`;

    // Android giới hạn dpr tối đa 2 cho lớp overlay tĩnh để tiết kiệm VRAM mà chữ vẫn sắc nét
    const maxDpr = isAndroidDevice ? 2 : 3;
    const dpr = Math.min(window.devicePixelRatio || 1, maxDpr);
    const targetW = Math.max(1, Math.round(rect.width * dpr));
    const targetH = Math.max(1, Math.round(rect.height * dpr));

    if (stage.width === targetW && stage.height === targetH) return;
    stage.width = targetW;
    stage.height = targetH;
    renderOverlay(true);
  }, [isAndroidDevice, isForcedLandscape, layoutTopControls, renderOverlay, syncVideoTransform]);

  // Đồng bộ layout thanh nút trên khi nút Cài App / Ngôn ngữ thay đổi
  useEffect(() => {
    layoutTopControls();
  }, [lang, isLandscapeUI, pwaInstall.isInstallable, pwaInstall.isInstalled, pwaInstall.isIOS, layoutTopControls]);

  // Áp dụng chế độ xoay giả html.force-land
  const applyForcedLandscape = useCallback(
    (wanted: boolean) => {
      const nativeLand = isNativeLandscape();
      const on = wanted && !nativeLand;
      document.documentElement.classList.toggle('force-land', on);
      setIsLandscapeUI(nativeLand || on);
      resizeCanvas();
      [60, 200, 500].forEach((ms) => window.setTimeout(resizeCanvas, ms));
    },
    [isNativeLandscape, resizeCanvas]
  );

  useEffect(() => {
    applyForcedLandscape(forceWanted);
  }, [forceWanted, applyForcedLandscape]);

  // Theo dõi đổi kích thước & xoay màn hình
  useEffect(() => {
    const onResize = () => {
      const nativeLand = isNativeLandscape();
      setIsLandscapeUI(nativeLand || isForcedLandscape());
      resizeCanvas();
    };
    const onOrientChange = () => {
      applyForcedLandscape(forceWanted);
      [50, 150, 300, 500, 800].forEach((ms) => window.setTimeout(resizeCanvas, ms));
    };
    const onVisibility = () => {
      if (!document.hidden) resizeCanvas();
    };

    window.addEventListener('resize', onResize);
    window.addEventListener('orientationchange', onOrientChange);
    window.addEventListener('pageshow', resizeCanvas);
    document.addEventListener('visibilitychange', onVisibility);

    const orientMQ = window.matchMedia ? window.matchMedia('(orientation: landscape)') : null;
    const onMQChange = () => applyForcedLandscape(forceWanted);
    if (orientMQ) {
      if (orientMQ.addEventListener) orientMQ.addEventListener('change', onMQChange);
      else if (orientMQ.addListener) orientMQ.addListener(onMQChange);
    }

    let ro: ResizeObserver | null = null;
    if ('ResizeObserver' in window) {
      ro = new ResizeObserver(() => resizeCanvas());
      if (camAreaRef.current) ro.observe(camAreaRef.current);
      if (camWrapRef.current) ro.observe(camWrapRef.current);
    }

    return () => {
      window.removeEventListener('resize', onResize);
      window.removeEventListener('orientationchange', onOrientChange);
      window.removeEventListener('pageshow', resizeCanvas);
      document.removeEventListener('visibilitychange', onVisibility);
      if (orientMQ) {
        if (orientMQ.removeEventListener) orientMQ.removeEventListener('change', onMQChange);
        else if (orientMQ.removeListener) orientMQ.removeListener(onMQChange);
      }
      ro?.disconnect();
    };
  }, [applyForcedLandscape, forceWanted, isForcedLandscape, isNativeLandscape, resizeCanvas]);

  // ---------- Khởi chạy Camera + vòng lặp requestVideoFrameCallback ----------
  const refreshDeviceList = useCallback(async () => {
    try {
      const all = await navigator.mediaDevices.enumerateDevices();
      videoDevicesRef.current = all.filter((d) => d.kind === 'videoinput');
    } catch {
      videoDevicesRef.current = [];
    }
  }, []);

  const pickMainRearDeviceId = useCallback((): string | null => {
    const devs = videoDevicesRef.current;
    if (!devs.length) return null;
    const backs = devs.filter((d) => /back|rear|environment|sau/i.test(d.label));
    const mainBack = backs.find((d) => !/ultra|wide|tele|depth|macro/i.test(d.label));
    if (mainBack) return mainBack.deviceId;
    if (backs.length) return backs[0].deviceId;
    return null;
  }, []);

  const openStream = useCallback(
    async (constraintsVideo: MediaTrackConstraints | boolean) => {
      const video = videoRef.current;
      if (!video) return null;
      if (streamRef.current) {
        streamRef.current.getTracks().forEach((tr) => tr.stop());
        streamRef.current = null;
      }
      const stream = await navigator.mediaDevices.getUserMedia({
        video: constraintsVideo,
        audio: false,
      });
      streamRef.current = stream;

      const track = stream.getVideoTracks()[0];
      if (track) {
        // Ưu tiên độ mượt chuyển động & giảm độ trễ bộ đệm trên Chromium WebRTC
        if ('contentHint' in track) {
          try {
            track.contentHint = 'motion';
          } catch {
            // Bỏ qua nếu trình duyệt không hỗ trợ
          }
        }

        // Trên Android, hỏi trực tiếp phần cứng Camera2 mức FPS tối đa (60/120fps) + lấy nét/phơi sáng liên tục
        if (isAndroidDevice && typeof track.getCapabilities === 'function') {
          try {
            const caps = track.getCapabilities() as ExtendedTrackCapabilities;
            const adv: Record<string, unknown> = {};
            if (caps.focusMode?.includes('continuous')) adv.focusMode = 'continuous';
            if (caps.exposureMode?.includes('continuous')) adv.exposureMode = 'continuous';
            if (caps.whiteBalanceMode?.includes('continuous')) adv.whiteBalanceMode = 'continuous';

            const maxFps = caps.frameRate?.max;
            const applyObj: MediaTrackConstraints & { advanced?: Record<string, unknown>[] } = {};
            if (typeof maxFps === 'number' && maxFps > 30) {
              applyObj.frameRate = { ideal: Math.min(maxFps, 120) };
            }
            if (Object.keys(adv).length > 0) {
              applyObj.advanced = [adv];
            }
            if (applyObj.frameRate || applyObj.advanced) {
              await track.applyConstraints(applyObj);
            }
          } catch {
            // Giữ nguyên cấu hình mặc định nếu thiết bị từ chối constraint nâng cao
          }
        }
      }

      video.srcObject = stream;
      await video.play();
      videoDimsRef.current = {
        vw: video.videoWidth || 1280,
        vh: video.videoHeight || 720,
      };

      const settings = track?.getSettings ? track.getSettings() : {};
      if (settings.deviceId) {
        const idx = videoDevicesRef.current.findIndex((d) => d.deviceId === settings.deviceId);
        if (idx >= 0) currentDeviceIdxRef.current = idx;
      }
      return settings.deviceId || null;
    },
    [isAndroidDevice]
  );

  const startCamera = useCallback(
    async (deviceId?: string) => {
      setCamStatusKey('camLoading');
      try {
        // Android: mở khung ngắm 720p ở FPS tối đa (60-120fps) để giảm độ trễ ISP xuống thấp nhất;
        // khi chụp sẽ lấy ảnh độ phân giải cao qua ImageCapture.takePhoto() nếu thiết bị hỗ trợ.
        // iOS giữ 1080p vì WebKit đã rất mượt.
        const idealVideo: MediaTrackConstraints = isAndroidDevice
          ? {
              width: { ideal: 1280 },
              height: { ideal: 720 },
              frameRate: { ideal: 60, max: 120 },
            }
          : {
              width: { ideal: 1920 },
              height: { ideal: 1080 },
              frameRate: { ideal: 60 },
            };

        if (deviceId) {
          await openStream({ deviceId: { exact: deviceId }, ...idealVideo });
        } else {
          const activeDeviceId = await openStream({
            facingMode: { ideal: 'environment' },
            ...idealVideo,
          });
          await refreshDeviceList();
          const mainId = pickMainRearDeviceId();
          // Chỉ mở lại nếu stream hiện tại CHƯA phải ống kính sau chính (tránh mở 2 lần gây trễ trên Android)
          if (mainId && mainId !== activeDeviceId) {
            try {
              await openStream({ deviceId: { exact: mainId }, ...idealVideo });
            } catch {
              // Giữ nguyên stream hiện tại nếu không mở lại được
            }
          }
        }

        if (!videoDevicesRef.current.length) await refreshDeviceList();
        setCamStatusKey(null);
        resizeCanvas();
      } catch {
        try {
          await openStream({ facingMode: { ideal: 'environment' } });
          await refreshDeviceList();
          setCamStatusKey(null);
          resizeCanvas();
        } catch {
          try {
            await openStream(true);
            await refreshDeviceList();
            setCamStatusKey(null);
            resizeCanvas();
          } catch {
            setCamStatusKey('camError');
          }
        }
      }
    },
    [isAndroidDevice, openStream, pickMainRearDeviceId, refreshDeviceList, resizeCanvas]
  );

  // Mở camera một lần khi mount — không chạy vòng lặp rAF/rVFC vẽ lại video 30-60fps nữa
  useEffect(() => {
    startCamera();
    return () => {
      if (streamRef.current) {
        streamRef.current.getTracks().forEach((tr) => tr.stop());
        streamRef.current = null;
      }
    };
  }, [startCamera]);

  const handleSwitchCamera = () => {
    const devs = videoDevicesRef.current;
    if (devs.length < 2) {
      showToast(translate(lang, 'toastOneCam'));
      return;
    }
    const nextIdx = (currentDeviceIdxRef.current + 1) % devs.length;
    currentDeviceIdxRef.current = nextIdx;
    const dev = devs[nextIdx];
    startCamera(dev.deviceId).then(() => {
      showToast(dev.label || translate(lang, 'toastCamReloaded'));
    });
  };

  // ---------- Thư viện ảnh trong ngày (IndexedDB Blob) ----------
  const purgeOldPhotos = useCallback(() => {
    const today = todayKey(new Date());
    const current = galleryRef.current;
    const expired = current.filter((it) => todayKey(new Date(it.ts)) !== today);
    if (!expired.length) return;

    const expiredIds = expired.map((it) => it.id);
    expired.forEach((it) => URL.revokeObjectURL(it.objectUrl));
    deletePhotoRecords(expiredIds);

    setGallery((prev) => prev.filter((it) => !expiredIds.includes(it.id)));
    setSelectedIds((prev) => {
      const next = new Set(prev);
      expiredIds.forEach((id) => next.delete(id));
      return next;
    });
  }, []);

  useEffect(() => {
    let mounted = true;
    loadTodayGallery().then((items) => {
      if (!mounted) {
        items.forEach((it) => URL.revokeObjectURL(it.objectUrl));
        return;
      }
      setGallery(items);
    });

    // Hẹn giờ tự xoá lúc 00:00:01 khi app mở xuyên đêm
    let midnightTimer: number | null = null;
    const scheduleMidnightPurge = () => {
      const now = new Date();
      const next = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1, 0, 0, 1);
      midnightTimer = window.setTimeout(() => {
        purgeOldPhotos();
        scheduleMidnightPurge();
      }, next.getTime() - now.getTime());
    };
    scheduleMidnightPurge();

    const onVis = () => {
      if (!document.hidden) purgeOldPhotos();
    };
    document.addEventListener('visibilitychange', onVis);

    return () => {
      mounted = false;
      if (midnightTimer !== null) window.clearTimeout(midnightTimer);
      document.removeEventListener('visibilitychange', onVis);
      galleryRef.current.forEach((it) => URL.revokeObjectURL(it.objectUrl));
    };
  }, [purgeOldPhotos]);

  const addBlobToGallery = useCallback(
    (blob: Blob): GalleryItem => {
      purgeOldPhotos();
      const ts = Date.now();
      const item: GalleryItem = {
        id: `${ts}_${Math.random().toString(36).slice(2)}`,
        blob,
        objectUrl: URL.createObjectURL(blob),
        ts,
        no: nextImageNumber(),
      };
      putPhotoRecord({ id: item.id, blob: item.blob, ts: item.ts, no: item.no });

      setGallery((prev) => {
        const next = [item, ...prev];
        if (next.length > MAX_GALLERY_ITEMS) {
          const dropped = next.slice(MAX_GALLERY_ITEMS);
          dropped.forEach((d) => URL.revokeObjectURL(d.objectUrl));
          deletePhotoRecords(dropped.map((d) => d.id));
          return next.slice(0, MAX_GALLERY_ITEMS);
        }
        return next;
      });
      return item;
    },
    [purgeOldPhotos]
  );

  // ---------- Nhập liệu 4 ô văn bản & Progress ----------
  const handleOpenBigEdit = (key: FieldKey) => {
    bigEditOrigRef.current = fields[key];
    setActiveField(key);
  };

  const handleBigEditChange = (nextVal: string) => {
    if (!activeField) return;
    setFields((prev) => {
      const updated = { ...prev, [activeField]: nextVal };
      if (activeField === 'team') {
        const autoStage = resolveTeamAutoStage(nextVal, prev.stage, langRef.current);
        if (autoStage !== null) {
          updated.stage = autoStage;
        }
      }
      return updated;
    });
  };

  const handleBigEditCancel = () => {
    if (activeField) {
      const orig = bigEditOrigRef.current;
      setFields((prev) => ({ ...prev, [activeField]: orig }));
    }
    setActiveField(null);
  };

  const handleBigEditConfirm = () => {
    setActiveField(null);
  };

  const handleOpenProgress = () => {
    bigProgressOrigRef.current = fields.progress;
    setProgressOverlayOpen(true);
  };

  const handleCancelProgress = () => {
    setFields((prev) => ({ ...prev, progress: bigProgressOrigRef.current }));
    setProgressOverlayOpen(false);
  };

  // ---------- Đổi ngôn ngữ & Theme ----------
  const handleToggleLang = () => {
    const nextLang: Lang = lang === 'vi' ? 'en' : 'vi';
    setLang(nextLang);
    // Nếu đang mở ô Công đoạn thì dịch luôn chữ trong ô sang ngôn ngữ mới
    if (activeField === 'stage') {
      setFields((prev) => ({ ...prev, stage: translateStage(prev.stage, nextLang) }));
    }
  };

  const handleToggleTheme = () => {
    setTheme((prev) => (prev === 'dark' ? 'light' : 'dark'));
  };

  // ---------- Xoay Dọc / Ngang (hỗ trợ cả Android lock & iOS xoay giả) ----------
  const handleToggleOrientation = async () => {
    if (isForcedLandscape()) {
      setForceWanted(false);
      try {
        localStorage.setItem(FORCE_LAND_KEY, '0');
      } catch {
        // Bỏ qua
      }
      return;
    }

    const so = screen.orientation as ScreenOrientation & {
      lock?: (orientation: string) => Promise<void>;
    };
    const canLock = Boolean(so && typeof so.lock === 'function');

    if (isNativeLandscape()) {
      if (canLock && so.lock) {
        try {
          await so.lock('portrait');
        } catch {
          showToast(translate(lang, 'toastOrientRotatePhone'), 3500);
        }
      } else {
        setForceWanted(false);
        try {
          localStorage.setItem(FORCE_LAND_KEY, '0');
        } catch {
          // Bỏ qua
        }
        showToast(translate(lang, 'toastOrientRotatePhone'), 3500);
      }
      [100, 400, 900].forEach((ms) => window.setTimeout(resizeCanvas, ms));
      return;
    }

    if (canLock && so.lock) {
      try {
        const el = document.documentElement;
        if (!document.fullscreenElement && el.requestFullscreen) {
          await el.requestFullscreen();
        }
        await so.lock('landscape');
        [100, 400, 900].forEach((ms) => window.setTimeout(resizeCanvas, ms));
        return;
      } catch {
        // Không khoá được -> dùng xoay giả CSS
      }
    }

    setForceWanted(true);
    try {
      localStorage.setItem(FORCE_LAND_KEY, '1');
    } catch {
      // Bỏ qua
    }
  };

  // ---------- Chụp ảnh (trên Android dùng ImageCapture độ phân giải cao trong khi khung ngắm vẫn chạy 720p 60fps+) ----------
  const handleCapture = async () => {
    const video = videoRef.current;
    const stage = stageRef.current;
    const vw = video?.videoWidth || videoDimsRef.current.vw;
    const vh = video?.videoHeight || videoDimsRef.current.vh;
    if (!video || !stage || !vw || !vh || !stage.width || !stage.height) {
      showToast(translate(lang, 'toastCamNotReady'));
      return;
    }
    videoDimsRef.current = { vw, vh };

    setFlashOn(true);
    window.setTimeout(() => setFlashOn(false), 180);

    const logo = logoLoadedRef.current ? logoImgRef.current : null;
    let blob: Blob | null = null;

    // Trên Android Chrome: dùng ImageCapture.takePhoto() để chụp ảnh tĩnh siêu nét dù khung ngắm chạy 720p mượt
    const track = streamRef.current?.getVideoTracks()[0];
    const ImageCaptureCtor = (window as WindowWithImageCapture).ImageCapture;
    if (isAndroidDevice && track && ImageCaptureCtor && typeof createImageBitmap === 'function') {
      try {
        const ic = new ImageCaptureCtor(track);
        const rawPhoto = await ic.takePhoto();
        const bmp = await createImageBitmap(rawPhoto);
        try {
          const rot = isForcedLandscape() && bmp.height > bmp.width;
          const srcW = rot ? bmp.height : bmp.width;
          const srcH = rot ? bmp.width : bmp.height;
          const crop = computeCoverCrop(srcW, srcH, stage.width, stage.height);
          const MAX_SIDE = 2200;
          const scale = Math.min(1, MAX_SIDE / Math.max(crop.sw, crop.sh));

          const out = document.createElement('canvas');
          out.width = Math.max(1, Math.round(crop.sw * scale));
          out.height = Math.max(1, Math.round(crop.sh * scale));
          const octx = out.getContext('2d', { alpha: false });
          if (octx) {
            if (!rot) {
              octx.drawImage(bmp, crop.sx, crop.sy, crop.sw, crop.sh, 0, 0, out.width, out.height);
            } else {
              octx.save();
              octx.scale(out.width / crop.sw, out.height / crop.sh);
              octx.translate(-crop.sx, -crop.sy);
              octx.transform(0, -1, 1, 0, 0, bmp.width);
              octx.drawImage(bmp, 0, 0, bmp.width, bmp.height);
              octx.restore();
            }
            drawOverlayText(octx, out.width, out.height, fieldsRef.current);
            drawLogo(octx, out.width, out.height, logo);
            blob = await canvasToJpegBlob(out, 0.95);
          }
        } finally {
          bmp.close();
        }
      } catch {
        // Fallback ngay sang chụp từ khung hình video bên dưới nếu máy không hỗ trợ takePhoto
        blob = null;
      }
    }

    if (!blob) {
      const rot = isForcedLandscape() && vh > vw;
      const crop = rot
        ? computeCoverCrop(vh, vw, stage.width, stage.height)
        : computeCoverCrop(vw, vh, stage.width, stage.height);

      const out = document.createElement('canvas');
      out.width = Math.max(1, Math.round(crop.sw));
      out.height = Math.max(1, Math.round(crop.sh));
      const octx = out.getContext('2d', { alpha: false });
      if (!octx) return;

      drawVideoCrop(octx, video, vw, vh, out.width, out.height, crop, rot);
      drawOverlayText(octx, out.width, out.height, fieldsRef.current);
      drawLogo(octx, out.width, out.height, logo);

      blob = await canvasToJpegBlob(out, 0.95);
    }

    if (!blob) return;

    const savedItem = addBlobToGallery(blob);
    setPendingPreview({
      blob,
      objectUrl: savedItem.objectUrl,
      deferred: false,
      item: savedItem,
      fileName: galleryFileName(savedItem),
    });
  };

  // ---------- Xem trước ảnh: Lưu / Chia sẻ / Chụp tiếp ----------
  const commitDeferredPreview = (preview: PendingPreview): { item: GalleryItem; fileName: string } => {
    if (preview.item && preview.fileName) {
      return { item: preview.item, fileName: preview.fileName };
    }
    const added = addBlobToGallery(preview.blob);
    const fn = galleryFileName(added);
    setPendingPreview((cur) => (cur ? { ...cur, item: added, fileName: fn } : cur));
    return { item: added, fileName: fn };
  };

  const closePreview = () => {
    if (pendingPreview && pendingPreview.deferred && !pendingPreview.item) {
      URL.revokeObjectURL(pendingPreview.objectUrl);
    }
    setPendingPreview(null);
    uploadBusyRef.current = false;
  };

  const handlePreviewSave = () => {
    if (!pendingPreview) return;
    const { item, fileName } = commitDeferredPreview(pendingPreview);
    triggerDownload(item.objectUrl, fileName);
    showToast(translate(lang, 'toastSaved'));
    setPendingPreview(null);
    uploadBusyRef.current = false;
  };

  const handlePreviewShare = async () => {
    if (!pendingPreview) return;
    const { item, fileName } = commitDeferredPreview(pendingPreview);
    await sharePhotoItems([{ blob: item.blob, fileName, objectUrl: item.objectUrl }], {
      fallbackDownload: false,
      onUnsupported: () => showToast(translate(lang, 'toastShareUnsupported')),
    });
  };

  // ---------- Tải ảnh từ album (1 ảnh hoặc nhiều ảnh) ----------
  const handleFilesSelected = async (fileList: FileList | null) => {
    if (!fileList || !fileList.length || uploadBusyRef.current) return;
    let files = Array.from(fileList);
    if (uploadInputRef.current) uploadInputRef.current.value = '';

    if (files.length > MAX_GALLERY_ITEMS) {
      showToast(translate(lang, 'toastTooMany').replace('{max}', String(MAX_GALLERY_ITEMS)));
      files = files.slice(0, MAX_GALLERY_ITEMS);
    }
    uploadBusyRef.current = true;
    const logo = logoLoadedRef.current ? logoImgRef.current : null;

    if (files.length === 1) {
      const blob = await stampUploadedFile(files[0], fieldsRef.current, logo);
      if (!blob) {
        uploadBusyRef.current = false;
        showToast(translate(lang, 'toastImgError'));
        return;
      }
      setPendingPreview({
        blob,
        objectUrl: URL.createObjectURL(blob),
        deferred: true,
        item: null,
        fileName: null,
        index: 1,
        total: 1,
      });
      return;
    }

    const stamped: UploadBatchItem[] = [];
    for (let i = 0; i < files.length; i++) {
      showToast(
        translate(lang, 'toastProcessing')
          .replace('{cur}', String(i + 1))
          .replace('{total}', String(files.length)),
        60000
      );
      await new Promise((r) => window.setTimeout(r, 24));
      const blob = await stampUploadedFile(files[i], fieldsRef.current, logo);
      if (blob) {
        stamped.push({
          id: `u${Date.now()}_${i}`,
          blob,
          objectUrl: URL.createObjectURL(blob),
        });
      }
    }
    hideToast();

    if (!stamped.length) {
      uploadBusyRef.current = false;
      showToast(translate(lang, 'toastImgError'));
      return;
    }
    if (stamped.length < files.length) {
      showToast(translate(lang, 'toastImgError'));
    }
    setUploadBatch(stamped);
  };

  const handleCloseUploadReview = () => {
    uploadBatch.forEach((b) => URL.revokeObjectURL(b.objectUrl));
    setUploadBatch([]);
    setUploadViewerIdx(null);
    uploadBusyRef.current = false;
  };

  const handleRemoveUploadBatchItem = (idx: number) => {
    const target = uploadBatch[idx];
    if (!target) return;
    URL.revokeObjectURL(target.objectUrl);
    const remaining = uploadBatch.filter((_, i) => i !== idx);
    if (!remaining.length) {
      setUploadBatch([]);
      setUploadViewerIdx(null);
      uploadBusyRef.current = false;
      return;
    }
    setUploadBatch(remaining);
    if (uploadViewerIdx !== null) {
      setUploadViewerIdx(Math.min(idx, remaining.length - 1));
    }
  };

  const commitUploadBatch = (): GalleryItem[] => {
    return uploadBatch.map((b) => addBlobToGallery(b.blob));
  };

  const handleConfirmUploadBatch = () => {
    if (!uploadBatch.length) return;
    const saved = commitUploadBatch();
    if (!isIosSafari) {
      saved.forEach((item, i) => {
        window.setTimeout(() => triggerDownload(item.objectUrl, galleryFileName(item)), i * 250);
      });
    }
    handleCloseUploadReview();
    showToast(translate(lang, 'toastBatchDone').replace('{n}', String(saved.length)));
  };

  const handleShareUploadBatch = async () => {
    if (!uploadBatch.length) return;
    const saved = commitUploadBatch();
    handleCloseUploadReview();
    await sharePhotoItems(
      saved.map((item) => ({
        blob: item.blob,
        fileName: galleryFileName(item),
        objectUrl: item.objectUrl,
      })),
      {
        fallbackDownload: false,
        onUnsupported: () => showToast(translate(lang, 'toastShareUnsupported')),
      }
    );
  };

  // ---------- Thao tác trong Thư viện & Lightbox ----------
  const handleOpenGallery = () => {
    purgeOldPhotos();
    setSelectedIds(new Set());
    setGalleryOpen(true);
  };

  const handleToggleSelect = (id: string) => {
    setSelectedIds((prev) => {
      const next = new Set(prev);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const handleToggleSelectAll = () => {
    if (gallery.length > 0 && selectedIds.size === gallery.length) {
      setSelectedIds(new Set());
    } else {
      setSelectedIds(new Set(gallery.map((g) => g.id)));
    }
  };

  const handleDeleteGalleryIds = (ids: string[]) => {
    if (!ids.length) return;
    const idSet = new Set(ids);
    const toRemove = gallery.filter((g) => idSet.has(g.id));
    toRemove.forEach((g) => URL.revokeObjectURL(g.objectUrl));
    deletePhotoRecords(ids);
    setGallery((prev) => prev.filter((g) => !idSet.has(g.id)));
    setSelectedIds((prev) => {
      const next = new Set(prev);
      ids.forEach((id) => next.delete(id));
      return next;
    });
    if (lightboxId && idSet.has(lightboxId)) {
      setLightboxId(null);
    }
  };

  const handleDownloadSelected = () => {
    const items = gallery.filter((g) => selectedIds.has(g.id));
    if (!items.length) return;
    items.forEach((item, i) => {
      window.setTimeout(() => triggerDownload(item.objectUrl, galleryFileName(item)), i * 250);
    });
    showToast(translate(lang, 'toastSaved'));
  };

  const handleShareSelected = async () => {
    const items = gallery.filter((g) => selectedIds.has(g.id));
    if (!items.length) return;
    await sharePhotoItems(
      items.map((item) => ({
        blob: item.blob,
        fileName: galleryFileName(item),
        objectUrl: item.objectUrl,
      })),
      {
        fallbackDownload: true,
        onUnsupported: () => showToast(translate(lang, 'toastShareUnsupported')),
      }
    );
  };

  const lightboxItem = useMemo(
    () => (lightboxId ? gallery.find((g) => g.id === lightboxId) ?? null : null),
    [gallery, lightboxId]
  );

  return (
    <>
      <div id="app">
        <div id="camArea" ref={camAreaRef}>
          <div id="camWrap" ref={camWrapRef}>
            <video
              id="video"
              ref={videoRef}
              playsInline
              autoPlay
              muted
              disablePictureInPicture
              onLoadedMetadata={() => {
                const v = videoRef.current;
                if (v && v.videoWidth && v.videoHeight) {
                  videoDimsRef.current = { vw: v.videoWidth, vh: v.videoHeight };
                  resizeCanvas();
                }
              }}
              onResize={() => {
                const v = videoRef.current;
                if (v && v.videoWidth && v.videoHeight) {
                  videoDimsRef.current = { vw: v.videoWidth, vh: v.videoHeight };
                  resizeCanvas();
                }
              }}
            />
            <canvas id="stage" ref={stageRef} />

            {camStatusKey && <div id="camStatus">{translate(lang, camStatusKey)}</div>}

            {!isOnline && (
              <div id="offlineBanner" role="status">
                <span>{translate(lang, 'offlineMode')}</span>
              </div>
            )}

            <div id="topCenterControls" ref={topCenterRef}>
              <button
                id="orientBtn"
                className="pillBtn"
                type="button"
                title={translate(lang, isLandscapeUI ? 'orientLandscape' : 'orientPortrait')}
                onClick={handleToggleOrientation}
              >
                <span id="orientLabel">
                  {translate(lang, isLandscapeUI ? 'orientLandscape' : 'orientPortrait')}
                </span>
              </button>

              <button
                id="switchBtn"
                className="pillBtn"
                type="button"
                title={translate(lang, 'reloadCamera')}
                onClick={handleSwitchCamera}
              >
                <ReloadCameraIcon />
                <span id="switchLabel">{translate(lang, 'reloadCamera')}</span>
              </button>

              <PWAInstallButton
                lang={lang}
                isInstallable={pwaInstall.isInstallable}
                isInstalled={pwaInstall.isInstalled}
                isIOS={pwaInstall.isIOS}
                onInstall={pwaInstall.install}
                onShowIOSGuide={() => setIosGuideOpen(true)}
              />
            </div>

            <div id="topLeftControls" ref={topLeftRef}>
              <button
                id="themeBtn"
                type="button"
                className="glassBtn"
                title={translate(lang, 'themeTooltip')}
                onPointerDown={(e) => e.preventDefault()}
                onMouseDown={(e) => e.preventDefault()}
                onClick={handleToggleTheme}
              >
                {theme === 'dark' ? '🌙' : '☀️'}
              </button>

              <button
                id="langBtn"
                type="button"
                className="pillBtn"
                title={translate(lang, 'langTooltip')}
                onPointerDown={(e) => e.preventDefault()}
                onMouseDown={(e) => e.preventDefault()}
                onClick={handleToggleLang}
              >
                {lang === 'vi' ? <FlagVNIcon /> : <FlagUSIcon />}
              </button>
            </div>

            <BigEditOverlay
              activeField={activeField}
              value={activeField ? fields[activeField] : ''}
              lang={lang}
              onChange={handleBigEditChange}
              onCancel={handleBigEditCancel}
              onConfirm={handleBigEditConfirm}
              onCloseKeep={handleBigEditConfirm}
            />

            <BigProgressOverlay
              open={progressOverlayOpen}
              value={fields.progress}
              lang={lang}
              onChange={(pct) => setFields((prev) => ({ ...prev, progress: pct }))}
              onCancel={handleCancelProgress}
              onConfirm={() => setProgressOverlayOpen(false)}
            />
          </div>
        </div>

        <div id="panel">
          <div className="row">
            <input
              id="fieldItem"
              className="field field-item"
              type="text"
              readOnly
              value={fields.item}
              placeholder={translate(lang, 'phItem')}
              maxLength={40}
              autoComplete="off"
              onClick={() => handleOpenBigEdit('item')}
            />
            <input
              id="fieldProject"
              className="field field-project"
              type="text"
              readOnly
              value={fields.project}
              placeholder={translate(lang, 'phProject')}
              maxLength={40}
              autoComplete="off"
              onClick={() => handleOpenBigEdit('project')}
            />
          </div>

          <div className="row">
            <input
              id="fieldTeam"
              className="field field-team"
              type="text"
              readOnly
              value={fields.team}
              placeholder={translate(lang, 'phTeam')}
              maxLength={40}
              autoComplete="off"
              onClick={() => handleOpenBigEdit('team')}
            />
            <input
              id="fieldStage"
              className="field field-stage"
              type="text"
              readOnly
              value={fields.stage}
              placeholder={translate(lang, 'phStage')}
              maxLength={40}
              autoComplete="off"
              onClick={() => handleOpenBigEdit('stage')}
            />
          </div>

          <div id="captureRow">
            <div className="ctrlWrap left">
              <div id="uploadItem" className="ctrlItem">
                <button
                  id="uploadBtn"
                  type="button"
                  className="glassBtn"
                  title={translate(lang, 'uploadTooltip')}
                  aria-label={translate(lang, 'uploadTooltip')}
                  onClick={() => uploadInputRef.current?.click()}
                >
                  <UploadAlbumIcon />
                </button>
                <span
                  id="uploadLabel"
                  className="ctrlLabel"
                  onClick={() => uploadInputRef.current?.click()}
                >
                  {translate(lang, 'uploadLabel')}
                </span>
              </div>

              <input
                id="uploadInput"
                ref={uploadInputRef}
                type="file"
                accept="image/*"
                multiple
                hidden
                onChange={(e) => handleFilesSelected(e.target.files)}
              />

              <div id="galleryItem" className="ctrlItem">
                <button
                  id="galleryBtn"
                  type="button"
                  className="glassBtn"
                  title={translate(lang, 'galleryTooltip')}
                  aria-label={translate(lang, 'galleryTooltip')}
                  onClick={handleOpenGallery}
                >
                  <GalleryStackIcon />
                  {gallery.length > 0 && (
                    <span id="galleryBadge">
                      {gallery.length > 99 ? '99+' : String(gallery.length)}
                    </span>
                  )}
                </button>
                <span id="galleryLabel" className="ctrlLabel" onClick={handleOpenGallery}>
                  {translate(lang, 'galleryLabel')}
                </span>
              </div>
            </div>

            <div className="captureWrap">
              <button
                id="captureBtn"
                type="button"
                title={translate(lang, 'captureLabel')}
                aria-label={translate(lang, 'captureLabel')}
                onClick={handleCapture}
              />
            </div>

            <div className="ctrlWrap right">
              <div
                id="progressBox"
                className={fields.progress === 0 ? 'needs' : ''}
                onClick={handleOpenProgress}
              >
                <div id="progressSummary">
                  <span className="progressLabel">{translate(lang, 'phProgress')}</span>
                  <span id="progressValueDisplay">{fields.progress}%</span>
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div id="toast" className={toastVisible ? 'show' : ''}>
        {toastMsg}
      </div>
      <div id="flash" className={flashOn ? 'on' : ''} />

      <PreviewModal
        pending={pendingPreview}
        lang={lang}
        isIosSafari={isIosSafari}
        onShootAgain={closePreview}
        onSave={handlePreviewSave}
        onShare={handlePreviewShare}
      />

      <GalleryModal
        open={galleryOpen}
        items={gallery}
        selectedIds={selectedIds}
        lightboxItem={lightboxItem}
        lang={lang}
        isIosSafari={isIosSafari}
        onClose={() => setGalleryOpen(false)}
        onToggleSelect={handleToggleSelect}
        onToggleSelectAll={handleToggleSelectAll}
        onDeleteOne={(id) => handleDeleteGalleryIds([id])}
        onDeleteSelected={() => handleDeleteGalleryIds(Array.from(selectedIds))}
        onDownloadSelected={handleDownloadSelected}
        onShareSelected={handleShareSelected}
        onOpenLightbox={(id) => setLightboxId(id)}
        onCloseLightbox={() => setLightboxId(null)}
        onLightboxDelete={(id) => handleDeleteGalleryIds([id])}
        onLightboxDownload={(item) => triggerDownload(item.objectUrl, galleryFileName(item))}
        onLightboxShare={(item) =>
          sharePhotoItems(
            [{ blob: item.blob, fileName: galleryFileName(item), objectUrl: item.objectUrl }],
            {
              fallbackDownload: true,
              onUnsupported: () => showToast(translate(lang, 'toastShareUnsupported')),
            }
          )
        }
      />

      <UploadReviewModal
        items={uploadBatch}
        viewerIndex={uploadViewerIdx}
        lang={lang}
        isIosSafari={isIosSafari}
        isForcedLandscape={isForcedLandscape}
        onOpenViewer={(idx) => setUploadViewerIdx(idx)}
        onCloseViewer={() => setUploadViewerIdx(null)}
        onChangeViewerIndex={(idx) => setUploadViewerIdx(idx)}
        onRemoveItem={handleRemoveUploadBatchItem}
        onDiscard={handleCloseUploadReview}
        onConfirm={handleConfirmUploadBatch}
        onShare={handleShareUploadBatch}
      />

      <IOSInstallGuideModal
        open={iosGuideOpen}
        lang={lang}
        onClose={() => setIosGuideOpen(false)}
      />
    </>
  );
}
