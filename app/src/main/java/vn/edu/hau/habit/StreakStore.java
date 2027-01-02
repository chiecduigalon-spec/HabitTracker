package vn.edu.hau.habit;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeMap;
import java.util.TreeSet;

public final class StreakStore {

    public enum DayState {CHECKED, TODAY_OPEN, MISSED, BEFORE_START, FUTURE}

    /** Số ngày kể từ 1/1/1970 theo giờ địa phương của máy. */
    public static long today() {
        long ms = System.currentTimeMillis();
        return Math.floorDiv(ms + TimeZone.getDefault().getOffset(ms), 86400000L);
    }

    /** 0 = Thứ 2 ... 6 = Chủ nhật. (Ngày 0 là Thứ 5.) */
    public static int weekday(long day) {
        return (int) Math.floorMod(day + 3, 7L);
    }

    public static long mondayOf(long day) {
        return day - weekday(day);
    }

    private static final String[] WD = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

    public static String weekdayLabel(long day) {
        return WD[weekday(day)];
    }

    /** {năm, tháng, ngày} từ số ngày kể từ 1/1/1970. */
    private static long[] civil(long day) {
        long z = day + 719468;
        long era = Math.floorDiv(z, 146097L);
        long doe = z - era * 146097;
        long yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365;
        long y = yoe + era * 400;
        long doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
        long mp = (5 * doy + 2) / 153;
        long d = doy - (153 * mp + 2) / 5 + 1;
        long m = mp < 10 ? mp + 3 : mp - 9;
        if (m <= 2) {
            y++;
        }
        return new long[]{y, m, d};
    }

    /** "24/12/2026" từ số ngày. */
    public static String format(long day) {
        long[] c = civil(day);
        return c[2] + "/" + c[1] + "/" + c[0];
    }

    /** "2026-12-24" (dạng lưu trong CSDL) từ số ngày. */
    public static String toIso(long day) {
        long[] c = civil(day);
        return String.format(java.util.Locale.US, "%04d-%02d-%02d", c[0], c[1], c[2]);
    }

    /** Số ngày từ chuỗi "yyyy-MM-dd" (lấy 10 ký tự đầu, nên "yyyy-MM-dd HH:mm:ss" cũng được). */
    public static long fromIso(String s) {
        long y = Long.parseLong(s.substring(0, 4));
        long m = Long.parseLong(s.substring(5, 7));
        long d = Long.parseLong(s.substring(8, 10));
        if (m <= 2) {
            y--;
        }
        long era = Math.floorDiv(y, 400L);
        long yoe = y - era * 400;
        long doy = (153 * (m + (m > 2 ? -3 : 9)) + 2) / 5 + d - 1;
        long doe = yoe * 365 + yoe / 4 - yoe / 100 + doy;
        return era * 146097 + doe - 719468;
    }

    /**
     * Streak hiện tại: số ngày check-in liên tiếp tính lùi từ hôm nay.
     * Hôm nay chưa check-in thì tính từ hôm qua (chưa hết ngày nên chưa đứt chuỗi).
     * Quên một ngày thì chuỗi về 0. Tài khoản mới = 0.
     */
    public static int currentStreak(Set<Long> days, long today) {
        long d = days.contains(today) ? today : today - 1;
        int n = 0;
        while (days.contains(d)) {
            n++;
            d--;
        }
        return n;
    }

    public static int bestStreak(Set<Long> days) {
        int best = 0;
        int run = 0;
        long prev = Long.MIN_VALUE;
        for (long d : new TreeSet<>(days)) {
            run = (d == prev + 1) ? run + 1 : 1;
            best = Math.max(best, run);
            prev = d;
        }
        return best;
    }

    /** Ngày đó có nằm trong lịch lặp của thói quen không (bit 0 = T2 ... bit 6 = CN; mask 0 = mọi ngày). */
    public static boolean isDue(int mask, long day) {
        return mask == 0 || (mask & (1 << weekday(day))) != 0;
    }

    /**
     * Chuỗi hiện tại của thói quen tự tạo: số ngày ĐẾN HẠN liên tiếp đã hoàn thành, tính lùi từ hôm nay.
     * Ngày không nằm trong lịch lặp thì bỏ qua (không làm đứt chuỗi). Hôm nay đến hạn mà chưa làm thì tính từ
     * ngày đến hạn trước đó (chưa hết ngày nên chưa đứt chuỗi).
     */
    public static int dueStreak(Set<Long> done, long today, int mask) {
        long d = today;
        if (isDue(mask, d) && !done.contains(d)) {
            d--;
        }
        int n = 0;
        for (int guard = 0; guard < 3660; guard++, d--) {
            if (!isDue(mask, d)) {
                continue;
            }
            if (!done.contains(d)) {
                break;
            }
            n++;
        }
        return n;
    }

    /** Chuỗi dài nhất của thói quen tự tạo (chỉ tính ngày đến hạn). */
    public static int bestDueStreak(Set<Long> done, int mask) {
        if (done.isEmpty()) {
            return 0;
        }
        TreeSet<Long> sorted = new TreeSet<>(done);
        int best = 0;
        int run = 0;
        for (long d = sorted.first(); d <= sorted.last(); d++) {
            if (!isDue(mask, d)) {
                continue;
            }
            run = sorted.contains(d) ? run + 1 : 0;
            best = Math.max(best, run);
        }
        return best;
    }

    /** Chỉ check-in đúng ngày hôm nay và chỉ một lần trong ngày. */
    public static boolean canCheckIn(Set<Long> days, long day, long today) {
        return day == today && !days.contains(day);
    }

    public static DayState dayState(Set<Long> days, long day, long today, long startDay) {
        if (days.contains(day)) {
            return DayState.CHECKED;
        }
        if (day > today) {
            return DayState.FUTURE;
        }
        if (day == today) {
            return DayState.TODAY_OPEN;
        }
        return day >= startDay ? DayState.MISSED : DayState.BEFORE_START;
    }

    // =====================================================================
    // PHẦN 2: TRUY CẬP DỮ LIỆU (CSDL SQLite của dự án)
    // =====================================================================

    // Từ khóa (không dấu) để gán thói quen tự tạo vào nhóm có sẵn. Thứ tự = thứ tự ưu tiên.
    private static final String[] GROUPS = {"water", "book", "walk", "sleep"};
    private static final String[][] WORDS = {
            {"nuoc", "water", "hydrate"},
            {"sach", "doc", "book", "reading"},
            {"di bo", "walk", "buoc", "step"},
            {"ngu", "sleep"}};

    private static StreakStore instance;

    private final Context app;
    private final DatabaseHelper helper;

    private StreakStore(Context context) {
        app = context.getApplicationContext();
        helper = new DatabaseHelper(app);
    }

    public static synchronized StreakStore get(Context context) {
        if (instance == null) {
            instance = new StreakStore(context);
        }
        return instance;
    }

    /** Người dùng đang đăng nhập (null nếu chưa đăng nhập). Đọc lại mỗi lần để đổi tài khoản là đổi dữ liệu. */
    private String userId() {
        return app.getSharedPreferences("auth_session", Context.MODE_PRIVATE).getString("user_id", null);
    }

    public boolean hasUser() {
        return userId() != null;
    }

    // ---------------------------------------------------------------- check-in hằng ngày

    private SharedPreferences prefs() {
        return app.getSharedPreferences("streak_store", Context.MODE_PRIVATE);
    }

    private static Set<Long> parseSet(String csv) {
        Set<Long> r = new TreeSet<>();
        if (csv != null) {
            for (String x : csv.split(",")) {
                if (!x.isEmpty()) {
                    try {
                        r.add(Long.parseLong(x));
                    } catch (NumberFormatException ignored) {
                        // bỏ qua giá trị hỏng
                    }
                }
            }
        }
        return r;
    }

    /** Các ngày đã check-in ở màn Streak (của người dùng đang đăng nhập). TODO(DB) */
    public synchronized Set<Long> getDays() {
        String uid = userId();
        return uid == null ? new TreeSet<Long>() : parseSet(prefs().getString("days_" + uid, ""));
    }

    /** Ngày bắt đầu dùng = ngày tạo tài khoản (users.created_at, chỉ đọc). */
    public synchronized long getStartDay() {
        String uid = userId();
        if (uid != null) {
            try (Cursor c = helper.getReadableDatabase().rawQuery(
                    "SELECT created_at FROM " + DatabaseHelper.TABLE_USER + " WHERE user_id=?",
                    new String[]{uid})) {
                if (c.moveToFirst() && c.getString(0) != null) {
                    return fromIso(c.getString(0));
                }
            } catch (RuntimeException ignored) {
                // dùng mặc định bên dưới
            }
        }
        return today();
    }

    /** Check-in hôm nay. Trả về false nếu đã check-in rồi hoặc chưa đăng nhập. TODO(DB) */
    public synchronized boolean checkInToday(long today) {
        String uid = userId();
        Set<Long> days = getDays();
        if (uid == null || !canCheckIn(days, today, today)) {
            return false;
        }
        days.add(today);
        saveSet("days_" + uid, days);
        return true;
    }

    private void saveSet(String key, Set<Long> set) {
        StringBuilder sb = new StringBuilder();
        for (long d : set) {
            sb.append(sb.length() == 0 ? "" : ",").append(d);
        }
        prefs().edit().putString(key, sb.toString()).commit();
    }

    // ---------------------------------------------------------------- huy hiệu

    public synchronized boolean isUnlocked(int badgeIndex) {
        return getUnlockedIndexes().contains(badgeIndex);
    }

    /** Mở khóa huy hiệu. Trả về false nếu đã mở trước đó (hoặc chưa đăng nhập). TODO(DB) */
    public synchronized boolean unlock(int badgeIndex) {
        String uid = userId();
        if (uid == null || isUnlocked(badgeIndex)) {
            return false;
        }
        String cur = prefs().getString("badges_" + uid, "");
        prefs().edit().putString("badges_" + uid, cur.isEmpty() ? String.valueOf(badgeIndex) : cur + "," + badgeIndex).commit();
        return true;
    }

    /** Huy hiệu đã mở theo thứ tự mở. */
    public synchronized List<Integer> getUnlockedIndexes() {
        List<Integer> r = new ArrayList<>();
        String uid = userId();
        if (uid == null) {
            return r;
        }
        for (String x : prefs().getString("badges_" + uid, "").split(",")) {
            if (!x.isEmpty()) {
                try {
                    r.add(Integer.parseInt(x));
                } catch (NumberFormatException ignored) {
                    // bỏ qua
                }
            }
        }
        return r;
    }

    // ---------------------------------------------------------------- thói quen (cho thử thách và thống kê)

    /**
     * Các ngày đã hoàn thành của một nhóm thói quen. Khóa: "checkin" (check-in hằng ngày ở màn Streak),
     * water / book / walk / sleep.
     * Gồm: tiến độ ở màn Thói quen (nước, đọc sách, đi bộ, đi ngủ) + check-in của các thói quen tự tạo
     * có tên thuộc nhóm đó (ví dụ "Uống nước", "Đọc sách", "Đi bộ", "Ngủ sớm").
     */
    public synchronized Set<Long> getHabitDays(String key) {
        if ("checkin".equals(key)) {
            return getDays();
        }
        if (key.startsWith(CUSTOM_PREFIX)) {
            return customDays(key.substring(CUSTOM_PREFIX.length()));
        }
        Set<Long> r = builtinDays(key);
        String uid = userId();
        if (uid != null) {
            for (DatabaseHelper.HabitRow h : helper.getHabitsForUser(uid)) {
                if (key.equals(groupOf(h.title))) {
                    for (String d : helper.getCheckInDates(uid, h.id)) {
                        try {
                            r.add(fromIso(d));
                        } catch (RuntimeException ignored) {
                            // bỏ qua ngày sai định dạng
                        }
                    }
                }
            }
        }
        return r;
    }

    /** Chuỗi hiện tại của một nhóm thói quen = tiến độ thử thách (quên một ngày thì về 0). */
    public synchronized int challengeStreak(String key, long today) {
        if (key.startsWith(CUSTOM_PREFIX)) {
            return dueStreak(getHabitDays(key), today, customMask(key));
        }
        return currentStreak(getHabitDays(key), today);
    }

    // ---------------------------------------------------------------- thói quen tự tạo (màn "Tạo thói quen")

    /** Khóa của thói quen tự tạo trong StreakStore: "h:" + habit_id. */
    public static final String CUSTOM_PREFIX = "h:";

    /** Thói quen tự tạo ở màn Thói quen mà không thuộc nhóm nước / sách / đi bộ / ngủ. */
    public static final class CustomHabit {
        public final String key;
        public final String title;
        public final int mask;

        CustomHabit(String id, String title, int mask) {
            this.key = CUSTOM_PREFIX + id;
            this.title = title;
            this.mask = mask;
        }

        /** Chỉ số huy hiệu ổn định cho thói quen này (từ 100 trở lên, không đụng huy hiệu có sẵn). */
        public int badgeIndex() {
            return 100 + (key.hashCode() & 0xFFFF);
        }
    }

    /**
     * Các thói quen người dùng đã tạo (đang hoạt động) mà tên không khớp nhóm có sẵn. Tạo thêm ở màn Thói quen
     * thì lần mở màn Streak / Thống kê tiếp theo sẽ tự có thêm thử thách / chip tương ứng.
     */
    public synchronized List<CustomHabit> getCustomHabits() {
        List<CustomHabit> r = new ArrayList<>();
        String uid = userId();
        if (uid == null) {
            return r;
        }
        try {
            for (DatabaseHelper.HabitRow h : helper.getHabitsForUser(uid)) {
                if ("active".equals(h.status) && groupOf(h.title) == null) {
                    r.add(new CustomHabit(h.id, h.title, h.weekdaysMask));
                }
            }
        } catch (RuntimeException ignored) {
            // CSDL chưa sẵn sàng: coi như chưa có thói quen tự tạo
        }
        return r;
    }

    private int customMask(String key) {
        for (CustomHabit h : getCustomHabits()) {
            if (h.key.equals(key)) {
                return h.mask;
            }
        }
        return 0;
    }

    private Set<Long> customDays(String habitId) {
        Set<Long> r = new TreeSet<>();
        String uid = userId();
        if (uid != null) {
            for (String d : helper.getCheckInDates(uid, habitId)) {
                try {
                    r.add(fromIso(d));
                } catch (RuntimeException ignored) {
                    // bỏ qua ngày sai định dạng
                }
            }
        }
        return r;
    }

    /** Mục tiêu ngày của thói quen có sẵn (ml nước, phút đọc sách, bước chân; ngủ = 1). Lấy từ mục tiêu người dùng đã đặt. */
    public synchronized long getHabitGoal(String key) {
        String uid = userId();
        String suffix = uid == null ? "guest" : uid;
        SharedPreferences goals = app.getSharedPreferences("habit_goals", Context.MODE_PRIVATE);
        switch (key) {
            case "water":
                return goals.getInt(suffix + "_water_goal", 2000);
            case "book":
                return goals.getInt(suffix + "_reading_goal", 20);
            case "walk":
                return goals.getInt(suffix + "_walking_goal", 6000);
            default:
                return 1;
        }
    }

    /**
     * Số liệu thật từng ngày do màn Thói quen lưu: nước (ml), đọc sách (phút), đi bộ (bước), ngủ (1 = đã đặt giờ).
     * Chỉ gồm ngày có số liệu > 0, kể cả khi chưa đạt mục tiêu.
     */
    public synchronized Map<Long, Long> getHabitAmounts(String key) {
        Map<Long, Long> r = new TreeMap<>();
        String tail;
        long div = 1;
        switch (key) {
            case "water":
                tail = "_water";
                break;
            case "book":
                tail = "_reading_ms";
                div = 60_000L;
                break;
            case "walk":
                tail = "_steps";
                break;
            case "sleep":
                tail = "_sleep";
                break;
            default:
                return r; // khóa khác: không có số liệu
        }
        SharedPreferences prog = app.getSharedPreferences("habit_daily_progress", Context.MODE_PRIVATE);
        for (Map.Entry<String, ?> e : prog.getAll().entrySet()) {
            String k = e.getKey();
            if (!k.endsWith(tail) || k.length() != 10 + tail.length()) {
                continue;
            }
            Object v = e.getValue();
            long val = v instanceof Number ? ((Number) v).longValue()
                    : (v instanceof Boolean && (Boolean) v ? 1 : 0);
            val = val / div;
            if (val > 0) {
                try {
                    r.put(fromIso(k), val);
                } catch (RuntimeException ignored) {
                    // bỏ qua khóa sai định dạng
                }
            }
        }
        return r;
    }

    /** Các ngày đạt mục tiêu ngày của thói quen có sẵn (nước, đọc sách, đi bộ, ngủ). */
    private Set<Long> builtinDays(String key) {
        Set<Long> r = new TreeSet<>();
        long goal = getHabitGoal(key);
        for (Map.Entry<Long, Long> e : getHabitAmounts(key).entrySet()) {
            if (e.getValue() >= goal) {
                r.add(e.getKey());
            }
        }
        if ("sleep".equals(key) && hasBedtime()) {
            // Màn Thói quen chưa ghi "đã đi ngủ" theo từng ngày. Khi người dùng đã đặt giờ đi ngủ,
            // ngày nào có mở app (check-in tự động) thì tính là ngày đi ngủ đúng nhịp.
            r.addAll(getDays());
        }
        return r;
    }

    /** Người dùng đã đặt giờ nhắc đi ngủ ở màn Thói quen chưa. */
    private boolean hasBedtime() {
        String uid = userId();
        return app.getSharedPreferences("habit_goals", Context.MODE_PRIVATE)
                .contains((uid == null ? "guest" : uid) + "_sleep_hour");
    }

    /** Gán tên thói quen vào nhóm có sẵn theo từ khóa (không phân biệt dấu / hoa thường). Không khớp = null. */
    static String groupOf(String title) {
        if (title == null) {
            return null;
        }
        String n = Normalizer.normalize(title, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replace('đ', 'd').replace('Đ', 'D')
                .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]+", " ").trim();
        n = " " + n + " ";
        for (int g = 0; g < GROUPS.length; g++) {
            for (String w : WORDS[g]) {
                if (n.contains(" " + w + " ")) {
                    return GROUPS[g];
                }
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- chỉ để thử nghiệm

    /** Chỉ cho thử nghiệm: tạo chuỗi n ngày check-in kết thúc hôm qua (xóa check-in và huy hiệu cũ trước). */
    public synchronized void loadDemo(long today, int n) {
        clearAll();
        String uid = userId();
        if (uid == null) {
            return;
        }
        Set<Long> days = new TreeSet<>();
        for (int i = 1; i <= n; i++) {
            days.add(today - i);
        }
        saveSet("days_" + uid, days);
    }

    /** Xóa check-in hằng ngày và huy hiệu của người dùng hiện tại (không đụng vào thói quen). */
    public synchronized void clearAll() {
        String uid = userId();
        if (uid != null) {
            prefs().edit().remove("days_" + uid).remove("badges_" + uid).commit();
        }
    }
}