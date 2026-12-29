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
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;


public class StatisticsActivity extends AppCompatActivity {

    // Màu 5 mức độ (nhạt -> đậm) dùng cho cột và bản đồ thói quen
    private static final int[] LEVEL_COLORS = {
            0xFFE4EBCB, 0xFFCADBA0, 0xFFA9C477, 0xFF7BA24A, 0xFF4D7A1E};
    private static final int DARK = 0xFF2B4A10;
    private static final int PRIMARY = 0xFF3F6212;
    private static final int BAR = 0xFF5B8A2C;
    // Màu cột tuần như thiết kế: T2,T3,T4,T6,CN đậm; T5 nhạt; T7 nhạt nhất
    private static final int[] WEEK_COLORS = {0xFF6F9A3F, 0xFF6F9A3F, 0xFF6F9A3F, 0xFFA7C375, 0xFF6F9A3F, 0xFFC7DC9A, 0xFF6F9A3F};
    private static final int MUTED = 0xFF4A5A38;
    private static final int WHITE = 0xFFFFFFFF;

    private static final String[] DAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};
    private static final String[] WEEKS = {"Tuần 1", "Tuần 2", "Tuần 3", "Tuần 4"};
    private static final String[] CAT_NAMES = {"", "Nước", "Giấc ngủ", "Tập luyện", "Đọc sách", "Đi bộ", "Thiền"};

    // ---- Dữ liệu mẫu: tổng quan ----
    private static final int[] WEEK_RATE = {30, 90, 55, 80, 45, 62, 98};
    private static final int[][] MONTH_RATE = {
            {20, 50, 90, 35, 60, 30, 12},
            {8, 35, 50, 60, 100, 25, 15},
            {10, 60, 95, 45, 30, 20, 10},
            {40, 55, 85, 100, 45, 30, 20}};
    private static final String[] HABITS = {"Uống nước", "Đi ngủ", "Luyện tập", "Làm việc"};
    private static final int[][] WEEK_HEAT = {
            {3, 1, 2, 1, 2, 2, 4},
            {2, 0, 2, 1, 2, 2, 3},
            {3, 2, 0, 1, 2, 1, 2},
            {2, 2, 2, 2, 2, 1, 3}};
    private static final int[] MONTH_HEAT = {
            1, 1, 1, 4, 1, 1, 1,
            1, 1, 1, 1, 1, 3, 1,
            3, 3, 1, 0, 1, 1, 1,
            1, 1, 1, 1, 1, 1, 1,
            1, 1, 4};

    /** Dữ liệu một màn chi tiết. */
    private static class Detail {
        final String avgTitle, avg, unit, goal, today, chartTitle, historyTitle;
        final String[] labels, valueLabels, histLeft, histRight;
        final int[] values;

        Detail(String avgTitle, String avg, String unit, String goal, String today,
               String chartTitle, String[] labels, int[] values, String[] valueLabels,
               String historyTitle, String[] histLeft, String[] histRight) {
            this.avgTitle = avgTitle;
            this.avg = avg;
            this.unit = unit;
            this.goal = goal;
            this.today = today;
            this.chartTitle = chartTitle;
            this.labels = labels;
            this.values = values;
            this.valueLabels = valueLabels;
            this.historyTitle = historyTitle;
            this.histLeft = histLeft;
            this.histRight = histRight;
        }
    }

    private boolean month = false; // false = Tuần, true = Tháng
    private int category = 0;      // 0 Tất cả, 1 Nước, 2 Ngủ, 3 Tập luyện, 4 Đọc sách, 5 Đi bộ, 6 Thiền

    private TextView tvTitle, tabWeek, tabMonth;
    private TextView[] chips;
    private View sectionOverview, sectionDetail;
    private LinearLayout chartOverview, heatContainer, chartDetail, historyContainer;
    private TextView tvDetailAvgTitle, tvDetailAvg, tvDetailUnit, tvDetailGoal, tvDetailToday,
            tvDetailChartTitle, tvHistoryTitle;
    private ScrollView scrollSheet;
    private TextView tvOverviewAvg, tvOverviewCaption, tvOverviewDelta, tvOverviewBest;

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
            render();
        });
        tabMonth.setOnClickListener(v -> {
            month = true;
            render();
        });
        for (int i = 0; i < chips.length; i++) {
            final int index = i;
            chips[i].setOnClickListener(v -> {
                category = index;
                render();
            });
        }

        buildLegend();
        render();
    }

    // ------------------------------------------------------------------ render

    private void render() {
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
            renderDetail(getDetail());
        }
        scrollSheet.scrollTo(0, 0);
    }

    private void styleTab(TextView tab, boolean selected) {
        tab.setBackground(selected ? pill(PRIMARY, 16, 0) : null);
        tab.setTextColor(selected ? WHITE : MUTED);
    }

    private void styleChip(TextView chip, boolean selected) {
        chip.setBackground(selected ? pill(PRIMARY, 17, 0) : pill(WHITE, 17, 0xFFBFD08F));
        chip.setTextColor(selected ? WHITE : DARK);
    }

    private void renderOverview() {
        chartOverview.removeAllViews();
        heatContainer.removeAllViews();
        if (!month) {
            int sum = 0, best = 0;
            for (int i = 0; i < 7; i++) {
                sum += WEEK_RATE[i];
                if (WEEK_RATE[i] > WEEK_RATE[best]) {
                    best = i;
                }
                // Số % nằm trên đầu mỗi cột
                addBarColumn(chartOverview, DAYS[i], WEEK_RATE[i] + "%",
                        WEEK_RATE[i] * 110 / 100, WEEK_COLORS[i], 8);
            }
            tvOverviewAvg.setText(sum / 7 + "%");
            tvOverviewCaption.setText("Hoàn thành trung bình tuần này");
            tvOverviewDelta.setText("↑ 8% so với tuần trước"); // dữ liệu mẫu
            tvOverviewBest.setText("Ngày tốt nhất: " + DAYS[best] + " (" + WEEK_RATE[best] + "%)");
            buildWeekHeat();
        } else {
            int sum = 0, count = 0, bestWeek = 0, bestAvg = -1;
            for (int w = 0; w < 4; w++) {
                int ws = 0;
                for (int v : MONTH_RATE[w]) {
                    ws += v;
                }
                sum += ws;
                count += MONTH_RATE[w].length;
                if (ws / MONTH_RATE[w].length > bestAvg) {
                    bestAvg = ws / MONTH_RATE[w].length;
                    bestWeek = w;
                }
                addGroupColumn(chartOverview, WEEKS[w], MONTH_RATE[w]);
            }
            tvOverviewAvg.setText(sum / count + "%");
            tvOverviewCaption.setText("Hoàn thành trung bình tháng này");
            tvOverviewDelta.setText("↑ 5% so với tháng trước"); // dữ liệu mẫu
            tvOverviewBest.setText("Tuần tốt nhất: " + WEEKS[bestWeek] + " (" + bestAvg + "%)");
            buildMonthHeat();
        }
    }

    private void renderDetail(Detail d) {
        tvDetailAvgTitle.setText(d.avgTitle);
        tvDetailAvg.setText(d.avg);
        tvDetailUnit.setText(d.unit);
        tvDetailGoal.setText(d.goal);
        tvDetailToday.setText(d.today);
        tvDetailChartTitle.setText(d.chartTitle);
        tvHistoryTitle.setText(d.historyTitle);

        int max = 1;
        for (int v : d.values) {
            max = Math.max(max, v);
        }
        chartDetail.removeAllViews();
        for (int i = 0; i < d.values.length; i++) {
            int h = d.values[i] * 160 / max;
            int side = d.values.length <= 4 ? 20 : 8; // ít cột thì thanh mảnh lại
            addBarColumn(chartDetail, d.labels[i], d.valueLabels[i], Math.max(h, 4), BAR, side);
        }

        historyContainer.removeAllViews();
        for (int i = 0; i < d.histLeft.length; i++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(12);
            TextView left = text(d.histLeft[i], 12, MUTED, false);
            TextView right = text(d.histRight[i], 12, DARK, true);
            row.addView(left, new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(right);
            historyContainer.addView(row, rp);
        }
    }

    // ------------------------------------------------------------------ dữ liệu mẫu chi tiết

    private Detail getDetail() {
        if (category == 1) { // Uống nước
            if (!month) {
                return new Detail("Lượng nước trung bình", "1.850", "ml/ngày", "92% mục tiêu",
                        "Hôm nay: 1.200 / 2.000 ml", "Lượng nước theo ngày (Tuần này)",
                        DAYS, new int[]{1500, 1800, 1200, 2000, 1750, 1500, 1200},
                        new String[]{"1.500ml", "1.800ml", "1.200ml", "2.000ml", "1.750ml",
                                "1.500ml", "1.200ml"},
                        "Lịch sử uống nước",
                        new String[]{"Hôm nay", "Hôm qua", "T4"},
                        new String[]{"5 ly (1.250ml)", "8 ly (2.000ml)", "7 ly (1.750ml)"});
            }
            return new Detail("Lượng nước trung bình", "1.780", "ml/ngày", "89% mục tiêu",
                    "Hôm nay: 1.200 / 2.000 ml", "Lượng nước theo tuần (Tháng này)",
                    WEEKS, new int[]{1650, 1820, 1900, 1740},
                    new String[]{"1.650ml", "1.820ml", "1.900ml", "1.740ml"},
                    "Lịch sử uống nước",
                    new String[]{"Tuần 4", "Tuần 3", "Tuần 2"},
                    new String[]{"1.740 ml/ngày", "1.900 ml/ngày", "1.820 ml/ngày"});
        }
        if (category == 2) { // Đi ngủ
            if (!month) {
                return new Detail("Giấc ngủ trung bình", "7,2", "giờ/đêm", "90% mục tiêu",
                        "Đêm qua: 6,5 / 8 giờ", "Giờ ngủ theo ngày (Tuần này)",
                        DAYS, new int[]{65, 75, 80, 60, 70, 85, 75},
                        new String[]{"6,5h", "7,5h", "8h", "6h", "7h", "8,5h", "7,5h"},
                        "Lịch sử giấc ngủ",
                        new String[]{"Hôm nay", "Hôm qua", "T4"},
                        new String[]{"6,5 giờ", "7,5 giờ", "8 giờ"});
            }
            return new Detail("Giấc ngủ trung bình", "7,0", "giờ/đêm", "88% mục tiêu",
                    "Đêm qua: 6,5 / 8 giờ", "Giờ ngủ theo tuần (Tháng này)",
                    WEEKS, new int[]{70, 72, 68, 74},
                    new String[]{"7,0h", "7,2h", "6,8h", "7,4h"},
                    "Lịch sử giấc ngủ",
                    new String[]{"Tuần 4", "Tuần 3", "Tuần 2"},
                    new String[]{"7,4 giờ/đêm", "6,8 giờ/đêm", "7,2 giờ/đêm"});
        }
        if (category == 4) { // Đọc sách
            if (!month) {
                return new Detail("Thời gian đọc trung bình", "42", "phút/ngày", "84% mục tiêu",
                        "Hôm nay: 25 / 30 phút", "Thời gian đọc theo ngày (Tuần này)",
                        DAYS, new int[]{30, 45, 20, 50, 40, 60, 50},
                        new String[]{"30p", "45p", "20p", "50p", "40p", "60p", "50p"},
                        "Lịch sử đọc sách",
                        new String[]{"Hôm nay", "Hôm qua", "T4"},
                        new String[]{"25 phút", "50 phút", "40 phút"});
            }
            return new Detail("Thời gian đọc trung bình", "39", "phút/ngày", "80% mục tiêu",
                    "Hôm nay: 25 / 30 phút", "Thời gian đọc theo tuần (Tháng này)",
                    WEEKS, new int[]{36, 40, 42, 38},
                    new String[]{"36p", "40p", "42p", "38p"},
                    "Lịch sử đọc sách",
                    new String[]{"Tuần 4", "Tuần 3", "Tuần 2"},
                    new String[]{"38 phút/ngày", "42 phút/ngày", "40 phút/ngày"});
        }
        if (category == 5) { // Đi bộ
            if (!month) {
                return new Detail("Số bước trung bình", "7.400", "bước/ngày", "74% mục tiêu",
                        "Hôm nay: 5.200 / 10.000 bước", "Số bước theo ngày (Tuần này)",
                        DAYS, new int[]{6500, 8200, 5400, 9000, 7600, 10500, 6200},
                        new String[]{"6.500", "8.200", "5.400", "9.000", "7.600", "10.500", "6.200"},
                        "Lịch sử đi bộ",
                        new String[]{"Hôm nay", "Hôm qua", "T4"},
                        new String[]{"5.200 bước (3,6 km)", "6.200 bước (4,3 km)", "5.400 bước (3,8 km)"});
            }
            return new Detail("Số bước trung bình", "7.100", "bước/ngày", "71% mục tiêu",
                    "Hôm nay: 5.200 / 10.000 bước", "Số bước theo tuần (Tháng này)",
                    WEEKS, new int[]{6800, 7200, 7500, 6900},
                    new String[]{"6.800", "7.200", "7.500", "6.900"},
                    "Lịch sử đi bộ",
                    new String[]{"Tuần 4", "Tuần 3", "Tuần 2"},
                    new String[]{"6.900 bước/ngày", "7.500 bước/ngày", "7.200 bước/ngày"});
        }
        if (category == 6) { // Thiền
            if (!month) {
                return new Detail("Thời gian thiền trung bình", "12", "phút/ngày", "80% mục tiêu",
                        "Hôm nay: 10 / 15 phút", "Thời gian thiền theo ngày (Tuần này)",
                        DAYS, new int[]{10, 15, 5, 15, 12, 20, 10},
                        new String[]{"10p", "15p", "5p", "15p", "12p", "20p", "10p"},
                        "Lịch sử thiền",
                        new String[]{"Hôm nay", "Hôm qua", "T4"},
                        new String[]{"10 phút", "15 phút", "5 phút"});
            }
            return new Detail("Thời gian thiền trung bình", "11", "phút/ngày", "73% mục tiêu",
                    "Hôm nay: 10 / 15 phút", "Thời gian thiền theo tuần (Tháng này)",
                    WEEKS, new int[]{10, 12, 11, 13},
                    new String[]{"10p", "12p", "11p", "13p"},
                    "Lịch sử thiền",
                    new String[]{"Tuần 4", "Tuần 3", "Tuần 2"},
                    new String[]{"13 phút/ngày", "11 phút/ngày", "12 phút/ngày"});
        }
        // Tập luyện (category == 3)
        if (!month) {
            return new Detail("Thời gian tập luyện", "35", "phút/ngày", "78% mục tiêu",
                    "Hôm nay: 20 / 45 phút", "Thời gian tập theo ngày (Tuần này)",
                    DAYS, new int[]{30, 45, 5, 40, 35, 60, 35},
                    new String[]{"30p", "45p", "5p", "40p", "35p", "60p", "35p"},
                    "Lịch sử tập luyện",
                    new String[]{"Hôm nay", "Hôm qua", "T4"},
                    new String[]{"20 phút", "35 phút", "40 phút"});
        }
        return new Detail("Thời gian tập luyện", "32", "phút/ngày", "74% mục tiêu",
                "Hôm nay: 20 / 45 phút", "Thời gian tập theo tuần (Tháng này)",
                WEEKS, new int[]{30, 34, 33, 31},
                new String[]{"30p", "34p", "33p", "31p"},
                "Lịch sử tập luyện",
                new String[]{"Tuần 4", "Tuần 3", "Tuần 2"},
                new String[]{"31 phút/ngày", "33 phút/ngày", "34 phút/ngày"});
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

    /** Bản đồ thói quen theo tuần: 4 hàng thói quen x 7 ngày. */
    private void buildWeekHeat() {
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

        for (int r = 0; r < HABITS.length; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(6);

            TextView name = text(HABITS[r], 11, DARK, false);
            row.addView(name, new LinearLayout.LayoutParams(dp(78),
                    LinearLayout.LayoutParams.WRAP_CONTENT));
            for (int c = 0; c < 7; c++) {
                View cell = new View(this);
                cell.setBackground(pill(LEVEL_COLORS[WEEK_HEAT[r][c]], 4, 0));
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(28), 1f);
                cp.setMargins(dp(2), 0, dp(2), 0);
                row.addView(cell, cp);
            }
            heatContainer.addView(row, rp);
        }
    }

    /** Bản đồ thói quen theo tháng: lịch 7 cột, ngày 1..31. */
    private void buildMonthHeat() {
        int rows = (MONTH_HEAT.length + 6) / 7;
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            rp.topMargin = dp(r == 0 ? 0 : 6);

            for (int c = 0; c < 7; c++) {
                int index = r * 7 + c;
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(28), 1f);
                cp.setMargins(dp(3), 0, dp(3), 0);
                if (index < MONTH_HEAT.length) {
                    int level = MONTH_HEAT[index];
                    TextView cell = text(String.valueOf(index + 1), 11,
                            level >= 3 ? WHITE : DARK, false);
                    cell.setGravity(Gravity.CENTER);
                    cell.setBackground(pill(LEVEL_COLORS[level], 6, 0));
                    row.addView(cell, cp);
                } else {
                    row.addView(new View(this), cp); // ô trống cuối tháng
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