# PersonalGoalTracker

Ứng dụng Android giúp quản lý mục tiêu cá nhân: đặt mục tiêu, chia nhỏ thành công việc, ghi nhận tiến độ, xếp lịch theo ngày/tuần/tháng, nhận nhắc nhở và nhờ trợ lý AI (Gemini) gợi ý kế hoạch.

---

## 1. Tính năng chính

| Nhóm | Mô tả |
|---|---|
| **Tài khoản** | Đăng ký / đăng nhập bằng Gmail qua Firebase Authentication (xác minh email, quên mật khẩu qua link, đổi mật khẩu). Hỗ trợ thêm tài khoản offline lưu trên máy. |
| **Mục tiêu** | Tạo, sửa, xóa mục tiêu; phân nhóm (cá nhân, học tập, công việc, đọc sách, chạy bộ, sức khỏe, tài chính, khác); mô tả, hạn chót; tìm kiếm và lọc theo nhóm / trạng thái / thời hạn (ngắn ≤ 30 ngày, trung 31–90, dài > 90). |
| **Đo tiến độ** | Hai cách: checklist công việc, hoặc số lượng tích lũy với đơn vị tùy chọn (trang, km, buổi, phút…). Ghi nhận theo ngày, sửa/xóa bản ghi, biểu đồ 7 ngày gần nhất. |
| **Công việc & nhật ký** | Mỗi mục tiêu có danh sách task (hạn, mức quan trọng, hoàn thành) và nhật ký ghi chú. |
| **Lịch** | Xem theo ngày / tuần / tháng; deadline mục tiêu và task hiển thị trên lịch; tạo lịch có giờ bắt đầu–kết thúc, lặp hàng tuần, liên kết mục tiêu/task; tự động từ chối lịch trùng giờ. |
| **Trợ lý AI** | Chat với Gemini; khi người dùng cho phép, AI phân tích mục tiêu và lịch rảnh để đề xuất kế hoạch / lộ trình. Người dùng xem trước, chỉnh và chọn đề xuất trước khi lưu. Lịch do AI tạo có màu tím riêng. |
| **Thông báo** | Trung tâm thông báo trên Home: mục tiêu/task quá hạn hoặc sắp đến hạn trong 7 ngày, lịch hôm nay, cảnh báo rủi ro. Có notification Android nhắc định kỳ (bật/tắt trong Cài đặt). |
| **Thống kê** | Tiến độ theo nhóm, mục tiêu rủi ro, gợi ý ưu tiên. |
| **Sao lưu** | Xuất / nhập toàn bộ dữ liệu tài khoản ra tệp JSON. |

---

## 2. Công nghệ sử dụng

| Thành phần | Công nghệ |
|---|---|
| Ngôn ngữ | Kotlin 2.0.21 (JVM target 17) |
| Giao diện | XML Layout + View system, **Material Design 3** (Material Components 1.12.0), AppCompat 1.7.0 |
| Build | Gradle (Kotlin DSL), Android Gradle Plugin 8.7.3 |
| SDK | `minSdk 26` (Android 8.0), `targetSdk 34`, `compileSdk 35` |
| Xác thực | Firebase Authentication (Email/Password) |
| AI | Firebase AI Logic → Gemini Developer API |
| Bảo vệ API | Firebase App Check (Debug provider cho bản debug, Play Integrity cho bản release) |
| Bất đồng bộ | Kotlin Coroutines 1.9.0 |
| Lưu trữ | SQLite (`SQLiteOpenHelper`), SharedPreferences |
| Nhắc nhở | `AlarmManager` + `BroadcastReceiver` + Notification Channel |
| Bảo mật mật khẩu offline | PBKDF2WithHmacSHA256 + salt ngẫu nhiên |

---

## 3. Cấu trúc project

```
PersonalGoalTracker/
├── app/
│   ├── build.gradle.kts            # Cấu hình module app, dependencies
│   ├── google-services.json        # (tự thêm, không commit) cấu hình Firebase
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/example/personalgoaltracker/
│       │   │   ├── MainActivity.kt          # Màn hình chào
│       │   │   ├── GmailAuthActivity.kt     # Đăng ký / đăng nhập Gmail (Firebase)
│       │   │   ├── LoginActivity.kt         # Tài khoản offline
│       │   │   ├── HomeActivity.kt          # Trang chủ
│       │   │   ├── GoalsActivity.kt         # Danh sách mục tiêu
│       │   │   ├── GoalDetailActivity.kt    # Chi tiết mục tiêu, task, nhật ký, số liệu
│       │   │   ├── DayActivity.kt           # Lịch ngày
│       │   │   ├── WeekDataActivity.kt      # Lịch tuần
│       │   │   ├── MonthActivity.kt         # Lịch tháng
│       │   │   ├── StatsActivity.kt         # Thống kê
│       │   │   ├── NoticeActivity.kt        # Trung tâm thông báo
│       │   │   ├── SettingsActivity.kt      # Cài đặt, sao lưu / khôi phục
│       │   │   ├── AiAssistantActivity.kt   # Chat với trợ lý AI
│       │   │   │
│       │   │   ├── PgtStore.kt              # Tầng dữ liệu SQLite (CRUD, backup/restore)
│       │   │   ├── PgtAccount.kt            # Quản lý tài khoản & phiên đăng nhập
│       │   │   ├── PgtCloudAuth.kt          # Bọc Firebase Authentication
│       │   │   ├── PgtMeasure.kt            # Tính tiến độ, rủi ro, ưu tiên
│       │   │   ├── PgtReminder.kt           # Nhắc nhở (AlarmManager + Notification)
│       │   │   ├── PgtForms.kt              # Hộp thoại nhập liệu dùng chung
│       │   │   ├── GeminiService.kt         # Gọi Gemini, xử lý model dự phòng
│       │   │   ├── AiContextBuilder.kt      # Tạo ngữ cảnh gửi cho AI
│       │   │   ├── AiPlanner.kt             # Kiểm tra & lưu đề xuất của AI
│       │   │   ├── AiModels.kt              # Kiểu dữ liệu cho AI
│       │   │   ├── RoadmapUi.kt             # Giao diện lập lộ trình AI
│       │   │   ├── RecoveryUi.kt            # Giao diện khôi phục tài khoản
│       │   │   ├── PgtApplication.kt        # Khởi tạo Firebase & App Check
│       │   │   ├── PgtNavigation.kt         # Thanh điều hướng dưới
│       │   │   ├── PgtVisual.kt             # Thành phần giao diện tạo bằng code
│       │   │   ├── PgtTextField.kt          # Ô nhập Material dùng chung
│       │   │   └── PgtUiActivity.kt         # Activity cơ sở
│       │   └── res/
│       │       ├── layout/      # Layout các màn hình
│       │       ├── drawable/    # Icon vector, nền, shape
│       │       ├── anim/        # Hiệu ứng chuyển màn hình
│       │       ├── color/       # Color state list
│       │       ├── menu/        # Menu thanh điều hướng
│       │       └── values/      # Màu, theme M3, style, cấu hình model AI (pgt_ai.xml)
│       ├── debug/   # App Check Debug provider
│       └── release/ # App Check Play Integrity
├── gradle/wrapper/
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradlew / gradlew.bat
├── BUILD_APK.bat / build-apk.ps1    # Script build APK nhanh trên Windows
└── README.md
```

---

## 4. Lưu trữ dữ liệu

Toàn bộ dữ liệu được lưu **cục bộ trên thiết bị**, nên ứng dụng dùng được khi không có mạng. Firebase chỉ dùng để xác thực tài khoản và gọi AI, không lưu dữ liệu mục tiêu lên cloud.

### 4.1. Cơ sở dữ liệu tài khoản: `pgt_accounts.db`

Bảng `accounts` (`id`, `username`, `name`, `salt`, `password_hash`, `iterations`, `recovery_hash`, `remote_email`).

- Tài khoản offline: mật khẩu được băm PBKDF2-HMAC-SHA256 với salt riêng, không lưu mật khẩu gốc.
- Tài khoản Gmail: liên kết với Firebase (Project ID + UID) thành một ID cục bộ. Mật khẩu và token Firebase không được lưu vào SQLite.

### 4.2. Cơ sở dữ liệu riêng cho từng tài khoản: `pgt_user_<id>.db`

Mỗi tài khoản có một file database riêng, nên dữ liệu giữa các tài khoản tách biệt hoàn toàn.

| Bảng | Nội dung | Ràng buộc |
|---|---|---|
| `goals` | Mục tiêu: tên, ngày tạo, hạn, nhóm, mô tả, đơn vị, chỉ tiêu | — |
| `tasks` | Công việc: tên, hạn, mức quan trọng, trạng thái | `goal_id` → `goals` (xóa theo mục tiêu) |
| `metrics` | Bản ghi số lượng theo ngày | `amount > 0`, `goal_id` → `goals` (xóa theo mục tiêu) |
| `journals` | Nhật ký theo ngày | `goal_id` → `goals` (xóa theo mục tiêu) |
| `events` | Lịch: ngày, phút bắt đầu/kết thúc, lặp tuần, cờ AI | `task_id`, `goal_id` → bỏ liên kết khi task/mục tiêu bị xóa |

- Thao tác lưu nhiều bản ghi (ví dụ lưu đề xuất của AI, khôi phục backup) chạy trong **transaction**. Nếu có lỗi thì hoàn tác toàn bộ.
- Xóa mục tiêu sẽ xóa luôn task, số liệu và nhật ký liên quan. Lịch vẫn được giữ, chỉ bỏ liên kết.

### 4.3. SharedPreferences

- `pgt_session`: phiên đăng nhập hiện tại.
- `pgt_settings_<id>`: cài đặt theo tài khoản (ví dụ bật/tắt nhắc nhở).

### 4.4. Sao lưu / khôi phục

Trong **Cài đặt**, có thể xuất toàn bộ dữ liệu của tài khoản (goals, tasks, events, journals, metrics) ra tệp JSON và nhập lại.

- Nhập JSON sẽ **thay thế** dữ liệu hiện tại của tài khoản.
- Tệp backup không chứa mật khẩu nhưng có dữ liệu cá nhân, nên cần giữ ở nơi an toàn.

### 4.5. Dữ liệu gửi cho AI

- AI chỉ nhận dữ liệu khi người dùng tích ô cho phép và xác nhận.
- Dữ liệu gửi đi gồm: mục tiêu/task chưa hoàn thành, tiến độ, rủi ro, ưu tiên, và khung giờ bận/rảnh.
- Không gửi: tài khoản, mật khẩu, token, nội dung nhật ký, tên hoạt động trong lịch.
- Lịch sử chat chỉ nằm trong bộ nhớ, mất khi đóng màn hình.

---

## 5. Hướng dẫn chạy

### 5.1. Yêu cầu

- Android Studio (bản mới, có sẵn JBR / JDK 17+)
- Android SDK Platform **35** (cài trong SDK Manager)
- Máy ảo Android 8.0 trở lên, hoặc điện thoại thật đã bật USB debugging

### 5.2. Cấu hình Firebase

Ứng dụng vẫn build và chạy được khi **chưa** có Firebase. Khi đó chỉ dùng được tài khoản offline; đăng nhập Gmail và AI sẽ báo chưa cấu hình.

1. Vào [Firebase Console](https://console.firebase.google.com/) và tạo project.
2. Thêm ứng dụng Android với package name **`com.example.personalgoaltracker.standalone`**.
3. Tải `google-services.json` về và đặt vào thư mục `app/`.
4. **Authentication** → Sign-in method → bật **Email/Password**.
5. **AI Logic** → Get started → chọn **Gemini Developer API**.
6. **App Check**, cho bản debug:
   - Chạy app và gửi thử một câu hỏi AI.
   - Mở Logcat, lọc `DebugAppCheckProvider`, rồi copy debug token.
   - Vào App Check → Apps → *Manage debug tokens* → thêm token đó.

Model AI cấu hình trong `app/src/main/res/values/pgt_ai.xml`, gồm một model chính và hai model dự phòng dùng khi hết quota.

### 5.3. Chạy bằng Android Studio

1. **File → Open** rồi chọn thư mục chứa `settings.gradle.kts`.
2. Chờ **Gradle Sync** hoàn tất.
3. Chọn máy ảo hoặc thiết bị, bấm **Run ▶** (`Shift + F10`).

### 5.4. Build bằng dòng lệnh

```bash
# Windows
gradlew.bat :app:assembleDebug

# macOS / Linux
./gradlew :app:assembleDebug
```

APK được tạo tại `app/build/outputs/apk/debug/app-debug.apk`. Cài lên máy bằng lệnh:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Trên Windows cũng có thể chạy **`BUILD_APK.bat`**. Script tự tìm JDK và Android SDK, build xong sẽ copy file `PersonalGoalTracker.apk` ra thư mục gốc.

### 5.5. Lưu ý

- Không commit `google-services.json`, debug token hay keystore lên Git (đã có trong `.gitignore`).
- Không phát hành APK debug. Bản release cần cấu hình Play Integrity cho App Check.
- Nhắc nhở dùng `AlarmManager` dạng inexact nên hệ điều hành có thể trì hoãn vài phút. Android 13+ cần cấp quyền thông báo.
- AI cần Internet và còn quota. Các chức năng khác hoạt động offline.
