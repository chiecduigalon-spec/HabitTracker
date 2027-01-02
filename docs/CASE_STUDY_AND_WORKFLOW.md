# Case study và workflow giao tiếp của KaPiPii

## 1. Mục đích

Tài liệu mô tả một hành trình sử dụng điển hình và cách các màn hình Android, lớp xử lý nghiệp vụ, SQLite, Health Connect, Gemini và hệ thống thông báo phối hợp. Phạm vi dựa trên mã trong `app/src/main`; đây là ứng dụng Android viết bằng Java/XML, có một cầu nối Kotlin cho Health Connect.

## 2. Case study: xây dựng thói quen trong một ngày

**Người dùng:** Linh muốn uống đủ nước, đọc sách 20 phút, đi bộ và ghi lại tâm trạng. Linh cũng muốn AI giúp điều chỉnh mục tiêu và nhận nhắc vào giờ đã chọn.

1. Linh đăng ký hoặc đăng nhập. `DangkiActivity`/`DangnhapActivity` gọi `DatabaseHelper`; thông tin tài khoản và thông tin xác thực được lưu trong SQLite. Khi đăng nhập thành công, `DatabaseHelper.saveSession()` ghi `user_id`, email và tên vào `SharedPreferences` `auth_session`.
2. Linh mở tab Thói quen. `MainHabitActivity` dùng `user_id` để tạo/đọc các thói quen lõi uống nước, đọc sách và đi bộ trong `habits`; tiến độ từng ngày được ghi vào `harbitLog`.
3. Linh chạm **Uống nước** hoặc chạy đồng hồ đọc sách. Activity cập nhật giao diện, lưu tiến độ ngày vào SQLite và một số trạng thái UI vào `SharedPreferences`. Khi mở lại màn hình, dữ liệu được nạp theo ngày hiện tại.
4. Linh cấp quyền đọc bước chân. `MainHabitActivity` mở luồng xin quyền qua `HealthConnectSteps`; lớp Kotlin đọc tổng bước hôm nay từ Health Connect rồi callback kết quả về Java. Java cập nhật tiến độ và lưu bản ghi ngày vào `harbitLog`.
5. Linh tạo một thói quen tùy chỉnh và nhắc giờ. `CreateHabitActivity` ghi habit/reminder; `ReminderScheduler` đăng ký báo thức qua `AlarmManager`. Đến giờ, Android gọi `HabitReminderReceiver`, lớp này kiểm tra cài đặt và trạng thái reminder rồi gửi notification.
6. Linh ghi nhật ký và mood. `JournalActivity` ghi bài vào `journals`, mood vào `moods`; các màn hình lịch sử truy vấn lại SQLite theo người dùng/ngày.
7. Linh yêu cầu AI đề xuất mục tiêu. `MainAiActivity` mở `AiChatActivity`; chat gửi prompt tới Gemini bằng API key do `GeminiKeyStore` quản lý. Tin nhắn có thể được lưu vào `chatSessions`/`chatMessages`. Nếu AI đưa kế hoạch, app trình bày bản nháp; chỉ sau khi Linh xác nhận, app cập nhật mục tiêu habit đã có trong SQLite.
8. Tab Thống kê/Streak và Account đọc lại dữ liệu đã lưu để hiển thị streak, tỉ lệ hoàn thành và thông tin tài khoản.

## 3. Sơ đồ thành phần

```mermaid
flowchart TD
    U[Người dùng] --> UI[Android Activities + XML layouts]
    UI --> NAV[NavHelper / Intents]
    UI --> DBH[DatabaseHelper]
    DBH --> DB[(SQLite habit.db)]
    UI --> PREF[(SharedPreferences)]
    MH[MainHabitActivity] --> HC[HealthConnectSteps Kotlin]
    HC --> HCP[Health Connect provider]
    HCP -. nguồn dữ liệu có thể gồm Samsung Health .-> HC
    MH --> RS[ReminderScheduler]
    RS --> AM[Android AlarmManager]
    AM --> RR[HabitReminderReceiver]
    RR --> NOTI[Android Notification]
    AI[AiChatActivity] --> GEM[Gemini API]
    AI --> DBH
    MA[MainAiActivity] --> AI
    DB --> REPORT[StatisticsActivity / StreakActivity / AccountActivity]
```

## 4. Workflow theo chức năng

### 4.1 Đăng ký và đăng nhập

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant Screen as DangkiActivity / DangnhapActivity
    participant Helper as DatabaseHelper
    participant SQLite as SQLite
    participant Session as SharedPreferences auth_session
    User->>Screen: Nhập email hoặc số điện thoại + mật khẩu
    Screen->>Helper: registerAccount() / authenticate()
    Helper->>SQLite: Đọc/ghi users và user_credentials
    SQLite-->>Helper: Kết quả xác thực
    Helper-->>Screen: AuthResult
    Screen->>Helper: saveSession() khi thành công
    Helper->>Session: Lưu user_id, email, display_name
    Screen->>User: Mở MainActivity
```

Mật khẩu được băm cùng salt trước khi lưu; SQLite là nguồn dữ liệu tài khoản trên thiết bị. `auth_session` chỉ giữ session đăng nhập hiện tại để Activity biết tài khoản nào đang dùng.

### 4.2 Điều hướng màn hình

Các Activity gắn sự kiện lên view bằng `NavHelper.bind()` hoặc `Intent` trực tiếp. Navigation bar nối các màn hình chính: `MainActivity`, `MainHabitActivity`, `StatisticsActivity`, `MainAiActivity` và `AccountActivity`. Nút Back của Android xử lý bằng stack Activity; đăng xuất xóa session và mở màn đăng nhập với task mới.

### 4.3 Habit và tiến độ theo ngày

```mermaid
sequenceDiagram
    participant UI as MainHabitActivity
    participant DB as DatabaseHelper
    participant SQL as SQLite
    UI->>DB: ensureCoreHabit(userId, key, goal, unit)
    DB->>SQL: SELECT/INSERT habits
    UI->>DB: getDailyHabitValue(habitId, date)
    DB->>SQL: SELECT harbitLog theo habit_id + local_date
    SQL-->>UI: Tiến độ ngày
    UI->>DB: saveDailyHabitValue(habitId, date, value)
    DB->>SQL: INSERT/replace harbitLog
```

`habits` giữ định nghĩa/mục tiêu; `harbitLog` giữ giá trị theo ngày. Các mục tiêu lõi dùng ID ổn định theo user/key để cập nhật mục tiêu thay vì tạo bản sao. Thói quen tùy chỉnh dùng CRUD của `DatabaseHelper`; lưu trữ đổi trạng thái thành `archived` để có thể khôi phục.

### 4.4 Đồng bộ bước chân

1. `MainHabitActivity` kiểm tra Health Connect khả dụng và xin quyền đọc `StepsRecord`.
2. `HealthConnectSteps.readToday()` truy vấn aggregate trong khoảng từ đầu ngày tới đầu ngày tiếp theo theo múi giờ thiết bị.
3. Callback trả tổng bước cho `MainHabitActivity`.
4. Giao diện và `harbitLog` cập nhật; màn hình cũng đồng bộ lại khi resume và định kỳ khi đang mở.

KaPiPii đọc dữ liệu từ **Health Connect**, không gọi API Samsung Health trực tiếp. Samsung Health cần ghi dữ liệu bước chân vào Health Connect thì KaPiPii mới đọc được.

### 4.5 Nhắc nhở

`CreateHabitActivity`/`MainHabitActivity` lưu giờ, ngày lặp và trạng thái vào bảng `reminder`. `ReminderScheduler` đặt báo thức Android. Khi máy khởi động, receiver có thể khôi phục báo thức từ SQLite. `HabitReminderReceiver` lọc ngày trong tuần, quyền notification và công tắc nhắc nhở theo user trước khi hiện thông báo.

### 4.6 Nhật ký và cảm xúc

`JournalActivity` nhận `user_id` từ session, lưu nội dung theo `entry_date` vào `journals`; nếu chọn mood, lưu mã mood vào `moods`. `MoodHistoryActivity` và các phần lịch sử đọc lại các bảng này. Một số màn hình có thể giữ cache/UI state trong `SharedPreferences`, nhưng dữ liệu chính là SQLite.

### 4.7 AI và áp dụng kế hoạch

```mermaid
sequenceDiagram
    actor User as Người dùng
    participant Home as MainAiActivity
    participant Chat as AiChatActivity
    participant Key as GeminiKeyStore
    participant Gemini as Gemini API
    participant DB as DatabaseHelper / SQLite
    User->>Home: Nhập mục tiêu cần tư vấn
    Home->>Chat: Intent kèm prompt ban đầu
    Chat->>Key: Đọc API key đã lưu
    Chat->>Gemini: Gửi prompt + ngữ cảnh chat
    Gemini-->>Chat: Phản hồi + kế hoạch cấu trúc nếu có
    Chat->>DB: Lưu session/message nếu bật lưu lịch sử
    Chat-->>User: Hiển thị phản hồi và bản nháp
    User->>Chat: Xác nhận áp dụng kế hoạch
    Chat->>DB: Cập nhật goal_value của habit phù hợp
    DB-->>Chat: Kết quả cập nhật
```

AI chỉ đề xuất; app cần thao tác xác nhận của người dùng trước khi cập nhật mục tiêu. Khi tắt lưu lịch sử, chat mới giữ transcript trong bộ nhớ của Activity và không ghi các message mới vào SQLite. Gemini là dịch vụ ngoài; nội dung prompt được gửi qua mạng tới Google.

## 5. Bảng trách nhiệm

| Thành phần | Vai trò | Giao tiếp với |
|---|---|---|
| Activities (`MainHabitActivity`, `JournalActivity`, `AccountActivity`...) | Nhận thao tác, hiển thị dữ liệu, điều phối luồng | `DatabaseHelper`, `Intent`, service Android |
| XML layouts | Cấu trúc và ID view | Activity qua `setContentView()` / `findViewById()` |
| `DatabaseHelper` | CRUD, auth, truy vấn tổng hợp | SQLite `habit.db` |
| `SharedPreferences` | Session, cài đặt theo user, một số cache ngày | Activities / receiver |
| `HealthConnectSteps.kt` | Xin quyền và đọc bước chân | Health Connect, callback về Java |
| `ReminderScheduler` | Đặt/hủy/khôi phục báo thức | `AlarmManager`, `HabitReminderReceiver` |
| `HabitReminderReceiver` | Nhận báo thức và hiển thị thông báo | SQLite, preferences, NotificationManager |
| `GeminiKeyStore` + `AiChatActivity` | Lưu/đọc API key và chat | Gemini API, SQLite chat tables |
| `StatisticsActivity`, `StreakActivity`, `AccountActivity` | Đọc dữ liệu để dựng tổng quan | `DatabaseHelper` và một số preferences |

## 6. Các bảng dữ liệu chính

| Bảng | Chứa dữ liệu | Liên kết |
|---|---|---|
| `users` | Hồ sơ và trạng thái user | Gốc các bảng thuộc user |
| `user_credentials` | Salt và hash mật khẩu | `users.user_id` |
| `habits` | Mục tiêu, lịch, trạng thái thói quen | `users.user_id` |
| `harbitLog` | Giá trị/check-in theo ngày | `habits.habit_id` |
| `reminder` | Giờ và lịch nhắc | `habits.habit_id` |
| `journals` | Tiêu đề, nội dung, ngày nhật ký | `users.user_id` |
| `moods` | Mã mood, cường độ, thời gian | `users.user_id` |
| `chatSessions`, `chatMessages` | Hội thoại AI và nội dung tin nhắn | user → session → messages |

## 7. Phân biệt trạng thái hiện có và điểm cần lưu ý

- **Đã có trong code:** đăng nhập/đăng ký local, lưu habit/progress/journal/mood/chat bằng SQLite, navigation Activity, nhắc giờ Android, đọc bước từ Health Connect, và cập nhật mục tiêu habit sau xác nhận AI.
- **Lưu cục bộ:** tài khoản và nội dung chính nằm trong SQLite của app trên từng thiết bị. Hiện không có backend/cloud database để tự đồng bộ dữ liệu người dùng giữa nhiều máy.
- **Tích hợp ngoài:** Gemini cần API key và mạng; Health Connect cần quyền, dữ liệu nguồn phải được ghi vào Health Connect; notification cần quyền Android tương ứng.
- **Timezone:** Account lưu múi giờ hồ sơ trong `users.timezone`; việc này không đổi timezone hệ thống Android.
- **Xóa tài khoản:** hàng UI hiện thông báo chức năng chưa bật; app chưa thực hiện thao tác xóa tài khoản/dữ liệu từ trang Account.

## 8. Cách đọc luồng khi phát triển

Khi thêm một chức năng, lần theo bốn điểm: **view ID trong XML → listener trong Activity → phương thức nghiệp vụ trong `DatabaseHelper`/integration helper → bảng SQLite hoặc API đích**. Khi cập nhật dữ liệu, kiểm tra thêm màn hình nào cần nạp lại trong `onResume()` để tránh UI hiển thị cache cũ.
