<div align="center">

<img src="assets/store/hero-vi.png" alt="Cú Lạc của viTek đứng cạnh dòng chữ Gõ tiếng Việt đúng từng dấu" width="100%">

# viTek

**Bộ gõ tiếng Việt mã nguồn mở, chạy hoàn toàn trên máy của bạn.**

[Cài đặt](#cài-đặt) · [Tính năng](#tính-năng) · [Tài liệu](docs/README.md) · [Quyền riêng tư](PRIVACY.md) · [English](README.en.md)

</div>

viTek tự nhận Telex và VNI theo từng từ, để yên tiếng Anh lẫn code, và không cần quyền đặc biệt nào để gõ. Bộ gõ dùng được trên macOS, iPhone, iPad; bản Linux, Windows và Android đang ở giai đoạn thử nghiệm.

<img src="assets/store/gallery-1.png" alt="Ba ảnh giới thiệu: gõ tiếng Việt đúng từng dấu, hiểu cả Telex lẫn VNI, từ tiếng Anh giữ nguyên" width="100%">

<img src="assets/store/gallery-2.png" alt="Ba ảnh giới thiệu: viết chỉn chu ngay khi gõ, một tay vẫn gõ thoải mái, không cần cấp toàn quyền" width="100%">

## Gõ thế nào, ra thế ấy

| Bạn gõ | viTek viết |
|---|---|
| `vieetj` hoặc `vie65t` | việt |
| `tieegns` (đảo phím khi gõ nhanh) | tiếng |
| `reset server userName github.com` | reset server userName github.com |
| `=45k*12` | kết quả bằng số và bằng chữ |

## Tính năng

- **Telex và VNI cùng lúc.** Không phải chọn trước kiểu gõ. Dấu kiểu mới (hoà) hay cũ (hòa) tuỳ bạn.
- **Tiếng Anh giữ nguyên.** Hơn 300 từ thông dụng, `camelCase`, `snake_case`, URL và email không bị bỏ dấu nhầm. Trên macOS, viTek nhớ `VI/EN` theo từng ứng dụng.
- **Gợi ý khi bạn cần.** Gợi ý từ tắt sẵn. Bật lên, viTek đoán cả cụm (`cơ sở` → `dữ liệu`) và nhận bằng <kbd>Tab</kbd> trên macOS.
- **Công cụ chữ ngoại tuyến.** Thêm dấu câu, sửa chính tả, dịch teencode, khôi phục dấu, chuyển VNI/TCVN3 sang Unicode.
- **Gõ tắt và clipboard.** Macro có ngày, giờ, vị trí con trỏ; lịch sử sao chép mở bằng <kbd>⌃⌥V</kbd> trên macOS.
- **Bàn phím hợp tay.** Một tay, chia đôi, vuốt xuống để gõ số và ký hiệu trên iPhone và iPad.

<img src="assets/store/macos.png" alt="Cửa sổ cài đặt, lịch sử clipboard và thanh gợi ý của viTek trên macOS" width="100%">

## Riêng tư từ thiết kế

Chữ bạn gõ được xử lý trên máy. Trên macOS, viTek không cần quyền Trợ năng để gõ. Trên iPhone và iPad, bàn phím không xin Truy cập đầy đủ. Trên Android, ứng dụng không khai báo quyền Internet. Đồng bộ iCloud tắt sẵn. Đọc thêm trong [chính sách quyền riêng tư](PRIVACY.md).

## Cài đặt

| Nền tảng | Trạng thái | Hướng dẫn |
|---|---|---|
| macOS 14 trở lên, Apple Silicon | Dùng được | [Cài trên macOS](docs/INSTALL.md) |
| iOS và iPadOS 26 trở lên | Dùng được, tự build bằng Xcode | [Build và phát hành](docs/APPSTORE.md) |
| Linux (Wayland, X11) | Thử nghiệm | [Fcitx5](Apps/linux/fcitx5-vitek/README.md) · [IBus](Apps/linux/ibus-vitek/README.md) |
| Windows 10 và 11 | Thử nghiệm | [Windows](Apps/windows/vitek-tsf/README.md) |
| Android 15 và 16 | Thử nghiệm | [Android](Apps/android/README.md) |

Cài nhanh trên macOS từ mã nguồn (cần Xcode 26 trở lên và XcodeGen):

```sh
git clone https://github.com/thebinh9905/viTek.git
cd viTek
CONFIGURATION=Release scripts/install_dev.sh
```

Sau đó chọn **viTek** trong menu nguồn nhập `🌐` rồi gõ thử `vieetj`. Bản DMG và Homebrew sẽ có tại trang [Releases](https://github.com/thebinh9905/viTek/releases) từ lần phát hành đầu tiên.

## Dành cho nhà phát triển

viTek có hai lõi cùng hành vi: Swift 6 cho Apple và Rust không phụ thuộc thư viện ngoài cho Linux, Windows, Android. Cả hai phải cho cùng kết quả trên 1.116 ca kiểm thử trong [`spec/test-vectors.json`](spec/test-vectors.json).

```sh
swift test                                           # Lõi Swift
swift run vitek-spec --check spec/test-vectors.json  # Đối chiếu đặc tả chung
scripts/verify_rust_c_abi.sh                         # Lõi Rust và C ABI
```

[Kiến trúc](docs/ARCHITECTURE.md) · [Quy tắc gõ](docs/ENGINE.md) · [Lộ trình](docs/ROADMAP.md) · [Đóng góp](CONTRIBUTING.md) · [Bảo mật](SECURITY.md) · [Nguồn dữ liệu](SOURCES.md) · [Changelog](CHANGELOG.md)

## Giấy phép

[MIT](LICENSE) © 2026 Binh Luong và những người đóng góp cho viTek.
