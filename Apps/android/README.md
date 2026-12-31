# `viTek Keyboard for Android`

Bàn phím tiếng Việt sử dụng lõi Rust **`CoreRust/vitek-core`** (~800 KB) qua C11 JNI (`libvitek_jni.so`), hỗ trợ **16 KB memory page** (Android 15+/16+).

## Hai bản
| Bản (`flavor`) | Ứng dụng | Mạng | Dùng cho |
|---|---|---|---|
| `offline` | viTek (`io.github.thebinh9905.vitek`) | **0 quyền `INTERNET`**, không có mã mạng | F-Droid, người cần offline tuyệt đối |
| `smart` | viTek Smart (`io.github.thebinh9905.vitek.smart`) | Gemini, mặc định tắt | Người muốn hỏi Gemini ngay trên bàn phím |

Hai bản không dùng GMS/Firebase, cài song song được, và việc gõ tiếng Việt luôn xử lý trên máy.

## Gemini trong viTek Smart
1. Mở viTek Smart, thẻ *Cài đặt*, bật **Dùng Gemini trên bàn phím** và chọn cách kết nối:
   - **Ứng dụng Gemini** (mặc định): không cần khóa. viTek mở ứng dụng Gemini với sẵn nội dung, nên dùng đúng gói bạn đăng nhập ở đó, kể cả Google AI Pro. Sao chép câu trả lời, quay lại và chạm **Dán từ Gemini**.
   - **Trả lời ngay trên bàn phím**: dán khóa từ [Google AI Studio](https://aistudio.google.com/apikey). Gói Google AI Pro có [tín dụng API hằng tháng](https://aistudio.google.com/docs/google-ai-plans) dùng được với khóa trả phí của bạn.

   Google chưa cho ứng dụng bên thứ ba đăng nhập thẳng vào gói AI Pro, và viTek không mượn thông tin đăng nhập của ứng dụng khác.
2. Trên bàn phím, bấm **Hỏi Gemini** để gõ câu hỏi, hoặc chạm con cú để mở **Công cụ viết** để chọn một việc: sửa lỗi, viết lại, đổi giọng, rút gọn, dịch, tóm tắt, soạn trả lời, trích dữ liệu.
3. Nguồn nội dung: đoạn chọn, cả ô nhập, clipboard, một ảnh, hoặc nội dung chia sẻ từ ứng dụng khác qua *Gửi tới bàn phím viTek*.
4. Xem kết quả rồi bấm **Dùng bản này** (thay bản gốc, có **Hoàn tác**), **Chèn** hoặc sao chép. Chọn kiểu khác hoặc gõ yêu cầu để chỉnh tiếp. viTek không tự chèn, và không thay thế nếu văn bản gốc đã đổi.

Mã nằm trong `app/src/smart/`: `GeminiKeyboard` (điều khiển), `GeminiPanelView` + `PromptField` (giao diện), `GeminiClient` (Interactions API, `store: false`), `GeminiSettings` (khóa mã hoá bằng Android Keystore). `app/src/main/` chỉ biết giao diện `SmartKeyboard`. Quyền riêng tư: [PRIVACY.md](../../PRIVACY.md), mục 8.

## Thiết kế
Nền tảng là Material 3, còn diện mạo là của viTek: xanh và vàng lấy từ cú viTek, phông Be Vietnam Pro, phím nổi như phím cú đang cầm (`ime/KeycapDrawable.kt`), màu vàng dành cho hành động chính. Người dùng có thể chuyển sang màu theo hình nền từ Android 12. **Thanh chọn dấu** (`core/ToneOptions.kt`, `ime/ToneBarView.kt`) hiện từ đang gõ với từng dấu do chính lõi gõ tính ra. Để xuất ảnh kiểm tra giao diện, đặt `VITEK_SCREENSHOT_DIR` rồi chạy `scripts/verify_android_app.sh`.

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

## Thử trên máy ảo không có KVM
Test JVM không tải thư viện native của APK, nên hãy mở bàn phím ít nhất một lần trên Android thật hoặc máy ảo trước khi phát hành. Máy chủ không có KVM vẫn chạy được ảnh `system-images;android-33;aosp_atd;x86_64` với `ANDROID_I_WANT_MY_TCG=yes` và `emulator -accel off -no-window` (khởi động khoảng 6 phút). Ảnh ATD tắt vẽ giao diện; bật lại bằng `adb root` và `adb shell setprop debug.hwui.drawing_enabled 1`.
