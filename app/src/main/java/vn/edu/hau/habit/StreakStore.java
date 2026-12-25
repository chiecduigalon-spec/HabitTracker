package vn.edu.hau.habit;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.TreeSet;

/**
 * Dữ liệu màn Streak: ngày đã check-in, ngày bắt đầu dùng, tiến độ thử thách và huy hiệu đã mở.
 * File này độc lập, không cần lớp nào khác của dự án.
 *
 * Hiện lưu tạm bằng SharedPreferences vì chưa có CSDL.
 * TODO(DB): khi có CSDL / API, chỉ thay thân các hàm ở PHẦN 2 (load, save, checkInToday,
 *           addChallengeDay, unlock, clearAll). PHẦN 1 là hàm tính toán thuần, giữ nguyên.
 * TODO(DB): dữ liệu gắn với tài khoản đăng nhập: khi đổi tài khoản phải nạp lại theo userId.
 */
public final class StreakStore {

    public enum DayState {CHECKED, TODAY_OPEN, MISSED, BEFORE_START, FUTURE}

    // =====================================================================
    // PHẦN 1: HÀM TÍNH TOÁN THUẦN
    // =====================================================================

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

    /** "24/12/2026" từ số ngày. */
    public static String format(long day) {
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
        return d + "/" + m + "/" + y;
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
    // PHẦN 2: LƯU TRỮ (thay bằng DB về sau)
    // =====================================================================

    private static final String PREFS = "streak_store";
    private static final String KEY_DAYS = "days";
    private static final String KEY_START = "start_day";
    private static final String KEY_UNLOCKED = "unlocked";
    private static final String KEY_CHAL = "chal_"; // + khóa thử thách -> các ngày đã hoàn thành

    private static StreakStore instance;

    private final SharedPreferences prefs;
    private final Set<Long> days = new TreeSet<>();
    private final List<Integer> unlocked = new ArrayList<>();
    private long startDay;

    private StreakStore(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        load();
    }

    public static synchronized StreakStore get(Context context) {
        if (instance == null) {
            instance = new StreakStore(context);
        }
        return instance;
    }

    private static Set<Long> parseSet(String csv) {
        Set<Long> r = new TreeSet<>();
        for (String s : csv.split(",")) {
            if (!s.isEmpty()) {
                r.add(Long.parseLong(s));
            }
        }
        return r;
    }

    private static String join(Set<Long> set) {
        StringBuilder sb = new StringBuilder();
        for (long d : set) {
            sb.append(sb.length() == 0 ? "" : ",").append(d);
        }
        return sb.toString();
    }

    private void load() {
        days.clear();
        unlocked.clear();
        days.addAll(parseSet(prefs.getString(KEY_DAYS, "")));
        for (long v : parseSet(prefs.getString(KEY_UNLOCKED, ""))) {
            unlocked.add((int) v);
        }
        startDay = prefs.getLong(KEY_START, Long.MIN_VALUE);
        if (startDay == Long.MIN_VALUE) { // tài khoản mới: bắt đầu từ hôm nay, chuỗi = 0
            startDay = today();
            prefs.edit().putLong(KEY_START, startDay).commit();
        }
    }

    private void save() {
        StringBuilder u = new StringBuilder();
        for (int i : unlocked) {
            u.append(u.length() == 0 ? "" : ",").append(i);
        }
        prefs.edit().putString(KEY_DAYS, join(days)).putString(KEY_UNLOCKED, u.toString())
                .putLong(KEY_START, startDay).commit();
    }

    public synchronized Set<Long> getDays() {
        return new TreeSet<>(days);
    }

    public synchronized long getStartDay() {
        return startDay;
    }

    /** Check-in hôm nay. Trả về false nếu đã check-in rồi. */
    public synchronized boolean checkInToday(long today) {
        if (!canCheckIn(days, today, today)) {
            return false;
        }
        days.add(today);
        save();
        return true;
    }

    /**
     * Ghi nhận / bỏ ghi nhận việc hoàn thành thói quen trong một ngày, để tính chuỗi của thử thách.
     * Khóa: water, book, sleep, walk, meditate, workout. Màn thói quen gọi hàm này khi người dùng
     * hoàn thành (done = true) hoặc bỏ tick (done = false) thói quen hôm nay.
     * TODO(DB): thay bằng ghi/đọc bảng check-in thói quen trong CSDL.
     */
    public synchronized void setChallengeDay(String key, long day, boolean done) {
        Set<Long> s = parseSet(prefs.getString(KEY_CHAL + key, ""));
        boolean changed = done ? s.add(day) : s.remove(day);
        if (changed) {
            prefs.edit().putString(KEY_CHAL + key, join(s)).commit();
        }
    }

    /** Chuỗi hiện tại của thói quen = tiến độ thử thách (quên một ngày thì về 0, hôm nay chưa làm chưa đứt). */
    public synchronized int challengeStreak(String key, long today) {
        return currentStreak(parseSet(prefs.getString(KEY_CHAL + key, "")), today);
    }

    public synchronized boolean isUnlocked(int challengeIndex) {
        return unlocked.contains(challengeIndex);
    }

    /** Mở khóa huy hiệu. Trả về false nếu đã mở trước đó. */
    public synchronized boolean unlock(int challengeIndex) {
        if (unlocked.contains(challengeIndex)) {
            return false;
        }
        unlocked.add(challengeIndex);
        save();
        return true;
    }

    public synchronized List<Integer> getUnlockedIndexes() {
        return new ArrayList<>(unlocked);
    }

    /** Chỉ cho thử nghiệm: tạo chuỗi n ngày kết thúc hôm qua (và tiến độ thử thách nếu withChallenges). */
    public synchronized void loadDemo(long today, int n, boolean withChallenges, String[] keys) {
        clearAll(today);
        for (int i = 1; i <= n; i++) {
            days.add(today - i);
        }
        startDay = today - n - 2;
        if (withChallenges) {
            int[] cnt = {0, 6, 5, 3, 8, 2, 4};
            for (int k = 0; k < keys.length; k++) {
                if (keys[k] == null) {
                    continue;
                }
                Set<Long> s = new TreeSet<>();
                for (int i = 1; i <= cnt[k]; i++) {
                    s.add(today - i);
                }
                prefs.edit().putString(KEY_CHAL + keys[k], join(s)).commit();
            }
        }
        save();
    }

    /** Xóa sạch: như tài khoản mới, chuỗi về 0. */
    public synchronized void clearAll(long today) {
        days.clear();
        unlocked.clear();
        startDay = today;
        prefs.edit().clear().commit();
        prefs.edit().putLong(KEY_START, today).commit();
    }

    // ---------------------------------------------------------------------
    // Dùng cho màn Thống kê
    // ---------------------------------------------------------------------

    /**
     * Các ngày đã hoàn thành của một thói quen. Khóa "checkin" = check-in hằng ngày ở màn Streak;
     * water / book / walk / sleep = thói quen ở màn Thói quen.
     * TODO(DB): thay bằng truy vấn bảng check-in trong CSDL.
     */
    public synchronized Set<Long> getHabitDays(String key) {
        if ("checkin".equals(key)) {
            return new TreeSet<>(days);
        }
        return parseSet(prefs.getString(KEY_CHAL + key, ""));
    }

    /** Tổng số bản ghi (để biết đã có dữ liệu để thống kê hay chưa). */
    public synchronized int totalRecords(String[] keys) {
        int n = 0;
        for (String k : keys) {
            n += getHabitDays(k).size();
        }
        return n;
    }

    /** Chỉ cho thử nghiệm: nạp dữ liệu mẫu 40 ngày cho tất cả thói quen (ngẫu nhiên cố định). */
    public synchronized void loadDemoStats(long today, String[] keys) {
        clearAll(today);
        java.util.Random rnd = new java.util.Random(7);
        double[] chance = {0.85, 0.75, 0.6, 0.55, 0.7};
        int[] sure = {6, 3, 0, 2, 4}; // vài ngày gần nhất chắc chắn đã làm để có chuỗi
        startDay = today - 40;
        for (int k = 0; k < keys.length; k++) {
            Set<Long> s = new TreeSet<>();
            for (long d = today - 40; d < today; d++) {
                if (d >= today - sure[k % sure.length] || rnd.nextDouble() < chance[k % chance.length]) {
                    s.add(d);
                }
            }
            if ("checkin".equals(keys[k])) {
                days.addAll(s);
            } else {
                prefs.edit().putString(KEY_CHAL + keys[k], join(s)).commit();
            }
        }
        save();
    }
}