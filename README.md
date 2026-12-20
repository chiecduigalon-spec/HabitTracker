# StreakApp (Android, Java, XML Layout, Activity, Material tùy chỉnh)

## Việc cần làm trước khi chạy: thêm ảnh

Chép các file ảnh của bạn vào `app/src/main/res/drawable/` với đúng tên sau
(tên resource Android chỉ cho phép chữ thường, số, dấu gạch dưới, không có dấu cách):

| File gốc            | Đổi thành         | Dùng ở                         |
|---------------------|-------------------|--------------------------------|
| Check Mark          | check_mark.png    | ô ngày đã điểm danh            |
| Check Mark_2        | check_mark_2.png  | ô ngày hôm nay (tích vàng)     |
| gau_trang_chu.png   | gau_trang_chu.png | gấu ở màn Streak               |
| gau_chuc_mung.png   | gau_chuc_mung.png | gấu ở màn chúc mừng            |
| huy_hieu_1..5       | huy_hieu_1..5.png | danh sách huy hiệu             |

## Cấu trúc
- `StreakActivity` + `activity_streak.xml` (+ `item_day`, `item_badge`, `item_challenge`)
- `CongratulationActivity` + `activity_congratulation.xml`
- Chuỗi tiếng Việt: `res/values/strings.xml`; màu: `colors.xml`; theme/nút: `themes.xml`

## Mở project
Android Studio: File > Open > chọn thư mục `StreakApp`, chờ Gradle sync (minSdk 26).
