# Nhật ký Thay đổi (Changelog)

Mọi bản phát hành của **viTek** sử dụng quy tắc phiên bản **`YYYYMMDD.X.YYY`** (`macOS` / `GitHub Releases`) và dạng rút gọn bỏ số `0` đệm đầu (`YYYYMMDD.X.Y`) trên **iOS App Store Connect**.

---

## Chưa phát hành

- **Android, viTek Smart:** Ứng dụng riêng có Gemini ngay trên bàn phím: hỏi tự do, sửa lỗi, viết lại, đổi giọng, dịch, tóm tắt, soạn trả lời và trích dữ liệu từ đoạn chọn, ô nhập, clipboard, ảnh hoặc nội dung chia sẻ. Gemini mặc định tắt. Có hai cách kết nối: chuyển sang ứng dụng Gemini để dùng đúng gói đang đăng nhập ở đó (kể cả Google AI Pro), hoặc dùng khóa API của người dùng để nhận câu trả lời ngay trên bàn phím. Bản viTek Android thông thường giữ nguyên **0 quyền `INTERNET`**.
- **Android, giao diện riêng của viTek:** Dựng lại trên nền Material 3 với xanh và vàng của cú viTek, phông Be Vietnam Pro, phím nổi, giao diện tối và biểu tượng ứng dụng. Có ký hiệu khi giữ phím, khóa chữ hoa, trang ký hiệu thứ hai và phím Enter đổi theo ô nhập (tìm, gửi, tiếp...). Có thể chuyển sang màu theo hình nền.
- **Android, sửa lỗi sập khi mở bàn phím:** `libvitek_core.so` thiếu tên thư viện nên `libvitek_jni.so` tìm nó theo đường dẫn trên máy build và không tải được trên điện thoại. `verify_android_app.sh` nay chặn lỗi này.
- **Android, pin và hiệu năng:** Phím nổi vẽ ngay trong bàn phím thay vì mở một cửa sổ cho mỗi chữ, không vẽ lại khi ngón tay chỉ nhích, thanh chọn dấu dùng lại khung có sẵn, mã bàn phím được biên dịch trước khi cài. Khi bàn phím ẩn, phím xóa đang giữ dừng ngay và câu hỏi Gemini đang chờ dừng sau 30 giây.
- **Android, thanh chọn dấu:** Khi gõ một từ, bàn phím hiện từ đó với từng dấu để chạm chọn. Tắt được trong cài đặt.

---

## `20261228.1.001` *(iOS `20261228.1.1` — Mốc phát hành đầu tiên trên `thebinh9905/viTek`)*

Bản phát hành khởi đầu sạch trên kho mã nguồn **`thebinh9905/viTek`** (chuyển đổi định danh ngược **`io.github.thebinh9905.*`**, hợp nhất kiến trúc **Spec-Locked Dual-Core, Native Hosts**).

### Kiến trúc Lõi kép & Đặc tả Vàng
- **Swift 6 Native (0 FFI) cho Apple (`macOS 14+`, `iOS & iPadOS 26+`)** và **lõi Rust thuần `std` (~1,0 MB, 0 crate bên thứ ba)** cho Linux, Windows & Android, xuất **C11 ABI v1 (30 ký hiệu)**.
- **Bộ kiểm thử vàng `spec/test-vectors.json`:** **1.116 vector** (`typing=1007`, `shortcuts=6`, `conversions=19`, `smartPunct=35`, `predictions=21`, `langMode=5`, `suggestionShortcuts=11`, `backups=7`, `encryptedBackups=5`) khoá tương đương 100% giữa Swift, `CVitekCore` và Rust.
- **Chất lượng & hiệu năng:** `vitek-eval` **12 suite (210/211 — 99,53%)** gồm câu hỏi held-out **F1=100%**, sửa chính tả held-out **100%**, hoàn thiện câu **100%** và `domain_packs_heldout` **100%**; `vitek-bench` p99 `< 10 µs` trên Apple Silicon (cổng CI `< 50 µs`).

### Nền tảng Hỗ trợ
- **macOS 14+ (`InputMethodKit`):** **0 gạch chân**, gợi ý tắt mặc định, Notch/OLED Dynamic Island, nhớ `VI/EN` theo từng ứng dụng, `ClipboardPanel` (`⌃⌥V`), `QuickActionPanel` (`⌃⌥A`), Liquid Glass `SettingsWindow`, `InstallerApp` và Homebrew Cask (`thebinh9905/vitek`).
- **iOS & iPadOS 26+ (`UIInputViewController`):** Bàn phím Liquid Glass 120Hz, bố cục iPad Pro & Foldable Split, `RequestsOpenAccess = false`, `TypingWidget`, `AppIntents` và kiểm định tự động `scripts/verify_appstore.sh`.
- **Linux (`fcitx5-vitek` & `ibus-vitek`):** Hai adapter C++20 đầy đủ cho Wayland/X11 & GNOME/Ubuntu/Fedora (mặc định không gạch chân, bỏ qua ô mật khẩu/Terminal, nhớ `VI/EN`, gõ tắt `{{cursor}}`, `=calc`, `:emoji`, 4 gói chuyên ngành, `.vitekbackup`/`.viteksync` E2EE), kèm packaging Arch `PKGBUILD` & Nix `default.nix`.
- **Windows 10/11 (`vitek-tsf` & `viTekSettings.exe`):** Adapter COM TSF UTF-16 không `SendInput` Backspace giả, thanh gợi ý nổi Win32 `WS_EX_NOACTIVATE`, hot-reload `TsfSettingsStore`, ứng dụng cấu hình `viTekSettings.exe` (Mica/Dark, E2EE) và manifests Winget/Scoop (`thebinh9905.viTek`).
- **Android 15/16 (16 KB page):** Cầu nối C11 JNI (`io.github.thebinh9905.vitek`), giao diện Kotlin/Compose M3 2 tab, bàn phím cứng Bluetooth/DeX, **0 quyền `INTERNET`** & không GMS, kèm F-Droid recipe.
- **Web Playground (`site/`):** JS engine đồng bộ **855 vector** trực tiếp từ Swift engine.

### Tính năng Nổi bật
- **Bộ gõ song ngữ & phím tắt tối ưu:** Tự nhận Telex/VNI, `uô ↔ ươ`, `viw`/`yw`/`uyw`, khôi phục đảo phím >100 WPM, bảo vệ 306 từ tiếng Anh & Smart Token Bypass; nhận gợi ý mặc định bằng **`Tab`** *(tuỳ chọn `Tab hoặc Space` / `⌥Space`)*, `⌥Tab`/`⌃N`/`⌃P`, `⌥1–5`, `Esc`.
- **Từ vựng, sửa chính tả & tiện ích offline:** **2.078 mục từ vựng** + **4 gói chuyên ngành tuỳ chọn** (`tech`, `finance`, `legal`, `medical`, mặc định tắt), **314 cặp sửa đồng âm/chính tả**, sửa chính tả & hoàn thiện câu ngoại tuyến, `SmartPunctuation` v2, máy tính nhanh `=45k*12` (số + chữ Việt), `:emoji`, `VNI`/`TCVN3` → `NFC` và macro động (`{{date}}`, `{{time}}`, `{{clipboard}}`, `{{uuid}}`, `{{cursor}}`).
- **Sao lưu & đồng bộ mã hoá đầu cuối E2EE:** `.vitekbackup` v1 tombstone-safe & **`.viteksync` v1 (`PBKDF2-HMAC-SHA256` 210.000 vòng + `ChaCha20-Poly1305` AEAD, 0 thư viện ngoài)** đồng nhất từng byte giữa Swift và Rust (`vitek_backup_encrypt` / `vitek_backup_decrypt`), hỗ trợ đồng bộ thư mục & WebDAV HTTPS trên CLI và cả 5 OS (Android qua SAF, giữ nguyên 0 quyền `INTERNET`).

### Tự động hoá CI/CD & Phát hành
- **CI (`.github/workflows/ci.yml`):** **9 job** phủ Swift macOS, iOS Simulator, Linux Swift 6, Rust (Ubuntu/Windows), `fcitx5-vitek`, `ibus-vitek`, `vitek-tsf`, Android JNI và Web Playground.
- **Release CD (`.github/workflows/release.yml`):** **5 job** đóng gói tự động macOS `.dmg` + Cask, Linux `fcitx5-vitek` & `ibus-vitek` `.tar.gz`, Windows TSF `.zip` và Android đa ABI `.apk` kèm `SHA256SUMS.txt`.
- **Quản trị phiên bản:** `scripts/version.sh` đồng bộ tự động **10 tệp** phiên bản & manifest; `scripts/check_release_readiness.sh` và [docs/RELEASE-CHECKLIST.md](docs/RELEASE-CHECKLIST.md).
