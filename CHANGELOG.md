# Lịch sử phiên bản / Changelog — FM Connect

## `v1.25.0` (`versionCode 26` · 2026-12-24)
- **Thông báo cập nhật qua GitHub Releases (`GitHubUpdateChecker`):** Tự động kiểm tra bản phát hành mới mỗi 12 giờ (kèm tùy chọn *Bỏ qua bản này* và nút *Kiểm tra cập nhật* thủ công trong *Cài đặt*).
- **Chuẩn bị mã nguồn công khai:** Bổ sung `README.md` (Tiếng Việt), `README.en.md` (English), `CHANGELOG.md`, `.gitignore` chặt chẽ và ẩn số điện thoại cá nhân sang liên kết GitHub `yeusaigon/FMconnect`.

## `v1.24.0` (`versionCode 25` · 2026-12-23)
- **Tối ưu Cockpit đầu Android ô tô:**
  - Hiển thị đủ `18/18` kênh trên 1 màn hình ngang không cần cuộn (`6×1` Radio VN + `3×2` Quốc tế + `2×3` Podcast Tiếng Việt), cân bằng đáy 2 cột dưới.
  - Thẻ Radio VN dùng lớp vẽ vector/chữ gốc auto-size (`17–33sp`) tránh cắt chữ trên các tỷ lệ màn hình ngang (`1024×600`, `1280×720`, `1920×720`).
  - Gộp thanh điều hướng `[Radio | Music | Cài đặt]` và Mini Player thành 1 thanh đáy duy nhất (`56dp`), giữ cụm shortcut ứng dụng lái xe gọn trên header (`36dp`), tăng tương phản ban đêm và trạng thái `● Đang phát`.

## `v1.22.0` (`versionCode 23` · 2026-12-23)
- **Sửa đóng băng sóng âm từ Widget:** Quản lý thống nhất `AudioVisualizerHub.isUiObserving` tại `MainActivity`, tự kích hoạt lại khung hình khi gắn vào cửa sổ hoặc kết nối `MediaController`.

## `v1.21.0` (`versionCode 22` · 2026-12-23)
- **Widget kiểu Spotify:** Hỗ trợ ảnh bìa & trạng thái thời gian thực cho cả 4 nguồn (Radio VN, Quốc tế 24/7, Podcast RSS, Nhạc Offline) với nền gradient nhuộm màu theo kênh.

## `v1.19.0 – v1.20.0` (`versionCode 20–21` · 2026-12-23)
- **Sóng âm cạnh đáy & Trang chính 3 dáng:** Đồng bộ 3 hiệu ứng (`✦ Cực quang AI`, `Cột phổ`, `Vòng hạt`) ở cạnh đáy màn hình không cần quyền micro; nâng cấp logo Monogram/Vector offline cho Quốc tế & Podcast.

## `v1.15.0 – v1.18.0` (`versionCode 16–19` · 2026-12-22 – 2026-12-23)
- **Siêu ứng dụng lái xe:** Mở rộng lên 6 đài Quốc tế 24/7 & 6 kênh Podcast RSS Tiếng Việt, thêm shortcut ứng dụng lái xe, lệnh giọng nói Gemini/Assistant, GPS Speed HUD, tự giảm chói ban đêm, DSP Equalizer và sao lưu JSON.

## `v1.0.0 – v1.14.0` (`versionCode 1–15` · 2026-12-21 – 2026-12-22)
- Xây dựng lõi phát Jetpack Media3 + Android Auto `MediaLibraryService`, 6 đài Radio VN, phát Nhạc Offline `≥ 3 phút` kèm Smart Resume & tự cứu sóng, giọng đọc MP3 offline, lịch Việt Nam, Widget `4×1` / `2×1` và bộ cài đặt phân nhóm.
