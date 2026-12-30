# `viTek Keyboard for Android`

Bàn phím tiếng Việt sử dụng lõi Rust **`CoreRust/vitek-core`** (~800 KB) qua C11 JNI (`libvitek_jni.so`), hỗ trợ **16 KB memory page** (Android 15+/16+).

## Hai bản
| Bản (`flavor`) | Ứng dụng | Mạng | Dùng cho |
|---|---|---|---|
| `offline` | viTek (`io.github.thebinh9905.vitek`) | **0 quyền `INTERNET`**, không có mã mạng | F-Droid, người cần offline tuyệt đối |
| `smart` | viTek Smart (`io.github.thebinh9905.vitek.smart`) | Gemini, mặc định tắt | Người muốn hỏi Gemini ngay trên bàn phím |

Hai bản không dùng GMS/Firebase, cài song song được, và việc gõ tiếng Việt luôn xử lý trên máy.

## Gemini trong viTek Smart
1. Mở viTek Smart, thẻ *Cài đặt*, bật **Dùng Gemini trên bàn phím** và dán khóa từ [Google AI Studio](https://aistudio.google.com/apikey).
2. Trên bàn phím, bấm biểu tượng Gemini ở đầu thanh công cụ để gõ câu hỏi, hoặc mở **Công cụ viết** để chọn một việc: sửa lỗi, viết lại, đổi giọng, rút gọn, dịch, tóm tắt, soạn trả lời, trích dữ liệu.
3. Nguồn nội dung: đoạn chọn, cả ô nhập, clipboard, một ảnh, hoặc nội dung chia sẻ từ ứng dụng khác qua *Gửi tới bàn phím viTek*.
4. Xem kết quả rồi bấm **Dùng bản này** (thay bản gốc, có **Hoàn tác**), **Chèn** hoặc sao chép. Chọn kiểu khác hoặc gõ yêu cầu để chỉnh tiếp. viTek không tự chèn, và không thay thế nếu văn bản gốc đã đổi.

Mã nằm trong `app/src/smart/`: `GeminiKeyboard` (điều khiển), `GeminiPanelView` + `PromptField` (giao diện), `GeminiClient` (Interactions API, `store: false`), `GeminiSettings` (khóa mã hoá bằng Android Keystore). `app/src/main/` chỉ biết giao diện `SmartKeyboard`. Quyền riêng tư: [PRIVACY.md](../../PRIVACY.md), mục 8.

## Thiết kế
Bàn phím và ứng dụng dùng chung bảng màu Material 3 (`ui/VitekTheme.kt`): màu động theo hình nền từ Android 12, bảng xanh dự phòng cho máy cũ, có giao diện tối. Bố cục phím theo thói quen Gboard: ký hiệu khi giữ phím, phím nổi, chạm đúp Shift để khóa chữ hoa, phím Enter đổi theo ô nhập. Để xuất ảnh kiểm tra giao diện, đặt `VITEK_SCREENSHOT_DIR` rồi chạy `scripts/verify_android_app.sh`.

## Cấu trúc
- `core-jni/`: cầu nối C11 JNI (`vitek_jni.c`, `-Wall -Wextra -Werror`, `-Wl,-z,max-page-size=16384`) + `CMakeLists.txt` + test JVM (`VitekJniSmokeTest.java`).
- `app/`: ứng dụng Kotlin + Jetpack Compose M3 (2 tab: *Bàn phím* & *Cài đặt*), `KeyPlaneView` (Canvas 120Hz + Split Layout cho Foldable/Tablet), `TouchInputRouter` đa chạm, `InputConnectionAdapter` (bảo vệ mật khẩu & ẩn danh), và `VitekInputMethodService` (hỗ trợ cả bàn phím cứng Bluetooth/DeX).
- `fdroid/`: công thức build tái lập cho **F-Droid**.

## Kiểm thử nhanh cầu nối JNI trên máy tính (không cần Emulator)
```bash
scripts/verify_android_jni.sh
```

## Kiểm thử ứng dụng (không cần Emulator)
Chạy bộ gõ thật với ô nhập và Gemini giả lập, build hai bản và kiểm tra bản `offline` không có quyền mạng:
```bash
Apps/android/scripts/build_rust_android.sh
scripts/verify_android_app.sh
```

## Build APK Android
```bash
chmod +x Apps/android/scripts/build_rust_android.sh
Apps/android/scripts/build_rust_android.sh
cd Apps/android && gradle assembleRelease
```
