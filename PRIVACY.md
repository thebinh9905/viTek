# Chính sách Quyền riêng tư / Privacy Policy — viTek

*Cập nhật lần cuối / Last updated: 2026-12-30*

## Tiếng Việt

**viTek** được thiết kế với nguyên tắc quyền riêng tư tuyệt đối trên thiết bị. Ngoại lệ duy nhất là ứng dụng riêng **viTek Smart** cho Android, mô tả ở mục 8:

1. **Không thu thập dữ liệu người dùng:** viTek không thu thập, không lưu trữ trên máy chủ bên ngoài và không chia sẻ bất kỳ văn bản nào bạn gõ, lịch sử gõ phím, hay thông tin định danh cá nhân nào.
2. **Xử lý 100% trên thiết bị:** Mọi thao tác gõ tiếng Việt (Telex/VNI), kiểm tra chính tả, mở rộng gõ tắt, chuyển mã văn bản, gợi ý từ/Emoji và Apple Intelligence đều chạy hoàn toàn cục bộ trên thiết bị của bạn.
3. **Không cần "Cho phép truy cập đầy đủ" (iOS/iPadOS) & 0 quyền `INTERNET` (Android):** Bàn phím `viTekKeyboard` khai báo `RequestsOpenAccess = false`; bản Android **không xin quyền `INTERNET`**, không tích hợp GMS/Firebase, và tự động tắt học/gợi ý trên ô mật khẩu cũng như chế độ ẩn danh (`IME_FLAG_NO_PERSONALIZED_LEARNING`).
4. **Linux (`fcitx5-vitek`) & Windows (`vitek-tsf`) hoàn toàn offline:** Dùng lõi Rust thuần `std` (0 dependency ngoài), không kết nối mạng, tự động chuyển pass-through và không học từ trên ô mật khẩu (`CapabilityFlag::Password` / `IS_PASSWORD`).
5. **Lưu trữ cục bộ & Đồng bộ iCloud tuỳ chọn:**
   - Tuỳ chọn kiểu gõ, bảng gõ tắt, danh sách từ ngoại lệ (bao gồm các từ nếu bạn bật *Tự học từ tiếng Anh khi nhấn Esc* — mặc định **tắt** — hoặc thêm thủ công), bộ nhớ tần suất từ cá nhân (1–3 từ, tối đa 500 mục/nhóm) và lịch sử Clipboard (tối đa 25 mục ghim + 25 mục gần đây; trên macOS tự động bỏ qua dữ liệu gắn nhãn ẩn của trình quản lý mật khẩu cùng các mẫu token/khoá phổ biến) chỉ lưu cục bộ trên thiết bị và có thể xoá bất cứ lúc nào.
   - **Đồng bộ iCloud là tuỳ chọn và mặc định TẮT.** Khi bạn chủ động bật **Đồng bộ iCloud**, viTek mới đồng bộ tuỳ chọn kiểu gõ và bảng gõ tắt qua `NSUbiquitousKeyValueStore`; các nhóm mẫu Clipboard đã ghim, Clipboard gần đây và từ vựng cá nhân đã học chỉ được đồng bộ khi bạn bật thêm đúng tuỳ chọn con tương ứng (tắt tuỳ chọn con sẽ gỡ các khoá dữ liệu tương ứng trên iCloud KVS). Văn bản đang gõ không bao giờ được đồng bộ.
6. **Không theo dõi (No Tracking):** viTek không tích hợp SDK quảng cáo hay phân tích của bên thứ ba (`NSPrivacyTracking = false`).
7. **Liên hệ:** Mọi thắc mắc về quyền riêng tư vui lòng gửi qua [GitHub Issues](https://github.com/thebinh9905/viTek/issues).
8. **viTek Smart (Android, ứng dụng riêng có Gemini):** Đây là bản cài tách biệt (`io.github.thebinh9905.vitek.smart`) có quyền `INTERNET`. Bản viTek Android thông thường vẫn không có quyền này.
   - Gemini **mặc định tắt** và chỉ chạy khi bạn bật. Bạn chọn một trong hai cách: chuyển nội dung sang ứng dụng Gemini của Google, hoặc dùng khóa Gemini API của mình để nhận câu trả lời ngay trên bàn phím. Khóa được mã hoá bằng Android Keystore và chỉ gửi tới Google để xác thực.
   - viTek Smart chỉ gửi khi bạn bấm một việc hoặc *Gửi*. Nội dung gửi gồm câu hỏi và đoạn văn bản hoặc ảnh dùng cho việc đó: nguồn bạn chọn (đoạn chọn, ô nhập, clipboard, nội dung chia sẻ, ảnh), hoặc nếu bạn không chọn nguồn thì là đoạn đang chọn, ảnh đã thêm hay cả ô nhập. Ảnh được thu nhỏ và bỏ thông tin EXIF như vị trí trước khi gửi.
   - Khi dùng ứng dụng Gemini, viTek mở ứng dụng đó với nội dung bạn vừa chọn (kèm ảnh nếu có). Từ đó áp dụng tài khoản, gói và cài đặt quyền riêng tư của bạn trong Gemini; viTek không thấy tài khoản này. Ảnh được giữ tạm trong bộ nhớ đệm của viTek tới lần chuyển tiếp theo. Khi bạn quay lại, viTek chỉ xem clipboard có gì mới hay không, và chỉ đọc nội dung khi bạn chạm "Dán từ Gemini".
   - Khi dùng khóa API, nội dung đi thẳng từ máy bạn tới Google, không qua máy chủ của viTek. viTek yêu cầu Google không lưu lượt hỏi để truy xuất lại (`store: false`). Việc xử lý còn lại theo [điều khoản Gemini API](https://ai.google.dev/gemini-api/terms): với hạn mức miễn phí, Google có thể dùng nội dung để cải thiện sản phẩm và cho người duyệt đọc.
   - Gemini bị ẩn ở ô mật khẩu, email, địa chỉ web, số và ở chế độ ẩn danh. Clipboard được đánh dấu nhạy cảm không được gửi.

---

## English

**viTek** is built with strict on-device privacy by design. The only exception is the separate **viTek Smart** app for Android, described in item 8:

1. **No Data Collection:** viTek does not collect, transmit to external servers, sell, or share any text you type, keystroke history, or personal identifiers.
2. **100% On-Device Processing:** All Vietnamese typing (Telex/VNI), spell-checking, shortcut expansion, text conversion, word/emoji suggestions, and Apple Intelligence writing features run entirely on your device.
3. **No Full Access (iOS/iPadOS) & Zero `INTERNET` Permission (Android):** The `viTekKeyboard` extension declares `RequestsOpenAccess = false`; the Android IME requests **no `INTERNET` permission**, includes no GMS/Firebase, and honors password fields and incognito mode (`IME_FLAG_NO_PERSONALIZED_LEARNING`).
4. **100% Offline Linux (`fcitx5-vitek`) & Windows (`vitek-tsf`):** Powered by the zero-dependency Rust core with no network access; password fields (`CapabilityFlag::Password` / `IS_PASSWORD`) pass straight through without learning.
5. **Local Storage & Optional iCloud Sync:**
   - Typing preferences, shortcuts, personal exception words (including words added only if you enable *Auto-learn English on Escape* — off by default — or add manually), on-device personal 1–3 word frequency counts (capped at 500 entries per tier), and Clipboard History (up to 25 pinned + 25 recent items; on macOS skipping concealed password-manager pasteboard types and common token/key formats) are stored locally and clearable anytime.
   - **iCloud Sync is optional and OFF by default.** Only after you enable **iCloud Sync** does viTek sync typing settings and shortcuts via `NSUbiquitousKeyValueStore`; pinned Clipboard snippets, recent Clipboard items, and learned personal vocabulary sync only when their specific sub-toggles are also enabled (turning a sub-toggle off removes its corresponding keys from iCloud KVS). Typed text is never synced.
6. **No Tracking:** viTek includes no third-party analytics or advertising SDKs (`NSPrivacyTracking = false`).
7. **Contact:** For privacy questions, please open an issue at [GitHub Issues](https://github.com/thebinh9905/viTek/issues).
8. **viTek Smart (Android, a separate app with Gemini):** This is a separate install (`io.github.thebinh9905.vitek.smart`) that has the `INTERNET` permission. The regular viTek Android app still does not.
   - Gemini is **off by default** and runs only after you turn it on. You choose one of two ways: hand content to Google's Gemini app, or use your own Gemini API key to get answers in the keyboard. The key is encrypted with Android Keystore and sent only to Google for authentication.
   - viTek Smart sends content only when you tap an action or *Send*. It sends your question and the text or image used for that action: the source you picked (selection, field, clipboard, shared content, image) or, if you picked none, the current selection, the attached image, or the whole field. Images are downscaled and stripped of EXIF data such as location first.
   - With the Gemini app, viTek opens that app with the content you picked (and the image, if any). Your account, plan and privacy settings in Gemini apply from there; viTek never sees that account. The image stays in viTek's cache until the next hand-off. When you come back, viTek only checks whether something new was copied, and reads it only when you tap "Dán từ Gemini".
   - With an API key, content goes straight from your device to Google, not through a viTek server. viTek asks Google not to store the interaction for later retrieval (`store: false`). Other processing follows the [Gemini API terms](https://ai.google.dev/gemini-api/terms): on the free quota, Google may use content to improve its products and human reviewers may read it.
   - Gemini is hidden in password, email, web address and number fields and in incognito mode. Clipboard content marked sensitive is never sent.
