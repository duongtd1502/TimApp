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
- Không wakelock, không alarm.

## Nút dịch theo số chấm trang (Dots.java)
Android không có API cho biết số trang của màn hình chính. Mặc định người dùng chọn số chấm.
Tùy chọn Tự nhận màn hình chính dùng quyền Trợ năng (PagesService.java), chỉ nghe app màn hình chính:
đọc số trang và ẩn nút khi mở nhóm app.

## Phát hành OTA
1. Tăng `versionCode` và `versionName` (dạng x.y.z) trong `app/build.gradle`, sửa `RELEASE_NOTES.md`.
2. Đẩy lên `main`. GitHub tự build và tạo Release gồm `TimApp.apk`, `update.json`.

App chỉ tự kiểm tra tối đa một lần mỗi ngày, lúc vừa đóng màn hình tìm hoặc mở Cài đặt.
Trước khi cài, app đối chiếu SHA-256, tên gói, phiên bản và khóa ký.

`app/dev.keystore` chỉ là khóa ký dùng thử. Đổi khóa riêng trước khi phát hành.
