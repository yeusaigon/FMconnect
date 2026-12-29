# Lịch sử phiên bản / Changelog — FM Connect

## `v42.4` (`Build 47` · 2026-12-29)
- **Tinh gọn toàn diện giao diện & loại bỏ mô tả thừa / trùng lặp (`activity_main.xml`, `MainActivity.kt`, `SettingsSearchEngine.kt`, `strings.xml`):**
  - **Trang chủ Radio:** Bỏ nhãn đếm `"6 kênh"` lặp lại ở đầu mục `Việt Nam` và `Quốc tế 24/7` (chỉ hiện `"Vuốt ngang ›"` khi danh sách Quốc tế cuộn ngang).
  - **Player lớn & Tablet Studio:** Bỏ hiển thị lặp đồng hồ đếm ngược Hẹn giờ dưới dòng phụ tên bài/đài; thu gọn nút `Radio <tần số>` trên Player Nhạc Offline thành pill căn giữa cân đối; ẩn Avatar tròn trùng lặp ở đáy thanh Rail bên trái trên Tablet / Màn hình Gập.
  - **Trang chính Cài đặt (`Settings Hub`):** Sửa tên mục `"Kênh & Kịch bản"` → **`Kênh & Thứ tự`**; đồng bộ kích thước icon `30dp`, màu riêng (Indigo) và bỏ chữ `"Nhanh"` thừa ở mục *Hướng dẫn sử dụng*; nâng cấp khối **Tiện ích Tài xế** sang kiểu **icon squircle 30dp + trạng thái ngắn 1 dòng bên phải** đồng bộ iOS (tiết kiệm ~90dp chiều cao).
  - **Trang con Cài đặt, Song ngữ & Tìm kiếm:** Chuyển tiêu đề 5 trang con Cài đặt & tab Music sang `@string` song ngữ Việt/Anh đầy đủ; bỏ câu mô tả hiển nhiên ở thẻ Ngôn ngữ; tự ẩn thanh giới hạn Podcast ngoài trang chủ khi không dùng bố cục Đầu xe Cổ điển; đổi `"PHẦN CỨNG, GPS & SAO LƯU"` → **`BLUETOOTH & SAO LƯU`**; cập nhật Hướng dẫn sử dụng theo Tab Podcast mới và vá 2 lỗi nhảy sai trang khi tìm kiếm *"Đồng bộ link đài"* (`SUB_ORDER`) và *"Smart Resume"* (`SUB_PODCAST`).

## `v42.3` (`Build 46` · 2026-12-28)
- **Gọn hóa hộp thoại cập nhật bản mới chuẩn họ `Connect` (`GitHubUpdateChecker.kt`, `MainActivity.kt`):**
  - Tự lọc bỏ tiêu đề Markdown, ký tự in đậm/code, tên biến kỹ thuật và `SHA-256`, chỉ hiển thị 2–3 ý ngắn gọn dễ đọc.
  - Chỉ giữ đúng 2 nút **`Cập nhật`** và **`Để sau`** (loại bỏ nút thứ 3 *Bỏ qua bản này*).

## `v42.2` (`Build 45` · 2026-12-28)
- **Cân đối chuyển đổi Nhạc ↔ Đài & Hẹn giờ chọn nhanh `30 / 60 / 90 phút` trên Player lớn (`activity_main.xml`, `MainActivity.kt`, `RadioPlaybackService.kt`):**
  - **Bổ sung nút `Nhạc máy` (`btnSheetToMusic`) ngay trên Player nghe Đài:** Giúp chuyển 1 chạm từ màn phát Radio sang Nhạc Offline (`[91.0] [Nhạc máy] [Làm mới]`), đối xứng hoàn toàn với nút quay lại Đài (`[Radio <tần số>]`) bên Player Nhạc.
  - **Đưa nút `Hẹn giờ` (`btnSheetSleepTimer`) lên thanh trên cùng (`sheetHeader`) của Player lớn:** Giải phóng hàng nút dưới, đồng thời khi chạm mở hộp chọn trực tiếp **`30 phút` · `60 phút` · `90 phút` · `Tắt hẹn giờ`** thay vì bấm vòng lặp tuần tự.
  - **Đồng bộ mức `90 phút`:** Thêm nút `90p` trong *Cài đặt → Phát & Điều khiển* (`btnTimer90`) và trình đơn *Hẹn giờ tắt* trên Android Auto (`opt_timer_90`).

## `v42.1` (`Build 44` · 2026-12-28)
- **Tinh gọn khu vực *Cài đặt → Giao diện* (`activity_main.xml`, `MainActivity.kt`, `SettingsSearchEngine.kt`, `StationRepository.kt`, `SmartScenarioEngine.kt`):**
  - **Bỏ thẻ chọn Sóng âm trong *Cài đặt*:** Người dùng vẫn đổi trực tiếp 3 hiệu ứng (*Cực quang AI / Cột phổ / Vòng hạt*) ngay trên nút góc trên-phải của trình phát lớn (`btnSheetWaveMode`) nên không cần lặp lại trong Cài đặt.
  - **Gỡ bỏ tính năng *Chống chói kính lái ban đêm*:** Loại bỏ thẻ cài đặt, lớp phủ `nightAmberOverlay`, từ khóa tìm kiếm và cấu hình liên quan để giao diện nhẹ nhàng, tinh gọn hơn.

## `v42.0` (`Build 43` · 2026-12-27)
- **Tách riêng tab `Podcast` — Bố cục 4 Tab (`Radio · Podcast · Music · Cài đặt`) trên Điện thoại, Galaxy Tab S5e, Màn hình Gập & Đầu Android Ô tô:**
  - **Trang `Radio` sạch & gọn hơn:** Chỉ giữ trọn vẹn **6 đài Việt Nam (`1B`) + 6 đài Quốc tế (`1A`)** (`3×2` vừa 1 màn hình trên Điện thoại/Tablet, `6×1` icon lớn trên Đầu xe rộng).
  - **Trang `Podcast` chuyên biệt (`pagePodcast`):** Nút **`+ Nguồn`** & **`↻`** ngay góc trên, thẻ **Nghe tiếp tập dở**, danh sách kênh đang theo dõi và danh sách tập mới hiển thị trực tiếp ngay bên dưới.
  - **Công tắc `Bố cục đầu Android ô tô` trong *Cài đặt → Giao diện* (`StationRepository.isCarClassicLayoutEnabled`):**
    - **`Mới · Icon lớn` (Mặc định):** Giữ nguyên bố cục đầu xe quen thuộc, tách Podcast sang tab riêng trên thanh `Car Unified Bar` (**4 tab**), phóng to 12 icon đài (~`+40%` diện tích chạm).
    - **`Cổ điển (Cũ)`:** Giữ y nguyên vị trí danh sách Podcast cạnh Quốc tế (`3×2`) và thanh `Car Unified Bar` **3 tab** cho tài xế đã quen bố cục cũ.

## `v41.0` (`Build 42` · 2026-12-27)
- **Bộ 12 Icon Đài iOS Vibrant Squircle Độc bản (`bg_vn_sq_*`, `ic_intl_sq_*`, `StationAdapter.kt`, `IntlStationAdapter.kt`, `StationLayoutPolicy.kt`):**
  - **6 Đài Việt Nam — Phong cách `1B` (Chữ Số Nghệ Thuật / Hero Type):** Tần số lớn làm tâm điểm trên nền squircle gradient ngọc sâu + họa tiết nền chìm riêng biệt cho từng đài (sóng cột `610 AM`, nhịp ECG `87.7 MHz`, cao tốc `91.0 HCM`, rãnh đĩa vinyl `92.5 MHz`, tia bình minh `95.6 MHz`, cung sóng phát `99.9 MHz`).
  - **6 Đài Quốc tế 24/7 — Phong cách `1A` (Biểu tượng Độc bản / Glyph):** Mỗi đài sở hữu 1 biểu tượng vector riêng chuẩn Apple Podcasts/Maps (Địa cầu + 3 ô chữ `BBC`, Kèn Saxophone & chữ thập Thụy Sĩ, Trăng khuyết & lá lo-fi, Núi/Mặt trời/Sóng Paradise, Đàn Guitar Acoustic Mellow, Tháp Eiffel & sóng nhạc Paris FIP).
  - **Tối giản tuyệt đối:** Chỉ giữ **đúng 1 dòng text duy nhất** dưới mỗi icon (bỏ toàn bộ mô tả phụ/thẻ AM-FM rườm rà), vòng viền cyan & chấm **LIVE** nhịp thở ôm gọn quanh từng squircle; hiển thị rực rỡ đồng nhất trên cả Chế độ Tối lẫn Sáng (Điện thoại, Galaxy Tab S5e, Màn hình Gập & Đầu Android ô tô).

## `v40.1` (`Build 41` · 2026-12-27)
- **Vá chuẩn giao diện Xoay Ngang điện thoại & Nâng cấp hiệu ứng tương tác hiện đại (`MainActivity.kt`, `activity_main.xml`, `StationAdapter.kt`, `IntlStationAdapter.kt`):**
  - **Căn giữa tuyệt đối nút Play/Pause (`btnSheetPlayPause`) ở mọi kích thước:** Thay `FloatingActionButton` bằng `ImageButton` tròn bo góc chuẩn Studio Player để biểu tượng `▶` / `||` luôn nằm chính giữa tâm nút tròn khi co giãn giữa Dọc (`68dp`) và Ngang hẹp (`48dp`).
  - **Thu gọn khung phụ đề thông minh khi Xoay Ngang hẹp (`compactLand`):** Tự rút gọn `1 dòng EN + 2 dòng VI` (12.5sp) và siết khoảng cách dọc để giữ trọn vẹn hàng 3 nút (`91.0 · Hẹn giờ · Làm mới`) cùng dải sóng âm đáy luôn hiển thị đầy đủ trên màn hình ngang điện thoại.
  - **Hiệu ứng tương tác hiện đại (Micro-interactions):** Độ nảy lò xo khi chạm toàn bộ nút điều khiển & Studio Player, nảy nút Play/Pause, trượt nhẹ ảnh bìa theo hướng chuyển đài (Next/Prev), mờ nổi mượt khung phụ đề và chấm **LIVE** nhịp thở trên thẻ đài đang phát.

## `v40.0` (`Build 40` · 2026-12-27)
- **Phụ đề trực tiếp Tiếng Anh → Tiếng Việt cho Đài Quốc tế — Chỉ dành cho Điện thoại & Tải tùy chọn (`LiveCaptionManager`, `LiveCaptionPolicy`, `LiveCaptionRepository`):**
  - **Chỉ hoạt động trên Điện thoại (`STANDALONE_PHONE`) & tự động ẩn hoàn toàn trên Đầu Android ô tô / Android Auto / Car Landscape:** Đảm bảo an toàn tuyệt đối khi lái xe và nhẹ RAM cho màn hình xe hơi.
  - **Hoàn toàn tùy chọn (Mặc định Tắt · Không độn dung lượng APK gốc):** Người dùng điện thoại khi mở Đài Quốc tế (như `BBC World Service`) có thể chạm nút **CC** trên trình phát lớn hoặc vào *Cài đặt → Giọng nói → Phụ đề trực tiếp* để tự chọn tải bộ mô hình AI offline (~40 MB Vosk English ASR + ~30 MB Google ML Kit Dịch Anh–Việt), xử lý 100% offline trên máy và có thể xóa bất cứ lúc nào để giải phóng bộ nhớ.
  - **Không xin quyền Micro (`RECORD_AUDIO`):** Âm thanh được lấy trực tiếp từ luồng giải mã nội bộ của `ExoPlayer` qua `AudioVisualizerProcessor` (giảm mẫu 16 kHz mono với bộ đệm giới hạn chống giật nhạc), giữ nguyên danh sách quyền tối giản tuyệt đối của FM Connect.

## `v39.0` (`Build 39` · 2026-12-27)
- **Sửa triệt để lỗi đồng bộ làm rơi 6 đài Quốc tế khỏi vòng chuyển đài (`RadioPlaybackService.kt`, `RadioQueuePlanner.kt`):**
  - **Tìm ra & vá tận gốc nguyên nhân ở `refreshMetadataAsync()`:** Trước đây khi vừa khởi động app (và mỗi 5 phút làm mới thông tin chương trình đài), hàm `refreshMetadataAsync` gọi `buildPlayableMediaItems()` (chỉ có 6 đài VN) và ghi đè lên hàng đợi 12 đài hợp nhất, khiến bấm Next hết 6 đài VN lại quay vòng về đài VN đầu tiên mà bỏ qua 6 đài Quốc tế. Nay chuyển sang `RadioQueuePlanner.planMetadataSync()` luôn giữ trọn vẹn **12 đài (`6 VN → 6 Quốc tế 24/7 → quay lại VN`)** và không làm ngắt tiếng luồng đang phát khi URL không đổi.
  - **Gia cố `ForwardingPlayer` (`sessionPlayer`) & `stepUnifiedRadio()`:** Mọi nút **Tới / Lui (`⏭`/`⏮`)** trên điện thoại, Studio Player, đầu xe Android, Widget ngoài màn hình, Android Auto lẫn nút vô-lăng Bluetooth AVRCP đều đi qua hàng đợi 12 đài thống nhất — kể cả bấm **Lui (`⏮`)** trên luồng trực tiếp có bộ đệm DVR cũng chuyển ngay sang đài trước đó thay vì tua lại 3 giây.

## `v38.0` (`Build 38` · 2026-12-27)
- **Gia cố toàn diện độ ổn định Audio Focus & Sửa triệt để lỗi tắt Radio khi bản đồ đọc điều hướng qua tai nghe (`SmartAudioFocusPolicy.kt`, `RadioPlaybackService.kt`, `VoicePromptPlayer.kt`):**
  - **Tự động hạ tiếng êm hoặc tự phát lại Radio 100% sau khi Google Maps / Vietmap đọc chỉ đường qua tai nghe dây & Bluetooth:** Thay thế cơ chế focus mặc định của ExoPlayer bằng máy trạng thái `SmartAudioFocusPolicy` kết hợp `AudioManager.AudioPlaybackCallback` (không cần thêm quyền):
    - Khi Maps xin nhường âm thanh (`TRANSIENT_CAN_DUCK`), mặc định Radio hạ tiếng êm (`~22%`) giữ nguyên luồng trực tuyến rồi tự tăng lại `100%` ngay khi Maps nói xong.
    - Khi Maps đọc qua Bluetooth tai nghe (SCO/HFP `LOSS_TRANSIENT`) hoặc phát sinh lỗi `AUDIOFOCUS_LOSS` tạm trong lúc `USAGE_ASSISTANCE_NAVIGATION_GUIDANCE` đang hoạt động, app giữ nguyên ý định phát (`userWantsPlayback`), hiển thị trạng thái *"Đang nhường điều hướng…"* và **tự động khôi phục luồng trực tiếp (`recoverLiveEdge`) ngay khi Maps đọc xong** (có bộ giám sát chống rơi tín hiệu `AUDIOFOCUS_GAIN` trên tai nghe Bluetooth Samsung/Android 14–15).
    - Vẫn tôn trọng tuyệt đối khi người dùng chủ động bấm Tạm dừng, rút tai nghe (`AUDIO_BECOMING_NOISY`) hoặc mở YouTube / Spotify / TikTok (`USAGE_MEDIA`) — không bao giờ giành lại âm thanh trái ý muốn.
  - **Tự phục hồi luồng Radio cứng cáp hơn:** Tự gọi `recoverLiveEdge()` khi mạng thật `NET_CAPABILITY_VALIDATED` khôi phục trong `onCapabilitiesChanged` (thoát hầm/tầng hầm) và khi luồng HLS/Icecast đột ngột kết thúc (`STATE_ENDED`); bổ sung bộ hẹn giờ an toàn `15–20s` trong `VoicePromptPlayer` để không bao giờ bị kẹt giảm âm lượng vĩnh viễn khi TTS lỗi.
  - **Nâng độ chính xác nhận diện thông minh (`SmartScenarioEngine.kt`, `DrivingSensorFusion.kt`):** Tự tắt đọc thông báo app trong lúc bản đồ hoặc cuộc gọi đang nói; triệt tiêu cảnh báo giả lỗi luồng/mạng khi đang nhường điều hướng; siết ngưỡng cảm biến rung xe (`>= 4` mẫu trong `>= 8s`) và bỏ xử lý phanh gấp thừa để tiết kiệm pin hơn.
  - **Tự động kiểm tra & nhắc cập nhật khi mở khu vực Cài đặt (`GitHubUpdateChecker.kt`, `MainActivity.kt`):** Chuẩn hóa đồng bộ theo họ ứng dụng *Connect* (`minIntervalMs = 60s` mỗi khi vào tab *Cài đặt*, tự bật hộp thoại cập nhật nếu có bản mới, nút hành động tự đổi thành `• Cập nhật <tag>` lưu cache mở lại tức thì mà không cần chờ tải lại).

## `v37.0` (`Build 37` · 2026-12-26)
- **Thiết kế lại thẻ đài Việt Nam gọn đồng bộ phong cách Quốc tế 24/7 & Xóa triệt để lỗi đè chữ màn hình ngang (`item_station.xml`, `StationAdapter.kt`, `StationLayoutPolicy.kt`):**
  - **Không bao giờ chồng lấn chữ trên mọi thiết bị:** Chuyển hoàn toàn thẻ đài Việt Nam từ `FrameLayout` đè tầng sang 2 bố cục `LinearLayout` độc lập được kiểm soát bởi `StationLayoutPolicy`:
    - *Thẻ Ngang gọn (`< 86dp` — Điện thoại xoay ngang như Samsung S23 Ultra, Đầu Android ô tô chia đôi màn hình / màn hẹp):* Icon màu nhận diện bên trái + tần số lớn & thể loại gọn bên phải (`60dp`), loại bỏ 100% lỗi chữ tần số đè lên huy hiệu `AM/FM/GT`.
    - *Thẻ Dọc đồng bộ Quốc tế (`≥ 86dp` — Điện thoại dọc, Màn hình gập Z Fold, Đầu Android ô tô màn rộng):* Cùng khung nền, viền bo, icon nhận diện 6 màu sắc/biểu tượng riêng biệt và chấm phát trực tiếp đồng bộ hệt dãy **Quốc tế 24/7** ngay bên dưới (tự thích ứng chuẩn cả Chế độ Tối và Sáng).
  - **Tối ưu chiều cao Quốc tế 24/7 trên Điện thoại xoay ngang (`IntlStationAdapter.kt`):** Thu gọn thẻ Quốc tế xuống `92dp` khi xoay ngang điện thoại để thấy trọn vẹn cả 6 đài Việt Nam lẫn đầy đủ biểu tượng + tên + thể loại các đài Quốc tế ngay trong một khung hình mà không bị cắt chân.

## `v36.0` (`Build 36` · 2026-12-26)
- **Vòng chuyển đài liên tục Việt Nam ↔ Quốc tế 24/7 (`RadioQueuePlanner` & `RadioPlaybackService`):**
  - Hợp nhất danh sách phát Radio (`6 đài Việt Nam → 6 đài Quốc tế 24/7 → quay lại Việt Nam`) ở chế độ `REPEAT_MODE_ALL`: bấm Next/Prev trên app, vuốt bìa Player, Widget hoặc phím vô-lăng đi hết 6 đài VN sẽ tự động chuyển tiếp sang đài Quốc tế và vòng lại đài VN mà không cần thoát ra chọn tay.
  - Tự động đọc thông báo ngắn bằng giọng nói khi bước từ đài VN sang Quốc tế (và đọc lại tên tần số chuẩn studio khi quay về đài VN); ghi nhớ chính xác đài nghe gần nhất (kể cả đài Quốc tế) khi chuyển sang Nhạc Offline hoặc mở lại app.
  - Giữ **Nhạc Offline** tách biệt khỏi vòng Next đài để khi lướt kênh không bị trôi nhầm vào hàng trăm bài hát.
  - **Nút chuyển nhanh Radio ↔ Nhạc máy 1 chạm trên Media Bar & Studio Player (`btnMiniToggleMode`, `btnCarMiniToggleMode`, `btnStudioToggleMode`):** Chạm 1 lần ngay bên cạnh nút Next trên **Mini Media Bar** (Điện thoại), **Car Unified Bar** (Đầu Android ô tô) hoặc ngay hàng nút **Studio Player** (Màn gập/Ngang) để bật thẳng bài Nhạc Offline đang nghe dở (Smart Resume) và chạm lại đúng vị trí đó để quay về đài Radio gần nhất.

## `v35.0` (`Build 35` · 2026-12-26)
- **Tinh giản chuyên sâu tập trung Nghe Đài, Podcast, Nhạc Offline & Tiện ích thiết yếu:**
  - **Loại bỏ 3 nhóm tính năng dư thừa để app gọn nhẹ & nhanh hơn:** Gỡ bỏ hoàn toàn *Đồng hồ & Cảnh báo Tốc độ GPS / Cao tốc OSM*, *Chế độ Im lặng để ngủ (Không làm phiền)*, *Giờ cao điểm tự ưu tiên 91.0 HCM*, và *Thư giãn buổi tối (21:00–05:00)*. Toàn bộ các tiện ích cốt lõi (Nhắc hạn Đăng kiểm/Bảo hiểm/Nhớt, Cứu hộ Offline & Tọa độ GPS, Maps Về Nhà/Đi Làm, Thời tiết sáng, Giảm chói đêm, Hẹn giờ tắt) tiếp tục hoạt động trọn vẹn.
  - **Thẻ Tác giả & Cập nhật chuẩn mới (2 dòng · 1 nút hành động):** Chỉ hiển thị Icon, **Tên phần mềm + Phiên bản**, **Tác giả + Ngày cập nhật**, cùng duy nhất nút **`Kiểm tra` / `Cập nhật`** (tự động kiểm tra bản mới ngầm ngay khi mở trang *Cài đặt*), bỏ toàn bộ link dài và nút phụ thừa.

## `v34.0` (`Build 34` · 2026-12-25)
- **Nhận diện chuẩn Đầu Android ô tô mọi kích cỡ & Phân biệt Tablet / Màn hẹp:**
  - **Sửa triệt để lỗi đầu Android ô tô bị nhận nhầm thành Tablet / Điện thoại xoay ngang:** Bổ sung bộ nhận diện phần cứng đầu xe thế hệ mới (`queryIntentActivities` tương thích Android 15 phát hiện Zlink/Tlink/Carlink/FYT/Topway/XYAuto + kiểm tra điện áp pin thực & cảm biến rung/tiệm cận trên màn ngang `< 600dp`), đồng thời truyền tín hiệu cảm biến thật vào bộ phân loại tư thế để không còn hiện nhầm thanh Navigation Rail thứ 2 cạnh dock xe hơi.
  - **Tự động co giãn thông minh cho đầu Android hẹp & chia đôi màn hình (Split-Screen):** Tự chuyển lưới Radio VN sang `3×2` khi chiều ngang khả dụng `< 580dp` (`6×1` khi rộng), Quốc tế `2×3` & Podcast `1 cột` khi `< 680dp`, thu gọn đệm chữ thanh dưới cùng và cho phép cuộn ngang thanh shortcut `[Nhà] [Công ty] [Google Maps] [Spotify]` khi chia đôi màn hình với Google Maps.
  - **Loại bỏ cắt chữ `AM / MHz / HCM` trên thẻ đài gọn:** Kích hoạt thẻ Vector sắc nét tự co chữ cho lưới hẹp / xoay ngang thay vì `centerCrop` ảnh vuông 1:1.
  - **Nút chọn thủ công 1 chạm trong Cài đặt (*Giao diện*):** Thêm mục **Chế độ hiển thị Thiết bị** (`Tự động | Đầu Android xe | Tablet / Gập`) kèm hỗ trợ tìm kiếm song ngữ, giúp ép đúng giao diện trên các đầu Android OEM lạ.

## `v33.0` (`Build 33` · 2026-12-25)
- **Tinh chỉnh Giao diện & Dữ liệu theo phản hồi thực tế:**
  - **Nhãn `● LIVE` màu đỏ trên màn hình ngang:** Thay dòng chữ *"Đang phát trực tiếp"* ở Studio Player bằng huy hiệu `● LIVE` màu đỏ nổi bật.
  - **Dùng biểu tượng gọn + giải thích khi chạm/giữ:** Thay nút chữ *Toàn màn hình* & *Im lặng để ngủ* bằng 2 icon vector gọn gàng; chạm icon trăng khuyết bật/tắt kèm thông báo giải thích chức năng, nhấn giữ hiện chú thích cho cả 2 nút.
  - **Sắp xếp lại Hub Cài đặt:** Nhóm **Tiện ích Tài xế** gọn ngay phía trên trong khu vực Cài đặt, đưa thẻ *Phiên bản & Cập nhật* xuống đáy ngay trên *Khôi phục mặc định*.
  - **Làm sạch Danh bạ Cứu hộ Offline:** Loại bỏ các số điều hành cao tốc thiếu đồng nhất, chỉ giữ 6 đầu số quốc gia/ETC chuẩn xác (`113`, `114`, `115`, `1900 8099`, `1900 6010`, `1900 9080`) cùng 2 ô lưu số Garage & Bảo hiểm riêng của người dùng.

## `v32.0` (`Build 32` · 2026-12-25)
- **Bộ 6 Tiện ích Tài xế mới (giữ nguyên màn hình nghe đài gọn sạch):**
  1. **Nút `Im lặng để ngủ` (1 chạm):** Hạ âm lượng phát xuống 50%, bật EQ Night dịu tiếng, tắt tạm mọi giọng đọc thông báo & bật giảm chói ấm; bấm lại tự khôi phục đúng cài đặt trước đó.
  2. **Xoay vòng Ngưỡng Tốc độ 1 chạm + Cảnh báo Giọng nói:** Chạm trực tiếp viên tốc độ GPS để xoay `Tự động OSM → 60 → 80 → 100 → 120 → Tắt`, tự đọc cảnh báo khi vượt ngưỡng bằng TTS tiếng Việt (tùy chọn dò tốc độ đường OSM kèm ký hiệu `~` ước lượng).
  3. **Sổ Nhắc Hạn Xe gọn nhẹ (100% Offline):** Theo dõi ngày hết hạn *Đăng kiểm*, *Bảo hiểm TNDS*, *Thay nhớt*, cảnh báo thông báo hệ thống Android khi còn `7 / 15 / 30` ngày kèm nút **`Test thông báo ngay`**.
  4. **Thẻ Cứu hộ & Tọa độ GPS (100% Offline):** Tích hợp sẵn đầu số chính thức (`113/114/115`, Cục CSGT `1900 8099`, `VETC`, `ePass`, điều hành các tuyến cao tốc lớn), 2 ô lưu số Garage/Bảo hiểm riêng và sao chép/gửi SMS tọa độ GPS hiện tại (không cần quyền `CALL_PHONE`/`SEND_SMS`).
  5. **Mở nhanh Maps `Về Nhà / Đi Làm` 1 chạm:** Hỗ trợ nhập địa chỉ, tọa độ GPS hoặc dán link Google Maps để gắn nút dẫn đường ngay trên thanh ứng dụng lái xe.
  6. **Thời tiết gắn vào Lời chào buổi sáng:** Tự lấy dự báo qua **Open-Meteo** (miễn phí, không cần API key, lưu đệm 3 giờ) và đọc nối tiếp ngay sau lời chào buổi sáng (kèm nút nghe thử).

## `v30.1` (`Build 31` · 2026-12-25)
- **Tinh chỉnh cân đối bố cục Điện thoại Xoay ngang & Full Player:**
  - Khắc phục triệt để tình trạng hàng nút `Radio` / `Hẹn giờ` bị cắt mép dưới khi mở **Full Player** ở chế độ điện thoại xoay ngang phát Nhạc Offline hoặc Podcast (do có thêm thanh tua), đồng thời hạ chiều cao dải sóng âm đáy (`40dp`) và chừa vùng an toàn để sóng âm không chạm bìa nhạc hay nút bấm.
  - Tinh chỉnh **Live Studio Player** bên phải (tăng khoảng hở đáy `38dp`, sóng âm `32dp` tách hẳn viền nút) và làm gọn chiều cao thẻ Radio VN cột trái (`74dp`) để lộ rõ hơn hàng đài Quốc tế 24/7.

## `v30.0` (`Build 30` · 2026-12-25)
- **Thống nhất đánh số phiên bản:** Từ bản này, số hiển thị khớp trực tiếp số bản dựng (`v30.0 · Build 30`) để người dùng dễ theo dõi cập nhật.
- **Giao diện Màn hình Gập & Máy tính bảng (Jetpack WindowManager):**
  - **Mở bung 2 khung (Dual-Pane):** Thanh điều hướng dọc bên trái (`Navigation Rail`), danh sách đài/nhạc bên trái, **Live Studio Player** luôn hiện bên phải kèm sóng âm cạnh đáy và tự chừa rãnh an toàn tránh nếp gấp bản lề dọc.
  - **Cài đặt 2 cột Master-Detail:** Khi mở bung màn hình ở tab *Cài đặt*, danh mục + thanh tìm kiếm giữ cố định bên trái, toàn bộ tùy chỉnh hiển thị trực tiếp bên phải.
  - **Chế độ Gập chữ L (Flex Tabletop Mode):** Tự kích hoạt khi gập nửa góc ngang trên Z Fold / Z Flip — nửa trên hiện bìa lớn, tốc độ GPS & sóng âm; nửa dưới là bảng cảm ứng phẳng có 6 nút đài VN 1 chạm và cụm điều khiển lớn.
- **Chế độ Điện thoại Xoay ngang (Car Vent Mount):** Cho phép xoay ngang mượt không ngắt nhạc (`configChanges`) với thanh điều hướng gọn bên trái và trình phát mini bên phải; có sẵn 3 công tắc bật/tắt độc lập trong *Giao diện* và bổ sung vào từ điển tìm kiếm cài đặt (`46` mục) + *Hướng dẫn sử dụng*.
- **Bảo toàn 100% đầu Android ô tô & Vá lỗi đóng Player lớn:** Cô lập hoàn toàn chế độ Cockpit 18 kênh của đầu Android ô tô khỏi logic màn hình gập; khắc phục lỗi cảm biến/hẹn giờ vô tình dừng khi thu gọn Player toàn màn hình.

## `v1.27.1` (`versionCode 29` · 2026-12-25)
- **Kiểm toán ổn định & Chính xác 100 kịch bản theo 3 môi trường:**
  - Nâng cấp banner thông báo nổi rõ trên cả **Player toàn màn hình** (`elevation="28dp"`) và tự chừa vùng an toàn tai thỏ + thanh dock đầu xe.
  - Chặn giọng nhắc nghỉ lái phát nhầm khi nghe đài bằng điện thoại tại nhà; hoàn thiện lọc Wi-Fi không dữ liệu (`S002`) không nhầm với hầm (`S001`), định tuyến chuẩn `S059` về *Giọng nói*, và lọc nghiêng/xoay dự phòng trên máy thiếu cảm biến Gravity/Gyro.
- **Tương thích mọi màn hình & Nâng cấp lâu dài:**
  - Mở khóa xoay màn hình cho đầu Android `1024×600`, `1280×720`, `1920×720` và hộp Android AI Box; sửa hoàn chỉnh `43/43` đích tìm kiếm Cài đặt.
  - Nâng cấp **kiểm tra cập nhật GitHub 2 tầng** (REST API + Web Redirect vượt giới hạn 4G CGNAT), chuẩn hóa Foreground Service Android 15 và làm sạch bản sao lưu JSON.

## `v1.27.0` (`versionCode 28` · 2026-12-24)
- **Đa ngôn ngữ & Tìm kiếm Cài đặt thông minh:**
  - Chuyển đổi giao diện tức thì **Tiếng Việt ↔ English** ngay trong *Cài đặt*.
  - Thanh tìm kiếm từ điển **43 mục Cài đặt** hỗ trợ gõ không dấu, tiếng Anh và khớp gần đúng (*fuzzy search*), chạm kết quả tự mở trang con, cuộn tới đúng dòng và nháy sáng.
- **Trợ lý 100 Kịch bản Thông minh (Tách biệt 3 môi trường):**
  - Tự động nhận diện **Điện thoại / Màn gập**, **Android Auto Wi-Fi / USB** và **Cài trực tiếp trên Đầu Android ô tô** để chỉ thông báo đúng ngữ cảnh thực tế, không báo nhầm khi xoay máy hoặc trên đầu xe không pin.
  - Kiểm chứng kép vật lý (**Con quay hồi chuyển + Trọng lực + Gia tốc + Giảm tốc GPS thực**) cho cảnh báo phanh gấp & vượt tốc độ; tối giản còn 1 công tắc Bật/Tắt gọn trong *Cài đặt*.
- **Tinh chỉnh Trải nghiệm & Giao diện:**
  - Cân đối cụm nút `Radio` / `Hẹn giờ` trên Player lớn, hiệu ứng đàn hồi chạm cuối dải Quốc tế 24/7, thẻ Tác giả & Cập nhật 1 dòng gọn gàng và tự động đồng bộ *Hướng dẫn sử dụng*.

## `v1.26.0` (`versionCode 27` · 2026-12-24)
- **Quản lý & Tự phân tích Nguồn Podcast:** Cho phép dán link RSS, Apple Podcasts, website bất kỳ hoặc tìm theo tên kênh để thêm nguồn Podcast mới (ghim lên đầu trang chủ), tùy chọn số lượng hiển thị ngoài màn hình chính (`Ẩn / 2 / 4 / 6 / Tất cả`).
- **Icon Ứng dụng Tết & Lịch Âm:** Cập nhật biểu tượng ứng dụng mùa Xuân và lời chúc Tết Âm lịch bằng giọng đọc offline.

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
