# Tìm App

Kính lúp nhỏ cạnh dãy chấm trang. Chạm để mở danh sách ứng dụng A-Z, tìm không dấu.
Cần Android 11 trở lên (làm mờ nền từ Android 12). Java thuần, không dùng thư viện ngoài.

## Build
- Android Studio: mở thư mục này, chọn Build > Build APK(s).
- GitHub: đẩy mã lên một repo, vào tab Actions, tải tệp TimApp.
- Dòng lệnh: `./gradlew :app:assembleRelease`

APK nằm ở `app/build/outputs/apk/release/app-release.apk`.

## Cài lần đầu
1. Cài APK, mở app, cấp hai quyền trong mục Cấp quyền.
2. Nếu quyền bị mờ (Android 13 trở lên): Cài đặt > Ứng dụng > Tìm App > menu ba chấm > Cho phép cài đặt bị hạn chế.
3. Bật nút, chọn Chỉnh vị trí, kéo kính lúp tới cạnh dãy chấm, chạm để lưu.

## Tiết kiệm pin (HomeWatcher.java)
- Tắt màn hình: ngừng kiểm tra.
- Ở màn hình chính: chỉ kiểm tra sau khi chạm, thêm một lần dự phòng mỗi 5 giây.
- Trong app khác: kiểm tra mỗi 1 giây trên luồng nền (hằng số AWAY).
- Không wakelock, không alarm, không mạng.

`app/dev.keystore` chỉ là khóa ký dùng thử. Đổi khóa riêng trước khi phát hành.
