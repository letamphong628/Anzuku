# Anzuku Toolkit

![Android](https://img.shields.io/badge/Android-9%2B%20(API%2028--35)-3DDC84?style=flat&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-100%25-7F52FF?style=flat&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat&logo=jetpackcompose&logoColor=white)
![ABI](https://img.shields.io/badge/ABI-armeabi--v7a%20%7C%20arm64--v8a-orange?style=flat)

**Anzuku** (`com.anzuku.toolkit`) là ứng dụng công cụ hệ thống Android tất-cả-trong-một, được thiết kế theo ngôn ngữ **Material Design 3 (Material You)** chuẩn Google. Ứng dụng hoạt động linh hoạt từ máy chưa Root (thông qua **Shizuku**) cho đến máy đã Root/Temp Root (**KernelSU / Magisk**).

---

## Tính năng chính

Anzuku tích hợp **6 phân hệ** trong một giao diện thống nhất (tự động thu gọn còn **5 tab** khi thiết bị không có Root):

### 1. Shizuku & Shell Core
* Tích hợp trực tiếp `dev.rikka.shizuku:api` và `provider`.
* Hiển thị trạng thái kết nối trực quan (ADB / Root / Chưa chạy / Chưa cấp quyền), hỗ trợ xin quyền ngay trong ứng dụng và hướng dẫn kích hoạt qua **Wireless Debugging** hoặc **PC ADB**.
* Cơ chế `CommandExecutor` thống nhất, tự động ưu tiên luồng thực thi: `Root (su)` → `Shizuku` → `Normal Shell`.

### 2. Debloat Apps (Gỡ ứng dụng hệ thống)
* Liệt kê ứng dụng hệ thống và người dùng kèm icon, package name và dung lượng.
* Bộ lọc thông minh: *Tất cả*, *Hệ thống*, *An toàn để gỡ (Recommended)*, *Cẩn thận*, *Đã gỡ/Vô hiệu hóa*.
* Hỗ trợ gỡ không cần Root (`pm uninstall -k --user 0`), vô hiệu hóa (`pm disable-user`) và khôi phục lại (`cmd package install-existing` / `pm enable`).
* **Sao lưu & Khôi phục** danh sách gói đã gỡ dưới định dạng `.json`.

### 3. KernelSU *(Hiển thị động)*
* Tự động kiểm tra trạng thái **Root / Temp Root** khi khởi động (`su -v`, `ksud`, `uid=0`). Tab này sẽ **ẩn hoàn toàn** trên thiết bị chưa Root để giữ giao diện gọn gàng.
* Xem thông tin Kernel (`uname -a`), phiên bản Root/KernelSU, quản lý quyền Superuser và quản lý Module (`/data/adb/modules`: bật/tắt module, cài đặt file `.zip` qua `ksud`).

### 4. Tối Ưu Hóa (Optimize)
* Tự động đọc thông số phần cứng (`MANUFACTURER`, `MODEL`, `HARDWARE`, RAM, phiên bản Android) để gợi ý cấu hình phù hợp: **Cân bằng**, **Tiết kiệm pin**, **Hiệu năng**.
* Thực thi tối ưu hóa hệ thống qua Shizuku/Root: biên dịch ứng dụng (`cmd package compile -m speed-profile -a`) kèm tiến trình trực tiếp, dọn bộ nhớ đệm (`pm trim-caches`) và dừng tiến trình nền.

### 5. Cài Đặt Nâng Cao (Advanced Tweaks)
* **Khu vực Shizuku (Không cần Root):** Tùy chỉnh DPI màn hình (`wm density`), tốc độ hoạt ảnh hệ thống, tần số quét (`peak_refresh_rate`) và quản lý quyền ẩn (`appops`).
* **Khu vực Root (Mở khóa khi có Root):** Chỉnh CPU Governor, system properties và ZRAM/Swappiness.
* Mọi tùy chỉnh nhạy cảm đều đi kèm hộp thoại xác nhận và nút **Khôi phục mặc định (Reset to Default)**.

### 6. Terminal (Chuẩn Termux)
* Xây dựng trên lõi `termux-terminal-emulator` (`terminal-view` & `terminal-emulator`) hỗ trợ màu ANSI, cuộn và chọn văn bản mượt mà.
* **Chế độ Hybrid:** Chuyển nhanh giữa 3 chế độ shell ngay trên thanh công cụ: `Normal ($)` | `Shizuku (ADB)` | `Root (#)`, hỗ trợ kết nối sang ứng dụng Termux nếu đã cài đặt.
* **Tùy biến sâu:** Đổi Theme (Material You Dynamic, Dracula, One Dark, Solarized, AMOLED Black), chỉnh cỡ chữ (Slider / Pinch-to-zoom), đổi font Monospace, thanh phím phụ (**Extra Keys Bar**) và menu **Lệnh Nhanh (Quick Snippets)**.

---

## Giao diện & Tương thích

* **Thiết kế:** Material Design 3, hỗ trợ Dynamic Color (Android 12+), Light / Dark / AMOLED Mode, sử dụng bộ font **Google Sans** (kèm fallback an toàn).
* **Đa ngôn ngữ (i18n):** Hỗ trợ đầy đủ **Tiếng Việt** và **English**, tự động nhận theo hệ thống và cho phép chuyển nhanh ngay trên Top App Bar (`AppCompatDelegate.setApplicationLocales`).
* **Tương thích rộng:** Hỗ trợ từ **Android 10 (API 29)** đến **Android 15 (API 35)** và đa kiến trúc **Multi-ABI** (`armeabi-v7a`, `arm64-v8a`).

---

## Kiến trúc & Công nghệ

* **Ngôn ngữ:** 100% Kotlin + Coroutines & Flow.
* **UI:** Jetpack Compose + Material 3.
* **Kiến trúc:** Clean Architecture + MVVM (`ui/`, `domain/`, `data/`, `core/shell/`).
* **Thư viện cốt lõi:** Shizuku API, Termux Terminal Emulator, AndroidX AppCompat & Material 3.


# 3. Build file APK Release
./gradlew assembleRelease
