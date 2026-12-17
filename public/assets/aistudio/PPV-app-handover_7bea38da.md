# PPV – Progress Photo: TÀI LIỆU BÀN GIAO (handover)

> Dán toàn bộ file này cho AI mới, kèm file `index.html` mới nhất của chủ dự án.
> Tài liệu mô tả app tại thời điểm bàn giao (file `index_1.html` → đã đổi tên `index.html`, ~3.392 dòng).
> Số dòng trong tài liệu chỉ là gần đúng, hãy `grep` theo tên hàm / id khi cần.

**English summary (for the next AI):** PPV is a single-file, zero-dependency mobile web app (vanilla HTML/CSS/JS, Vietnamese UI + English toggle) used on construction/fabrication sites. It opens the device camera on a `<canvas>`, overlays up to 6 colour-coded text lines (Item, Team, Stage, Project, Progress, Time) plus a company logo, lets the user capture or upload photos (single or batch), keeps them in a per-day in-browser gallery (localStorage), and supports download / native share. It also has dark/light themes, VI/EN, and a "fake landscape" mode (CSS rotate 90°) for iPhones that cannot lock orientation. Always edit the latest `index.html` the owner uploads (the owner edits the code by hand between rounds).

---

## 1. Mục đích & người dùng

- App web chạy trên **điện thoại** (ưu tiên iPhone Safari + Android Chrome), dùng để **chụp ảnh tiến độ công việc** tại xưởng/công trình, **tự đóng dấu thông tin lên ảnh** rồi lưu / chia sẻ cho cả nhóm (Zalo, Messenger, AirDrop…).
- Ngôn ngữ giao diện chính: **tiếng Việt** (có nút chuyển sang tiếng Anh). **Chữ in lên ảnh luôn là tiếng Anh** (Item / Team / Stage / Progress / Project / Time).
- Chủ dự án nói tiếng Việt; **chú thích code và thông báo cho người dùng đều bằng tiếng Việt** – hãy giữ nguyên quy ước này.

## 2. Triển khai & môi trường

| Mục | Thông tin |
|---|---|
| Hình thức | 1 file `index.html` duy nhất (CSS + HTML + JS inline), **không thư viện ngoài**, không build |
| Chạy thật | Vercel: `cydiaphoto.vercel.app` (chủ dự án tự đẩy file lên) |
| Bản xem thử trên claude.ai | https://claude.ai/artifact/Naypm5S4PTFTERWY5EENvN – **có thể đang cũ hơn** file bàn giao |
| API trình duyệt dùng | `getUserMedia`, `enumerateDevices`, Canvas 2D, `requestVideoFrameCallback`, `ResizeObserver`, `Web Share API (files)`, `Screen Orientation API`, `localStorage`, `matchMedia` |
| Ràng buộc khi chạy trong khung xem thử claude.ai | CSP chặn ảnh/script ngoài → **logo tải từ ibb.co có thể không hiện** trong bản xem thử (trên Vercel thì bình thường) |
| Kiểm tra cú pháp nhanh | Tách thẻ `<script>` cuối cùng ra file rồi chạy `node --check file.js` |

Bố cục file: `<style>` dòng ~7–1395 · `<body>` ~1397–1571 · `<script>` (1 IIFE duy nhất) ~1572–3390.

## 3. Cấu trúc giao diện (DOM)

```
#app (flex; dọc = column, ngang = row)
├─ #camArea
│   └─ #camWrap (position:relative, nền đen, KHÔNG bo góc)
│       ├─ <video id="video"> (ẩn)  +  <canvas id="stage"> (hiển thị)
│       ├─ #camStatus                      (chữ "Đang bật camera…" / lỗi quyền camera)
│       ├─ #topCenterControls              [#orientBtn "Dọc/Ngang"] [#switchBtn "Tải lại camera"]
│       ├─ #topLeftControls                [#themeBtn 🌙/☀️] [#langBtn = cờ VN/US (SVG)]
│       ├─ #bigEditWrap                    ô nhập PHÓNG TO đè lên camera (+ chip gợi ý + hint + Huỷ/Đồng ý)
│       └─ #bigProgressWrap                khối PHÓNG TO cho Progress (số % + thanh trượt + Huỷ/Đồng ý)
└─ #panel (kính mờ, bo góc 26px)
    ├─ .row: #fieldItem  | #fieldProject
    ├─ .row: #fieldTeam  | #fieldStage
    └─ #captureRow (CSS grid 3 cột: 1fr auto 1fr)
        ├─ .ctrlWrap.left : [#uploadItem: #uploadBtn + nhãn] [#galleryItem: #galleryBtn(+#galleryBadge) + nhãn]
        ├─ .captureWrap   : #captureBtn (nút tròn kiểu iOS)
        └─ .ctrlWrap.right: #progressBox (viên thuốc "Progress  27%", input ẩn #fieldProgress)
Ngoài #app (modal toàn màn hình): #toast, #flash, #previewModal, #galleryModal, #lightboxModal,
                                   #uploadReviewModal, #uploadViewer
```

- 4 ô nhỏ trong panel (`#fieldItem/Project/Team/Stage`) là **`readonly`**: chỉ để hiển thị + bấm mở ô to; **gõ chữ thật diễn ra ở `#bigEdit`** (tránh bàn phím che panel).
- Màu 4 ô (nền **đặc, không trong suốt**): Item đỏ (`--c-item-*`), Project cam, Team xanh dương `#277be8` (`--c-team-a`), Stage xanh ngọc, Progress xanh lơ. Biến màu ở `:root` và `:root[data-theme="light"]`.
- Ô trống: viền **nhấp nháy** + dấu **\*** đỏ (CSS `:placeholder-shown`, `#progressBox.needs`). **Chỉ là gợi ý thị giác – app KHÔNG chặn chụp khi ô trống.**

## 4. Chức năng chi tiết

### 4.1 Camera
- Mở bằng `getUserMedia({video:{facingMode:{ideal:'environment'}, 1920×1080 ideal}})`, sau đó `enumerateDevices()` và **tự chọn camera sau "chính"** (nhãn khớp `/back|rear|environment|sau/i`, loại `/ultra|wide|tele|depth|macro/i`), mở lại bằng `deviceId exact`. Lỗi → thử `video:true`; vẫn lỗi → hiện `camError`.
- **Nút "Tải lại camera"** (`#switchBtn`): xoay vòng qua các camera có trong `videoDevices` (1 camera → toast "thiết bị chỉ có 1 camera"). Biểu tượng ↺ + chữ; khi khung hẹp chỉ còn biểu tượng (`tinyTop`).
- **Không dùng CSS `object-fit` cho canvas** (Safari không hỗ trợ) → tự tính `computeCoverCrop()` để lấp đầy khung mà **không méo hình**.
- Khung camera: dọc máy = lấp ngang và kéo xuống sát panel (cao tối đa 1.5× rộng); ngang máy = **4:3**; chế độ xoay giả = lấp đầy vùng.
- Canvas có độ phân giải `kích thước hiển thị × dpr` (dpr tối đa 3), `getContext('2d',{alpha:false})`.
- `resizeCanvas()` luôn đồng bộ `stage.style.width/height` TRƯỚC khi return sớm (đã từng gây viền đen khi xoay máy) và được gọi bởi `resize`, `orientationchange` (nhiều lần trễ), `ResizeObserver` (camArea + camWrap), `visibilitychange`, `pageshow`.
- Vòng lặp vẽ: ưu tiên `video.requestVideoFrameCallback`, fallback `requestAnimationFrame`.

### 4.2 Chữ in lên ảnh (overlay) – QUAN TRỌNG
Hàm `drawOverlayText(ctx,w,h)` dùng chung cho **preview, ảnh chụp và ảnh tải lên** (WYSIWYG).
- Cỡ chữ `max(9, round(w*0.026))`, font `800 Arial`, giãn dòng ×1.3, đáy cách `0.9×cỡ chữ`.
- Mỗi dòng dạng `Nhãn : giá trị` — **chỉ phần nhãn có màu, phần sau dấu ":" luôn trắng**; **không viền đen**, chỉ đổ bóng (`rgba(0,0,0,.8)`, blur 0.26×cỡ chữ).
- Dòng rỗng bị bỏ qua. Giá trị dài tự **xuống dòng** (`wrapVarying`, từ quá dài bẻ theo ký tự).
- **Cột trái** (x = 3.5% rộng): `Item` `#ff2d2d` · `Stage` `#ff8000` · `Progress` `#3aaaff`.
  **Cột phải** (sát lề phải 96.5%, các dòng căn TRÁI theo dòng dài nhất): `Team` `#ffc800` · `Project` `#ff8000` · `Time` `#3aaaff`. Cả hai cột dồn sát đáy.
- **Time** luôn tự lấy theo đồng hồ máy, định dạng `HH:mm-dd/MM` (không năm), không cho nhập tay.
- **Stage** in ra luôn bằng tiếng Anh nhờ `stageForPhoto()` (phần khớp gợi ý đổi về tiếng Anh, chữ tự gõ giữ nguyên) vd. `Forklift - Transportation`.
- **Progress** in dạng `NN%`; chỉ in khi ô có giá trị (0 vẫn là giá trị → in `0%`? hiện `fieldProgress.value` = "0" → in `0%`).
- **Logo** (`drawLogo`): ảnh PNG `https://i.ibb.co/SwW8gKJK/Pico-Play-We-Create-Fun-Colour-White.png`, `crossOrigin='anonymous'`, rộng **22%**, góc **trên-phải** (lề 3% ngang / 2.5% dọc). Tải lỗi → không vẽ logo (chỉ `console.warn`).
- **Cache overlay**: chữ + logo vẽ 1 lần ra `overlayCanvas` rồi chỉ `drawImage` mỗi khung; vẽ lại khi `overlayDirty` hoặc key đổi (kích thước, nội dung 5 ô, giờ, logo đã tải), có `setInterval(invalidateOverlayCache,1000)` cho đồng hồ. **Mọi chỗ đổi dữ liệu ảnh hưởng overlay phải gọi `invalidateOverlayCache()`.**

### 4.3 Nhập liệu (ô to `bigEdit`)
- Bấm ô nhỏ → `bindBigEdit()` mở `#bigEditWrap` (đè lên camera). Có nút ✕ xoá nhanh, Huỷ (khôi phục giá trị cũ), Đồng ý. Enter = đóng. Chạm ra ngoài = đóng và **giữ** nội dung đã gõ.
- **Bàn phím KHÔNG tự bật** với ô có gợi ý (Stage, Project) để không che chip; chỉ bật khi chạm vào ô nhập lớn. Ô Item/Team không gợi ý → vẫn `focus()` ngay.
- Các nút 🌙/ngôn ngữ/Huỷ/Đồng ý/chip dùng `pointerdown → preventDefault()` để không làm mất focus/nhấp nháy bàn phím.
- **Lưu & tự điền lại**: `ppv_fields_v1` lưu Item/Project/Team/Stage (**không lưu Progress** – mỗi lần mở app bắt đầu 0%).
- **Quy tắc tự điền**: nhập Team = "Nhuần" (không phân biệt hoa/thường/dấu, `teamAutoStage={'nhuan':'Forklift'}`) → Stage tự đặt thành Xe nâng/Forklift (nếu Stage đã thuộc Xe nâng thì giữ nguyên mục con).

### 4.4 Gợi ý (chip lớn, cao tối thiểu 44px)
**Project** (điền vào ô, không đóng): `SEV656, SEV657, SEV656,657, VRL562, SEV655, SEV658, SEV659, SEV660`.

**Stage** – cây 2 cấp `stageTree` (chip cha → điền `Cha - ` rồi hiện chip con, có chip `‹ Cha` để quay lại). Cặp `[English, Tiếng Việt]`:
| Cha | Con |
|---|---|
| GRC / Xi măng | Carving Coat/Đắp lớp phủ · Mesh Assembly/Bắn Lưới · Scratch Coat/Đắp vữa · Touch up/Dặm lại · Sanding/Mài |
| FRP / Nhựa | Master/Mẫu · Silicone Moulding/Khuôn silicon · Moulding/Khuôn nhựa · Casting/Đổ nhựa · Assembly/Lắp ráp · Grinding/Mài · Touch up/Dặm |
| Steel / Thép | Cutting/Cắt · Tack Welding/Hàn Đính · Welding/Hàn chết · Cleaning/Vệ sinh · Install/Lắp đặt · Assembly/Lắp ráp |
| Joinery / Mộc | Cutting/Xẻ gỗ · Assembly/Lắp ráp · Grinding/Mài · Apply Laminate/Dán Laminate |
| CNC / CNC | Cutting/Phay · Programming/Làm trình |
| Painting / Sơn | Primer/Sơn lót · Top coat/Sơn hoàn thiện |
| Primer / Sơn lót | Package/Khung hàng · Item/Sản Phẩm |
| Forklift / Xe nâng | Install/Lắp đặt · Wrapping/Bọc hàng · Load into the frame/Đóng hàng vào khung · Loading container/Đóng khung vào container · Transportation/Vận chuyển hàng · Attach wood to the frame/Bắn gỗ vào khung |

Chip hiển thị theo ngôn ngữ giao diện; đổi ngôn ngữ khi đang mở ô Stage → `translateStage()` đổi luôn chữ trong ô. Muốn thêm gợi ý: sửa `stageTree` / `projectSuggestions`.

### 4.5 Progress (phần trăm)
- Pill `#progressBox` (cao bằng `--field-h`) hiện `Progress  NN%`. Bấm → mở `#bigProgressWrap`: **ô nhập số lớn + thanh trượt** đồng bộ 2 chiều, áp dụng ngay khi gõ/kéo; Huỷ = khôi phục giá trị cũ; Đồng ý/Enter = đóng. Không tự đóng khi mất focus (để kéo thanh trượt không bị tắt giữa chừng).
- `setProgressPct(n)` (0–100, làm tròn) cập nhật input ẩn `#fieldProgress`, nhãn, class `needs` (0% → nhấp nháy + \*), overlay cache.

### 4.6 Chụp ảnh
1. Bấm `#captureBtn` → hiệu ứng flash trắng, crop đúng khung đang xem ở **độ phân giải gốc camera** (không phải độ phân giải canvas hiển thị), vẽ video + overlay + logo, `toDataURL('image/jpeg',0.95)`.
2. Mở `#previewModal` (tiêu đề "Xem trước ảnh"). **Ảnh chụp từ camera được TỰ ĐỘNG lưu vào thư viện ngay lúc mở xem trước** (không cần bấm xác nhận).
3. Nút trong preview: **Chụp tiếp** (đóng, quay lại camera) · **Lưu ảnh** (tải file về máy) · **Chia sẻ** (Web Share với file).
- **iPhone Safari** (`IS_IPHONE_SAFARI`, class `html.ios-safari`): không tải file kiểu máy tính → ẩn nút "Lưu ảnh", nút tải trong thư viện/lightbox và hiện dòng hướng dẫn "nhấn Chia sẻ → Lưu hình ảnh".
- Tên file: `img_<số thứ tự>_<mm>_<dd>_<yy>.jpg` (vd `img_1_10_07_26.jpg`). Số thứ tự **tăng dần trong ngày, sang ngày mới đếm lại từ 1** (`ppv_img_counter_v1`).
- Nút "Xoay giả ngang" khi chụp: nếu camera trả khung DỌC mà giao diện đang xoay giả thì tự xoay khung 90° (`frameNeedsRotation`, `drawVideoCrop`).

### 4.7 Thư viện "Ảnh đã chụp"
- Icon thư viện cạnh nút tải ảnh lên, **badge đỏ** = số ảnh; nhãn nhỏ "Ảnh đã chụp" dưới icon (tự ẩn khi màn hình quá nhỏ).
- Lưu trong `localStorage` (`ppv_gallery_v1`) dạng `{id, dataUrl, ts, no}`; **tối đa 24 ảnh** (mới nhất trước).
- **Tự xoá ảnh của ngày hôm trước**: `purgeOldGallery()` khi mở app / quay lại tab / thêm ảnh / mở thư viện, và hẹn giờ `scheduleMidnightPurge()` lúc 0:00:01.
- Lưới 3 cột: **bấm ảnh = xem to (lightbox)**; dấu ✓ = chọn; ✕ = xoá riêng. Nút **Chọn tất cả / Bỏ chọn**, **Xoá**, **Tải về** (nhiều file, cách nhau 250ms), **Chia sẻ** (nhiều file qua Web Share; không hỗ trợ → tải về + toast).
- Lightbox: Xoá / Tải về / Chia sẻ cho 1 ảnh.
- Quota localStorage: `saveGallery()` thử lưu cả danh sách, nếu đầy thì **chỉ bớt ảnh cũ trong bộ nhớ trình duyệt** (danh sách trong phiên hiện tại giữ nguyên). ⇒ Sau khi tắt/mở lại app có thể thấy ít ảnh hơn.

### 4.8 Tải ảnh từ album (upload)
- `#uploadBtn` mở `<input type=file accept=image/* multiple>`; mỗi ảnh được đóng dấu **overlay + logo** (cạnh dài tối đa 2400px, JPEG 0.95) với **dữ liệu 5 ô hiện tại + giờ hiện tại**.
- Tối đa **24 ảnh/lần** (vượt → toast `toastTooMany`).
- **1 ảnh**: mở preview (Chụp tiếp/Lưu ảnh/Chia sẻ) nhưng **chỉ vào thư viện khi người dùng xác nhận** (`deferred`, `commitPending`).
- **≥2 ảnh**: `runBatchUpload()` đóng dấu lần lượt (toast "Đang xử lý ảnh i/N…") rồi mở `#uploadReviewModal`: hiện **số lượng ảnh**, lưới có số thứ tự, ✕ để bỏ từng ảnh, **bấm ảnh = xem to** trong `#uploadViewer` với **nút ‹ ›**, bộ đếm `2 / 5`, vuốt trái/phải (đã xử lý trục khi xoay giả) và phím ←/→/Esc, nút "Bỏ ảnh này"/"Xong".
  - **Xác nhận (N)**: lưu cả loạt vào thư viện đúng thứ tự chọn **và tải từng ảnh về máy** (trừ iPhone Safari), rồi **quay lại camera chính** (không mở thư viện). **Chia sẻ** = cũng là xác nhận rồi mở menu chia sẻ. **Huỷ** = bỏ cả loạt. Màn hình duyệt **không đóng khi chạm ra ngoài**.
- Cờ `uploadBusy` chặn chọn tiếp khi đang xử lý/duyệt.

### 4.9 Dọc / Ngang (kể cả "xoay giả")
- Nút `#orientBtn` hiện **chế độ hiện tại** ("Dọc"/"Ngang", chỉ chữ, không icon); bấm để sang chế độ còn lại.
- Máy khoá được hướng (Android Chrome): vào toàn màn hình + `screen.orientation.lock('landscape')`.
- Không khoá được (iPhone / khoá xoay đang bật): **xoay giả** – thêm class `html.force-land` → `body` xoay 90° bằng CSS transform, đổi hệ đơn vị `--u-h:1vw; --u-w:1dvh`; lưu `ppv_force_landscape`. Người dùng cầm máy ngang (đầu máy về bên trái). Nếu máy tự xoay ngang thật thì dùng bố cục ngang thật, không xoay thêm.
- Bố cục ngang: panel sang **cột phải** (bo góc trái), camera bên trái; hàng nút dưới: `[tải ảnh lên] [CHỤP] [thư viện]`, Progress nằm hàng trên của nhóm nút. **Khối CSS landscape được nhân đôi** (`@media (orientation:landscape)` và `html.force-land …`) → mọi chỉnh sửa bố cục ngang phải sửa **cả hai nơi**.
- Mọi modal dùng đơn vị `calc(N * var(--u-h))` thay vì `dvh` để tương thích xoay giả.

### 4.10 Nút trên khung camera
- Trái: 🌙/☀️ (theme) + **cờ ngôn ngữ**. Giữa: Dọc/Ngang + Tải lại camera.
- `layoutTopControls()` (gọi trong `resizeCanvas`): khung < 440px → class `compactTop` (nút nhỏ, xếp 1 hàng, nối ngay sau 2 nút trái bằng `--topCenterLeft`); vẫn chật so với vùng logo (25% phải) → `tinyTop` (nút Tải lại chỉ còn icon).

### 4.11 Giao diện sáng/tối & ngôn ngữ
- Theme: `data-theme="dark|light"` trên `<html>`, lưu `cam_theme`, mặc định theo `prefers-color-scheme`. Toàn bộ màu qua CSS variables (`--glass-*`, `--text`, `--c-*`, `--field-text`…). Chữ ô nhập: trắng (tối) / đen (sáng).
- Ngôn ngữ: `translations = {vi:{…}, en:{…}}` (**52 key mỗi bên, phải luôn khớp nhau**), hàm `t(key)`, lưu `cam_lang`. Cờ **SVG** tự vẽ (`FLAG_VN`, `FLAG_US`, 28×19px) vì Windows không hiển thị emoji cờ. Văn bản tĩnh được gán trong `applyLanguage()` và `setUploadReviewTexts()`; chuỗi có tham số dùng `{n}`, `{cur}`, `{total}`, `{max}` + `.replace()`.
- Thêm chuỗi mới: (1) thêm key vào **cả vi và en**, (2) gán trong `applyLanguage()` nếu là chữ tĩnh, (3) nếu modal đang mở khi đổi ngôn ngữ thì render lại (xem handler của `langBtn`).

### 4.12 Thông báo & hiệu ứng
`showToast(msg, ms)` (kính mờ, 1.8s mặc định), `#flash` khi chụp, các modal nền mờ `backdrop-filter`.

## 5. Dữ liệu lưu trên máy (localStorage)

| Khoá | Nội dung |
|---|---|
| `cam_theme` | `dark` / `light` |
| `cam_lang` | `vi` / `en` |
| `ppv_fields_v1` | `{item, project, team, stage}` (không có progress) |
| `ppv_img_counter_v1` | `{date:'YYYY-MM-DD', n}` – số thứ tự ảnh trong ngày |
| `ppv_gallery_v1` | mảng ảnh `{id, dataUrl, ts, no}` (tối đa 24, chỉ ảnh hôm nay) |
| `ppv_force_landscape` | `'1'` nếu người dùng chọn ngang giả |

## 6. Phong cách thiết kế (đã chốt với chủ dự án)

- Phong cách **Apple / iOS "liquid glass"**: panel kính mờ bo góc 26px, nút bo tròn, nút chụp kiểu màn trập iOS, font hệ thống `-apple-system`.
- **Khung camera: góc vuông (không bo)**.
- **4 ô nhập: màu solid (đặc)**, mỗi ô một màu riêng khớp màu nhãn trên ảnh; chữ trong ô tương phản theo theme.
- Cờ ngôn ngữ nhỏ vừa kích thước chữ cũ; nút đổi giao diện tròn.
- Chip gợi ý **to, dễ bấm** (≥44px). Icon tải ảnh lên / thư viện **to 54px**, có nhãn nhỏ không xuống dòng, **ẩn nhãn khi màn hình quá nhỏ** (`@media` theo `max-width:359px`, chiều cao thấp, hoặc xoay giả trên máy nhỏ).
- Nút **Tải lại camera** nằm **trên mép camera cạnh nút Dọc/Ngang** (không còn ở hàng dưới).
- Hành vi đã chốt: chụp xong **tự lưu vào thư viện**; ảnh tải lên **chỉ lưu khi xác nhận**; sau xác nhận loạt ảnh **quay về camera**; bàn phím **không tự bật** ở ô có gợi ý; nút trong preview "Huỷ" đã **đổi thành "Chụp tiếp"**.

## 7. Kỹ thuật cần giữ (đừng phá)

1. **Cache overlay + `requestVideoFrameCallback`** – giữ app mượt; đừng vẽ chữ có `shadowBlur` mỗi khung.
2. **`computeCoverCrop` thay `object-fit`** (Safari/canvas).
3. **Đồng bộ `stage.style.width/height` trước khi return sớm** trong `resizeCanvas`.
4. **Đơn vị `--u-h/--u-w`** cho mọi chiều cao/ rộng modal & panel để hoạt động khi xoay giả; **nhân đôi CSS landscape**.
5. **`pointerdown preventDefault` trên nút/chip** để không mất focus ô nhập.
6. Hàm khai báo kiểu `function` được hoisting; nhưng `const/let` có **TDZ** – tránh gọi sớm (ví dụ hàm gọi trong `applyLanguage` chỉ được dùng các `const` phần tử đã khai báo ở đầu IIFE).
7. Mọi thứ trong **một IIFE**; id phần tử phải **duy nhất**, JS tham chiếu trực tiếp bằng `getElementById` ở đầu file.

## 8. Hạn chế / nợ kỹ thuật đã biết

- `applyPolaroidFrame()` + `buildTornRectPath()` (khung ảnh Polaroid mép xé) **vẫn còn trong code nhưng KHÔNG được gọi** (chủ dự án đã bỏ). Có thể xoá hoặc bật lại.
- `<title>` đang gõ sai: "PPV - **Progess** photo".
- Logo phụ thuộc **URL ngoài (ibb.co)**: mất mạng / bị chặn thì ảnh không có logo. Cân nhắc nhúng base64.
- Thư viện dùng `localStorage` (≈5MB) → **chỉ lưu được vài ảnh sau khi tải lại trang**. Hướng nâng cấp: IndexedDB / lưu `Blob`.
- Dấu \* & nhấp nháy chỉ là cảnh báo thị giác, **chưa có validation bắt buộc** trước khi chụp.
- Giờ in lên ảnh không có năm (`HH:mm-dd/MM`) theo ý chủ dự án hiện tại.
- Xác nhận ảnh tải lên **vừa lưu thư viện vừa tự tải file về** (trừ iPhone Safari) – có thể gây nhiều file tải xuống.
- Một số tinh chỉnh bố cục xoay giả (độ cao ô nhập, kích thước icon) đã làm theo ảnh chụp màn hình **nhưng chưa kiểm chứng trên máy thật** ở mọi kích thước.
- **Không có test tự động**; mới chỉ kiểm tra cú pháp bằng `node --check` và thử tay. Nên test thật trên iPhone Safari + Android Chrome, cả chế độ dọc / ngang thật / ngang giả, sáng/tối, VI/EN.

## 9. Quy trình làm việc với chủ dự án

- Chủ dự án **tự sửa code** giữa các lần rồi gửi lại file → **luôn lấy file mới nhất làm gốc**, không dùng bản cũ trong trí nhớ.
- Chủ dự án hay gửi **ảnh chụp màn hình có khoanh đỏ**: khoanh = vùng cần sửa; hiểu theo bố cục thực tế (lưu ý ảnh ở chế độ xoay giả bị xoay 90°: trên màn hình dọc, "dưới" ↔ "bên phải" của giao diện ngang).
- Ưu tiên **thay đổi nhỏ, đúng yêu cầu**; không thay đổi tính năng đã chốt (mục 6) nếu không được yêu cầu. Sau mỗi thay đổi: kiểm tra cú pháp JS, đảm bảo id không trùng, báo ngắn gọn bằng tiếng Việt những gì đã đổi + điều chưa kiểm chứng.
- Khi đổi UI phải xét **4 trường hợp**: dọc / ngang thật / ngang giả / màn hình rất nhỏ; và **2 theme**, **2 ngôn ngữ**.

## 10. Prompt mẫu để dán cho AI mới

> Bạn là kỹ sư front-end. Tôi gửi kèm (1) tài liệu bàn giao `PPV-app-handover.md` và (2) file `index.html` hiện tại của app PPV (một file HTML, JS thuần). Hãy đọc kỹ tài liệu, coi `index.html` là nguồn sự thật. Khi sửa: giữ nguyên các tính năng/quy ước ở mục 4, 6, 7; chú thích code bằng tiếng Việt; chỉ thay đổi đúng phần tôi yêu cầu; kiểm tra cú pháp JS (`node --check` trên thẻ `<script>`); nhớ sửa cả hai nơi CSS landscape (media query + `html.force-land`) và thêm chuỗi dịch vào cả `vi` lẫn `en`. Trả lời tôi bằng tiếng Việt, nêu rõ điều gì đã đổi và điều gì bạn chưa kiểm chứng được trên máy thật.
>
> Yêu cầu đầu tiên của tôi là: _[viết yêu cầu ở đây]_
