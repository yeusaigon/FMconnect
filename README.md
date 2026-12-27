# FM Connect

**Ứng dụng nghe Radio Việt Nam, Radio Quốc tế 24/7, Podcast Tiếng Việt và Nhạc Offline** tối ưu chuyên biệt cho **Điện thoại Android**, **Điện thoại Màn hình Gập (Z Fold / Z Flip / Pixel Fold)**, **Điện thoại xoay ngang**, **Android Auto (Wi-Fi / USB)** và **Màn hình ngang đầu Android ô tô**.

🌐 **Ngôn ngữ / Language:** **Tiếng Việt** | [English](README.en.md)  
📦 **Phiên bản mới nhất:** `v39.0` (`Build 39`) · Android `8.0+` (`minSdk 26`, `targetSdk 35`)  
⬇️ **Tải bản cài đặt APK:** [GitHub Releases](https://github.com/yeusaigon/FMconnect/releases/latest) · 📜 [Lịch sử phiên bản](CHANGELOG.md)

---

## Hình ảnh thực tế

### Trên màn hình ngang đầu Android ô tô
![Giao diện Cockpit trên đầu Android ô tô](docs/screenshots/car-head-unit.jpg)

### Trên điện thoại Android
| Trang chính (Radio · Quốc tế · Podcast) | Player lớn & Sóng âm đáy màn hình | Nhạc Offline (≥ 3 phút) |
| :---: | :---: | :---: |
| <img src="docs/screenshots/mobile-home.jpg" width="240" alt="Trang chính trên điện thoại" /> | <img src="docs/screenshots/mobile-player.jpg" width="240" alt="Player lớn với sóng âm" /> | <img src="docs/screenshots/mobile-music.jpg" width="240" alt="Danh sách Nhạc Offline" /> |

---

## 1. Kênh & Nội dung tích hợp sẵn (18 kênh)

| Nhóm | Danh sách kênh |
| --- | --- |
| **Radio Việt Nam (6 kênh)** | `610 AM` · `87.7 MHz` · `91.0 HCM` (Giao thông đô thị) · `92.5 MHz` · `95.6 MHz` · `99.9 MHz` |
| **Radio Quốc tế 24/7 (6 kênh · 0 quảng cáo)** | `BBC World Service` · `Radio Swiss Jazz` · `SomaFM Groove Salad` · `Radio Paradise` · `Radio Paradise Mellow` · `FIP Radio France` |
| **Podcast Tiếng Việt (6 kênh mặc định + Tự thêm RSS)** | `VnExpress Hôm nay` · `Tuổi Trẻ Tin tức` · `Tri Kỷ Cảm Xúc` · `VnExpress Điểm tin` · `VnExpress Hộp đen` · `Người Thành Công` *(hỗ trợ dán link RSS / Apple Podcasts hoặc tìm theo tên kênh)* |

---

## 2. Tính năng nổi bật

- **Giao diện thích ứng 5 tư thế màn hình (Jetpack WindowManager):**
  - **Điện thoại gập mở bung (Dual-Pane & Tablet):** Thanh điều hướng dọc bên trái (`Navigation Rail`), danh sách đài/nhạc bên trái và **Live Studio Player** luôn mở bên phải, tự chừa rãnh an toàn tránh nếp gấp vật lý. Ở tab *Cài đặt*, tách **2 cột Master-Detail** (Danh mục trái · Tùy chỉnh phải).
  - **Gập chữ L đặt bàn / táp-lô (Flex Tabletop Mode):** Tự nhận diện khi gập nửa góc ngang trên Z Fold / Z Flip — nửa trên hiển thị bìa kênh lớn, tốc độ GPS và sóng âm cực quang; nửa dưới là bảng điều khiển cảm ứng phẳng với 6 nút chọn đài VN 1 chạm và cụm điều khiển lớn.
  - **Điện thoại xoay ngang (kẹp cửa gió / táp-lô):** Tự động xoay mượt không đứt tiếng, chia bố cục 2 khung gọn có thanh điều hướng trái và trình phát mini trực quan bên phải.
  - **Điện thoại dọc / Màn hình ngoài Cover Screen:** Lưới `3×2` đài VN, dải vuốt ngang Quốc tế, danh sách Podcast kiểu Spotify, Player lớn với bìa lớn & hiệu ứng **Cực quang AI / Cột phổ / Vòng hạt** ở cạnh đáy.
  - **Đầu Android ô tô (màn hình ngang hẹp/rộng & chia đôi) và Android Auto (Wi-Fi / USB):** Tự phân biệt đầu Android xe hơi với Tablet/Màn gập (có nút chọn `Tự động | Đầu Android xe | Tablet` trong *Giao diện*), tự thích ứng từ `6×1` đến `3×2` trên đầu xe hẹp hoặc chia đôi với Google Maps, giữ gộp thanh điều hướng + Mini Player và chuẩn `MediaLibraryService` cho Android Auto.
- **Quản lý Nguồn Podcast mở rộng:** Dán link RSS, Apple Podcasts, trang web hoặc gõ tên kênh để tự tìm & ghim nguồn Podcast yêu thích lên trang chủ; tùy chọn số lượng kênh hiển thị (`Ẩn / 2 / 4 / 6 / Tất cả`).
- **Nghe Nhạc Offline thông minh:** Tự quét nhạc `≥ 3 phút` trên máy, nhớ vị trí nghe dở (*Smart Resume*), tự chuyển sang nhạc máy khi mất mạng và báo khi có sóng Radio trở lại.
- **Hỗ trợ lái xe an toàn & 100 Kịch bản Thông minh:**
  - Thông báo giọng nói tiếng Việt offline (412 clip MP3 tích hợp sẵn) khi chuyển kênh, chào theo tên & lịch Âm Dương / lễ Tết.
  - Hệ thống **100 kịch bản ngữ cảnh** tự phân biệt *Điện thoại*, *Android Auto Wi-Fi/USB* và *Đầu Android ô tô*, kết hợp GPS + cảm biến chuyển động/ánh sáng/nhiệt pin để nhắc đúng lúc, không làm phân tâm khi lái.
  - Nhắc nghỉ lái đường dài, tự giảm chói ban đêm, DSP (`Voice`, `Bass`, `Night`), Sổ nhắc hạn xe, Cứu hộ Offline, Maps Về Nhà/Đi Làm, Thời tiết sáng và chuyển nhanh `91.0 HCM` ↔ `99.9 MHz`.
- **Song ngữ Việt/Anh, Tìm kiếm Cài đặt & Cập nhật tự động:** Đổi ngôn ngữ **Tiếng Việt ↔ English** tức thì; tìm nhanh cài đặt có dấu/không dấu/gần đúng; Widget `4×1` & `2×1` kiểu Spotify; sao lưu JSON; **tự động thông báo bản mới từ GitHub Releases**.

---

## 3. Quyền riêng tư & An toàn

FM Connect được thiết kế tối giản quyền hệ thống:
- **Không** xin quyền Micro (`RECORD_AUDIO`) — hiệu ứng sóng âm lấy trực tiếp từ luồng phát nội bộ.
- **Không** xin quyền đọc toàn bộ ứng dụng (`QUERY_ALL_PACKAGES`).
- **Không** xin quyền vị trí chạy nền (`ACCESS_BACKGROUND_LOCATION`).

---

## 4. Hướng dẫn cài đặt (Người dùng cuối)

1. Mở trang **[Releases mới nhất](https://github.com/yeusaigon/FMconnect/releases/latest)** và tải tệp `.apk` (`FM-Connect_*_release.apk`).
2. Trên điện thoại hoặc đầu Android ô tô, mở tệp `.apk` vừa tải (bật *Cho phép cài đặt từ nguồn này* nếu được hỏi).
3. Nếu muốn hiện trên **Android Auto Wi-Fi** (khi cài qua APK ngoài CH Play): mở *Cài đặt Android Auto trên điện thoại* → bấm nhiều lần vào *Phiên bản* để bật *Chế độ nhà phát triển* → bật **Nguồn không xác định (Unknown sources)**.

---

## 5. Build từ mã nguồn (Dành cho lập trình viên)

- **Yêu cầu:** JDK 17, Android SDK (`compileSdk 35`, `minSdk 26`), Gradle Wrapper đi kèm (`./gradlew`).
- **Chạy kiểm thử & build Debug:**
  ```bash
  ./gradlew testDebugUnitTest assembleDebug
  ```
- **Build Release tự ký:** Tạo tệp `_keystore/keystore.properties` (chứa `storeFile`, `storePassword`, `keyAlias`, `keyPassword` của riêng bạn) hoặc chỉnh `signingConfigs` trong `app/build.gradle.kts`, sau đó chạy:
  ```bash
  ./gradlew testReleaseUnitTest lintRelease assembleRelease
  ```

---

## Tác giả

**Phan Minh Trí** — Dự án cá nhân phát triển ứng dụng Radio & Giải trí trên ô tô (`vn.personal.vohradio`).
