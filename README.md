# EX2 Lab

App tự viết cho màn hình Geely EX2. Đang ở **giai đoạn 1**: dò xem xe cho phép đọc những gì, kèm một màn hình chính đơn giản.

> App **chỉ đọc**, không điều khiển bất kỳ chức năng nào của xe. Đây không phải app của Geely. Tự cài phần mềm lên xe có thể ảnh hưởng bảo hành, bạn tự cân nhắc.

## App có gì

**Màn hình chính**
- Đồng hồ, thứ ngày tiếng Việt, thời tiết hiện tại (Open-Meteo, lấy theo vị trí xe, chưa có vị trí thì dùng Hà Nội).
- Ứng dụng yêu thích: bấm giữ một app để ghim hoặc bỏ ghim. Lần đầu tự ghim Maps, YouTube, Vietmap, Spotify nếu xe có.
- Danh sách tất cả ứng dụng.

**Dò thông số xe**
- Liệt kê mọi thông số xe mà hệ thống cho đọc (pin, lốp, tốc độ, điều hoà…) kèm giá trị hiện tại.
- Liệt kê các dịch vụ xe, app hệ thống của Geely/ECARX/Flyme và quyền chúng định nghĩa. Đây là thông tin để làm giai đoạn 2.
- Lưu báo cáo thành file `.txt`. Số khung và số serial được che bớt, chỉ giữ 3 ký tự cuối.

## Cài lên xe

Cần một máy tính có [ADB (Android Platform Tools)](https://developer.android.com/tools/releases/platform-tools) và xe đã bật ADB.

1. Lấy file `app-release.apk`: tải ở tab **Actions** của repo (mục *ex2-lab-apk*), hoặc tự build (xem dưới).
2. Nối máy tính với xe qua cáp USB hoặc Wi-Fi.
3. Chạy:

```bash
adb devices
```

```bash
adb install -r app-release.apk
```

4. Mở **EX2 Lab** trong danh sách ứng dụng của xe.

Chưa vào được ADB thì dừng lại, đừng thử cách khác. Báo lại để tính tiếp.

## Lấy báo cáo dò xe

1. Cắm USB vào xe (nếu muốn lưu ra USB).
2. Mở EX2 Lab › **Dò thông số xe** › **Bắt đầu dò**. Xe hỏi quyền thì bấm cho phép.
3. File được lưu ở:
   - USB: `Android/data/vn.dosie.ex2/files/ex2-bao-cao-….txt`
   - Bộ nhớ xe: thư mục `Download`
   - Hoặc lấy qua ADB:

```bash
adb pull /sdcard/Download/ .
```

4. Gửi file đó lại để làm giai đoạn 2. Nếu không lấy được file thì chụp màn hình kết quả.

## Tự build

Cần JDK 17+ và Android SDK (platform 34, build-tools 34).

```bash
./gradlew assembleRelease
```

File ra ở `app/build/outputs/apk/release/app-release.apk`.

File `app/ex2lab.keystore` là khoá ký riêng cho bản cài tay. Nó được đưa vào repo để mọi bản build có cùng chữ ký, cài đè lên nhau được. Không dùng khoá này để phát hành lên cửa hàng.
