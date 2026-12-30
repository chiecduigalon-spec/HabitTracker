package vn.edu.hau.habit;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Màn Thống kê. Số liệu thật, tính theo ngày giờ hiện tại của máy:
 *  - "Tất cả": tỉ lệ hoàn thành mỗi ngày = số thói quen đã làm / số thói quen được theo dõi
 *    (check-in hằng ngày ở màn Streak + các thói quen ở màn Thói quen).
 *  - Từng thói quen: tỉ lệ ngày hoàn thành, chuỗi hiện tại, biểu đồ theo ngày/tuần, lịch sử.
 *  - Tuần = Thứ 2 đến Chủ nhật của tuần chứa hôm nay. Tháng = tháng dương lịch hiện tại.
 *  - Chỉ cần có ít nhất 1 ngày dữ liệu là có thống kê. Chưa có dữ liệu thì hiện thông báo hướng dẫn.
 *  - Ngày tương lai và ngày trước khi bắt đầu dùng ứng dụng không tính vào tỉ lệ.
 *
 * Nguồn dữ liệu: StreakStore (lưu tạm trong máy vì chưa có CSDL).
 * TODO(DB): khi có CSDL chính thức, chỉ cần sửa hàm loadData() (đọc từ bảng check-in thói quen)
 *           và dev menu; các hàm tính toán và vẽ bên dưới giữ nguyên.
 * TODO(DB): "Tập luyện" và "Thiền" chưa có nguồn ghi nhận, sẽ tự có số liệu khi màn Thói quen
 *           ghi qua StreakStore.setChallengeDay("workout" / "meditate", ngày, true) hoặc khi có DB.
 */
public class StatisticsActivity extends AppCompatActivity {

    // Màu 5 mức độ (nhạt -> đậm) dùng cho cột và bản đồ thói quen
    private static final int[] LEVEL_COLORS = {
            0xFFE4EBCB, 0xFFCADBA0, 0xFFA9C477, 0xFF7BA24A, 0xFF4D7A1E};
    private static final int DARK = 0xFF2B4A10;
    private static final int PRIMARY = 0xFF3F6212;
    private static final int BAR = 0xFF5B8A2C;
    private static final int BAR_DAY = 0xFF6F9A3F;
    private static final int MUTED = 0xFF4A5A38;
    private static final int WHITE = 0xFFFFFFFF;

    private static final String[] DAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private static final String[] WEEKS = {"Tuần 1", "Tuần 2", "Tuần 3", "Tuần 4"};
    private static final String[] CAT_NAMES = {"", "Nước", "Giấc ngủ", "Tập luyện", "Đọc sách", "Đi bộ", "Thiền"};
    /** Khóa dữ liệu theo thứ tự chip: 0 Tất cả, 1 Nước, 2 Ngủ, 3 Tập luyện, 4 Đọc sách, 5 Đi bộ, 6 Thiền. */
    private static final String[] KEYS = {null, "water", "sleep", "workout", "book", "walk", "meditate"};
    private static final String[] ALL_KEYS = {"checkin", "water", "sleep", "workout", "book", "walk", "meditate"};

    private static String nameOf(String key) {
        switch (key) {
            case "checkin": return "Check-in";
            case "water": return "Uống nước";
            case "sleep": return "Đi ngủ";
            case "workout": return "Tập luyện";
            case "book": return "Đọc sách";
            case "walk": return "Đi bộ";
            default: return "Thiền";
        }
    }

    private boolean month = false; // false = Tuần, true = Tháng
    private int category = 0;

    private TextView tvTitle, tabWeek, tabMonth;
    private TextView[] chips;
    private View sectionOverview, sectionDetail;
    private LinearLayout chartOverview, heatContainer, chartDetail, historyContainer;
    private TextView tvDetailAvgTitle, tvDetailAvg, tvDetailUnit, tvDetailGoal, tvDetailToday,
            tvDetailChartTitle, tvHistoryTitle;
    private ScrollView scrollSheet;
    private TextView tvOverviewAvg, tvOverviewCaption, tvOverviewDelta, tvOverviewBest;

    // ---- dữ liệu đã nạp
    private StreakStore store;
    private long today;
    private long startDay;
    private final Map<String, Set<Long>> data = new HashMap<>();
    private final List<String> overviewKeys = new ArrayList<>();
    private boolean anyData;

    /** Về màn chính: nếu màn chính còn trong ngăn xếp thì dùng lại, đã bị đóng thì mở mới. */
    private void goHome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_statistics);
        store = StreakStore.get(this);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootStats), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        tvTitle = findViewById(R.id.tvTitle);
        tabWeek = findViewById(R.id.tabWeek);
        tabMonth = findViewById(R.id.tabMonth);
        // Thứ tự phải khớp với category: 0..6
        chips = new TextView[]{findViewById(R.id.chipAll), findViewById(R.id.chipWater),
                findViewById(R.id.chipSleep), findViewById(R.id.chipWorkout),
                findViewById(R.id.chipBook), findViewById(R.id.chipWalk),
                findViewById(R.id.chipMeditate)};
        sectionOverview = findViewById(R.id.sectionOverview);
        sectionDetail = findViewById(R.id.sectionDetail);
        chartOverview = findViewById(R.id.chartOverview);
        heatContainer = findViewById(R.id.heatContainer);
        chartDetail = findViewById(R.id.chartDetail);
        historyContainer = findViewById(R.id.historyContainer);
        tvDetailAvgTitle = findViewById(R.id.tvDetailAvgTitle);
        tvDetailAvg = findViewById(R.id.tvDetailAvg);
        tvDetailUnit = findViewById(R.id.tvDetailUnit);
        tvDetailGoal = findViewById(R.id.tvDetailGoal);
        tvDetailToday = findViewById(R.id.tvDetailToday);
        tvDetailChartTitle = findViewById(R.id.tvDetailChartTitle);
        tvHistoryTitle = findViewById(R.id.tvHistoryTitle);
        scrollSheet = findViewById(R.id.scrollSheet);
        tvOverviewAvg = findViewById(R.id.tvOverviewAvg);
        tvOverviewCaption = findViewById(R.id.tvOverviewCaption);
        tvOverviewDelta = findViewById(R.id.tvOverviewDelta);
        tvOverviewBest = findViewById(R.id.tvOverviewBest);
        // Nhãn "so với kỳ trước" là viên thuốc xanh nhạt
        tvOverviewDelta.setBackground(pill(0xFFD8E5B8, 12, 0));
        tvOverviewDelta.setPadding(dp(10), dp(4), dp(10), dp(4));

        // Nút back (mũi tên và phím Back của máy) -> về màn chính
        findViewById(R.id.btnBack).setOnClickListener(v -> goHome());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goHome();
            }
        });

        // Thanh navbar dưới (dùng NavHelper của nhóm). Tab thống kê đang chọn nên không cần gắn.
        NavHelper.bind(this, R.id.navHabit, MainHabitActivity.class, true);
        NavHelper.bind(this, R.id.navAi, MainAiActivity.class, true);
        NavHelper.bind(this, R.id.nav_statistics, StatisticsActivity.class, false);
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, true);
        NavHelper.bind(this, R.id.navProfile, AccountActivity.class, false);

        tabWeek.setOnClickListener(v -> {
            month = false;
            render(true);
        });
        tabMonth.setOnClickListener(v -> {
            month = true;
            render(true);
        });
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> {
                category = index;
                render(true);
            });
        }

        // Công cụ thử nghiệm: nhấn giữ tiêu đề "Thống kê"
        tvTitle.setOnLongClickListener(v -> {
            showDevMenu();
            return true;
        });

        buildLegend();
        render(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        render(false); // nạp lại số liệu mới nhất khi quay lại từ màn Streak / Thói quen
    }

    private void showDevMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Công cụ thử nghiệm")
                .setItems(new String[]{"Nạp dữ liệu mẫu 40 ngày", "Xóa toàn bộ dữ liệu"}, (d, which) -> {
                    if (which == 0) {
                        store.loadDemoStats(StreakStore.today(), ALL_KEYS);
                    } else {
                        store.clearAll(StreakStore.today());
                    }
                    render(true);
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    // ------------------------------------------------------------------ dữ liệu

    /** Nạp số liệu. TODO(DB): đọc từ CSDL thay cho StreakStore. */
    private void loadData() {
        today = StreakStore.today();
        startDay = store.getStartDay();
        data.clear();
        int total = 0;
        for (String k : ALL_KEYS) {
            Set<Long> s = store.getHabitDays(k);
            data.put(k, s);
            total += s.size();
        }
        anyData = total > 0;
        overviewKeys.clear();
        for (String k : ALL_KEYS) {
            boolean core = k.equals("checkin") || k.equals("water") || k.equals("sleep")
                    || k.equals("book") || k.equals("walk");
            // Tập luyện / Thiền chỉ tính khi đã có dữ liệu (chưa có nguồn ghi nhận)
            if (core || !data.get(k).isEmpty()) {
                overviewKeys.add(k);
            }
        }
    }

    private boolean isChecked(String key, long day) {
        return data.get(key).contains(day);
    }

    /** Ngày có tính vào thống kê: không phải tương lai và không trước ngày bắt đầu (trừ khi có ghi nhận). */
    private boolean counted(long day) {
        if (day > today) {
            return false;
        }
        if (day >= startDay) {
            return true;
        }
        for (String k : ALL_KEYS) {
            if (data.get(k).contains(day)) {
                return true;
            }
        }
        return false;
    }

    /** Tỉ lệ hoàn thành tổng quan của một ngày (0..100), -1 nếu ngày đó không có dữ liệu. */
    private int dayRate(long day) {
        if (!counted(day) || overviewKeys.isEmpty()) {
            return -1;
        }
        int done = 0;
        for (String k : overviewKeys) {
            if (isChecked(k, day)) {
                done++;
            }
        }
        return done * 100 / overviewKeys.size();
    }

    /** Trung bình tỉ lệ các ngày có dữ liệu trong [from, to]; -1 nếu không có ngày nào. */
    private int avgRate(long from, long to) {
        int sum = 0;
        int n = 0;
        for (long d = from; d <= to; d++) {
            int r = dayRate(d);
            if (r >= 0) {
                sum += r;
                n++;
            }
        }
        return n == 0 ? -1 : sum / n;
    }

    /** Tỉ lệ ngày hoàn thành của một thói quen trong [from, to]; -1 nếu chưa có ngày nào tính. */
    private int habitRate(String key, long from, long to) {
        int done = 0;
        int n = 0;
        for (long d = from; d <= to; d++) {
            if (counted(d)) {
                n++;
                if (isChecked(key, d)) {
                    done++;
                }
            }
        }
        return n == 0 ? -1 : done * 100 / n;
    }

    // ------------------------------------------------------------------ render

    private void render(boolean resetScroll) {
        loadData();
        tvTitle.setText(category == 0 ? "Thống kê" : "Thống kê - " + CAT_NAMES[category]);

        styleTab(tabWeek, !month);
        styleTab(tabMonth, month);
        for (int i = 0; i < chips.length; i++) {
            styleChip(chips[i], i == category);
        }

        boolean overview = category == 0;
        sectionOverview.setVisibility(overview ? View.VISIBLE : View.GONE);
        sectionDetail.setVisibility(overview ? View.GONE : View.VISIBLE);
        if (overview) {
            renderOverview();
        } else {
            renderDetail();
        }
        if (resetScroll) {
            scrollSheet.scrollTo(0, 0);
        }
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setBackground(selected ? pill(PRIMARY, 16, 0) : null);
        tab.setTextColor(selected ? WHITE : MUTED);
    }

    private void styleChip(TextView chip, boolean selected) {
        chip.setBackground(selected ? pill(PRIMARY, 17, 0) : pill(WHITE, 17, 0xFFBFD08F));
        chip.setTextColor(selected ? WHITE : DARK);
    }

    // ---- khoảng thời gian

    private long weekStart() {
        return StreakStore.mondayOf(today);
    }

    private int dayOfMonth() {
        return Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
    }

    private long monthStart() {
        return today - (dayOfMonth() - 1);
    }

    private int daysInMonth() {
        return Calendar.getInstance().getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    private int prevMonthDays() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.DAY_OF_MONTH, 1);
        c.add(Calendar.MONTH, -1);
        return c.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    private static String deltaText(int cur, int prev, String unitName) {
        if (cur < 0) {
            return "";
        }
        if (prev < 0) {
            return "Chưa có dữ liệu " + unitName + " trước";
        }
        int diff = cur - prev;
        return (diff >= 0 ? "↑ " : "↓ ") + Math.abs(diff) + "% so với " + unitName + " trước";
    }

    // ---- tổng quan

    private void renderOverview() {
        chartOverview.removeAllViews();
        heatContainer.removeAllViews();
        long ws = weekStart();
        long ms = monthStart();

        if (!month) {
            int[] rates = new int[7];
            int best = -1;
            for (int i = 0; i < 7; i++) {
                rates[i] = dayRate(ws + i);
                if (rates[i] > 0 && (best < 0 || rates[i] > rates[best])) {
                    best = i;
                }
                int r = rates[i];
                addBarColumn(chartOverview, DAYS[i], r < 0 ? null : r + "%",
                        r < 0 ? 4 : Math.max(r * 110 / 100, 4), r < 0 ? LEVEL_COLORS[0] : BAR_DAY, 8);
            }
            int cur = avgRate(ws, ws + 6);
            int prev = avgRate(ws - 7, ws - 1);
            fillOverviewTexts(cur, "Hoàn thành trung bình tuần này", deltaText(cur, prev, "tuần"),
                    best < 0 ? "" : "Ngày tốt nhất: " + DAYS[best] + " (" + rates[best] + "%)");
            buildWeekHeat(ws);
        } else {
            int bestWeek = -1;
            int bestAvg = -1;
            for (int w = 0; w < 4; w++) {
                int[] vals = new int[7];
                for (int i = 0; i < 7; i++) {
                    vals[i] = Math.max(0, dayRate(ms + w * 7 + i));
                }
                int a = avgRate(ms + w * 7, ms + w * 7 + 6);
                if (a > 0 && a > bestAvg) {
                    bestAvg = a;
                    bestWeek = w;
                }
                addGroupColumn(chartOverview, WEEKS[w], vals);
            }
            int cur = avgRate(ms, ms + daysInMonth() - 1);
            int prev = avgRate(ms - prevMonthDays(), ms - 1);
            fillOverviewTexts(cur, "Hoàn thành trung bình tháng này", deltaText(cur, prev, "tháng"),
                    bestWeek < 0 ? "" : "Tuần tốt nhất: " + WEEKS[bestWeek] + " (" + bestAvg + "%)");
            buildMonthHeat(ms);
        }
    }

    private void fillOverviewTexts(int cur, String caption, String delta, String best) {
        if (!anyData || cur < 0) {
            tvOverviewAvg.setText("--");
            tvOverviewCaption.setText("Chưa có dữ liệu. Hãy check-in ở màn Streak hoặc hoàn thành thói quen.");
            tvOverviewDelta.setVisibility(View.GONE);
            tvOverviewBest.setText("");
            return;
        }
        tvOverviewAvg.setText(cur + "%");
        tvOverviewCaption.setText(caption);
        tvOverviewDelta.setText(delta);
        tvOverviewDelta.setVisibility(delta.isEmpty() ? View.GONE : View.VISIBLE);
        tvOverviewBest.setText(best);
    }

    // ---- chi tiết từng thói quen

    private void renderDetail() {
        String key = KEYS[category];
        String name = CAT_NAMES[category];
        Set<Long> set = data.get(key);
        long ws = weekStart();
        long ms = monthStart();
        boolean noData = set.isEmpty();

        tvDetailAvgTitle.setText("Tỉ lệ hoàn thành " + name.toLowerCase());
        tvHistoryTitle.setText("Lịch sử " + name.toLowerCase());
        chartDetail.removeAllViews();
        historyContainer.removeAllViews();

        int rate;
        if (!month) {
            rate = habitRate(key, ws, ws + 6);
            tvDetailChartTitle.setText(name + " theo ngày (Tuần này)");
            for (int i = 0; i < 7; i++) {
                long d = ws + i;
                boolean counted = counted(d);
                boolean done = isChecked(key, d);
                addBarColumn(chartDetail, DAYS[i], !counted ? null : (done ? "✓" : "—"),
                        done ? 160 : 4, done ? BAR : LEVEL_COLORS[0], 8);
            }
        } else {
            rate = habitRate(key, ms, ms + daysInMonth() - 1);
            tvDetailChartTitle.setText(name + " theo tuần (Tháng này)");
            for (int w = 0; w < 4; w++) {
                int done = 0;
                for (int i = 0; i < 7; i++) {
                    if (isChecked(key, ms + w * 7 + i) && counted(ms + w * 7 + i)) {
                        done++;
                    }
                }
                addBarColumn(chartDetail, WEEKS[w], done + "/7",
                        Math.max(done * 160 / 7, 4), BAR, 20);
            }
        }

        if (noData || rate < 0) {
            tvDetailAvg.setText("--");
            tvDetailUnit.setText("");
            tvDetailGoal.setText("");
            tvDetailToday.setText("Chưa có dữ liệu cho thói quen này.");
        } else {
            tvDetailAvg.setText(String.valueOf(rate));
            tvDetailUnit.setText(month ? "% số ngày trong tháng" : "% số ngày trong tuần");
            tvDetailGoal.setText("Streak: " + StreakStore.currentStreak(set, today) + " ngày");
            tvDetailToday.setText(isChecked(key, today)
                    ? "Hôm nay: đã hoàn thành ✓" : "Hôm nay: chưa hoàn thành");
        }

        // Lịch sử: 5 lần hoàn thành gần nhất
        List<Long> recent = new ArrayList<>(new TreeSet<>(set));
        java.util.Collections.reverse(recent);
        int n = Math.min(5, recent.size());
        if (n == 0) {
            addHistoryRow("Chưa có lần hoàn thành nào", "");
        }
        for (int i = 0; i < n; i++) {
            long d = recent.get(i);
            String left = d == today ? "Hôm nay" : d == today - 1 ? "Hôm qua"
                    : StreakStore.weekdayLabel(d) + ", " + StreakStore.format(d);
            addHistoryRow(left, "Đã hoàn thành");
        }
    }

    private void addHistoryRow(String left, String right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = dp(12);
        row.addView(text(left, 12, MUTED, false), new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(text(right, 12, DARK, true));
        historyContainer.addView(row, rp);
    }

    // ------------------------------------------------------------------ vẽ biểu đồ

    /** Một cột: [nhãn giá trị] + thanh + nhãn dưới. heightDp là chiều cao thanh. */
    private void addBarColumn(LinearLayout parent, String label, String valueLabel,
                              int heightDp, int color, int sideMarginDp) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        parent.addView(col, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        if (valueLabel != null) {
            col.addView(text(valueLabel, 9, DARK, false));
        }
        View bar = new View(this);
        bar.setBackground(pill(color, 6, 0));
        // Thanh rộng bằng cột trừ hai lề: tự co giãn, luôn thẳng hàng với nhãn bên dưới
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp));
        bp.setMargins(dp(sideMarginDp), dp(2), dp(sideMarginDp), 0);
        col.addView(bar, bp);

        TextView lb = text(label, 11, DARK, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        col.addView(lb, lp);
    }

    /** Một nhóm 7 thanh mảnh (7 ngày của một tuần) + nhãn tuần. */
    private void addGroupColumn(LinearLayout parent, String label, int[] values) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        parent.addView(col, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.MATCH_PARENT, 1f));

        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.HORIZONTAL);
        group.setGravity(Gravity.BOTTOM);
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(110));
        gp.setMargins(dp(10), 0, dp(10), 0);
        col.addView(group, gp);

        for (int v : values) {
            View bar = new View(this);
            bar.setBackground(pill(levelColor(v), 3, 0));
            // 7 thanh chia đều chiều ngang nhóm (weight 1)
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(0,
                    Math.max(dp(110) * v / 100, dp(4)), 1f);
            bp.leftMargin = dp(1);
            bp.rightMargin = dp(1);
            group.addView(bar, bp);
        }

        TextView lb = text(label, 11, DARK, false);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        col.addView(lb, lp);
    }

    /** Bản đồ thói quen theo tuần: mỗi thói quen một hàng x 7 ngày. */
    private void buildWeekHeat(long ws) {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.addView(new View(this), new LinearLayout.LayoutParams(dp(78), dp(1)));
        for (String d : DAYS) {
            TextView t = text(d, 10, DARK, false);
            t.setGravity(Gravity.CENTER);
            header.addView(t, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
        heatContainer.addView(header);

        for (String key : overviewKeys) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(6);

            row.addView(text(nameOf(key), 11, DARK, false), new LinearLayout.LayoutParams(dp(78),
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            for (int c = 0; c < 7; c++) {
                long d = ws + c;
                int level = isChecked(key, d) ? 4 : (counted(d) ? 1 : 0);
                View cell = new View(this);
                cell.setBackground(pill(LEVEL_COLORS[level], 4, 0));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(28), 1f);
                cp.setMargins(dp(2), 0, dp(2), 0);
                row.addView(cell, cp);
            }
            heatContainer.addView(row, rp);
        }
    }

    /** Bản đồ thói quen theo tháng: lịch 7 cột (T2..CN), đúng thứ của ngày 1. */
    private void buildMonthHeat(long ms) {
        int dim = daysInMonth();
        int offset = StreakStore.weekday(ms); // 0 = T2
        int rows = (offset + dim + 6) / 7;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(r == 0 ? 0 : 6);

            for (int c = 0; c < 7; c++) {
                int dayNum = r * 7 + c - offset + 1;
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(28), 1f);
                cp.setMargins(dp(3), 0, dp(3), 0);
                if (dayNum >= 1 && dayNum <= dim) {
                    int rate = dayRate(ms + dayNum - 1);
                    int level = rate < 0 ? 0 : Math.min(4, rate / 20);
                    TextView cell = text(String.valueOf(dayNum), 11, level >= 3 ? WHITE : DARK, false);
                    cell.setGravity(Gravity.CENTER);
                    cell.setBackground(pill(LEVEL_COLORS[level], 6, 0));
                    row.addView(cell, cp);
                } else {
                    row.addView(new View(this), cp); // ô trống đầu/cuối tháng
                }
            }
            heatContainer.addView(row, rp);
        }
    }

    /** Chú giải 5 mức độ cạnh tiêu đề "Bản đồ thói quen". */
    private void buildLegend() {
        LinearLayout legend = findViewById(R.id.legend);
        legend.removeAllViews();
        for (int color : LEVEL_COLORS) {
            View sq = new View(this);
            sq.setBackground(pill(color, 2, 0));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(10), dp(10));
            lp.leftMargin = dp(3);
            legend.addView(sq, lp);
        }
    }

    // ------------------------------------------------------------------ tiện ích

    private int levelColor(int percent) {
        return LEVEL_COLORS[Math.min(4, percent / 20)];
    }

    private TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) {
            t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        }
        return t;
    }

    /** Hình chữ nhật bo góc; strokeColor = 0 nghĩa là không viền. */
    private GradientDrawable pill(int color, int radiusDp, int strokeColor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (strokeColor != 0) {
            g.setStroke(dp(1), strokeColor);
        }
        return g;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}