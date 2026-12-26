package vn.edu.hau.habit;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Màn Streak.
 *  - Bảng tuần T2..CN lấy theo ngày giờ thật của máy. Hết Chủ nhật, sang tuần mới bảng tự trắng lại.
 *  - Mỗi ngày check-in tối đa 1 lần, chỉ check-in được ngày HÔM NAY.
 *    Ngày đã qua mà quên check-in = "bỏ qua": không bấm bù được và không được cộng chuỗi.
 *  - Streak = số ngày check-in liên tiếp. Quên một ngày thì chuỗi về 0. Tài khoản mới bắt đầu từ 0.
 *  - Thử thách: thanh màu đầy theo mục tiêu; đạt mục tiêu thì báo hoàn thành và thêm huy hiệu vào bảng huy hiệu.
 *
 * Dữ liệu: StreakStore (tạm lưu trong máy). TODO(DB): đổi nơi lưu trong StreakStore khi có CSDL.
 */
public class StreakActivity extends AppCompatActivity {

    private static final int PRIMARY = 0xFF3F6212;
    private static final int DARK = 0xFF2B4A10;
    private static final int WHITE = 0xFFFFFFFF;

    // 7 ô ngày T2..CN
    private final int[] dayIds = {R.id.imgDay1, R.id.imgDay2, R.id.imgDay3, R.id.imgDay4,
            R.id.imgDay5, R.id.imgDay6, R.id.imgDay7};

    // ---- 7 thử thách
    private final int[] chalName = {R.id.tvChalName1, R.id.tvChalName2, R.id.tvChalName3,
            R.id.tvChalName4, R.id.tvChalName5, R.id.tvChalName6, R.id.tvChalName7};
    private final int[] chalCount = {R.id.tvChalCount1, R.id.tvChalCount2, R.id.tvChalCount3,
            R.id.tvChalCount4, R.id.tvChalCount5, R.id.tvChalCount6, R.id.tvChalCount7};
    private final int[] chalBar = {R.id.pbChal1, R.id.pbChal2, R.id.pbChal3, R.id.pbChal4,
            R.id.pbChal5, R.id.pbChal6, R.id.pbChal7};
    private final int[] chalLock = {R.id.imgChalLock1, R.id.imgChalLock2, R.id.imgChalLock3,
            R.id.imgChalLock4, R.id.imgChalLock5, R.id.imgChalLock6, R.id.imgChalLock7};
    /** Mục tiêu (số ngày) của từng thử thách. */
    private final int[] chalGoal = {20, 10, 7, 5, 10, 5, 7};
    /** Huy hiệu mở đầu: chỉ cần check-in 1 ngày. Không có thẻ thử thách, chỉ số = 7. */
    private static final int STARTER = 7;
    private static final String STARTER_NAME = "Khởi đầu suôn sẻ";
    private static final int STARTER_GOAL = 1;
    /**
     * Khóa thử thách: null = chuỗi check-in dài nhất (thử thách kỉ lục); còn lại = số ngày hoàn thành
     * thói quen đó. Tiến độ = chuỗi ngày liên tiếp hoàn thành thói quen đó (ghi từ màn thói quen qua StreakStore.setChallengeDay).
     */
    private final String[] chalHabit = {null, "water", "book", "sleep", "walk", "meditate", "workout"};
    /** Ảnh huy hiệu cho từng thử thách (có 5 ảnh, dùng lại theo vòng). */
    private final int[] badgeImg = {R.drawable.huy_hieu_1, R.drawable.huy_hieu_2, R.drawable.huy_hieu_4,
            R.drawable.huy_hieu_5, R.drawable.huy_hieu_1, R.drawable.huy_hieu_2, R.drawable.huy_hieu_4,
            R.drawable.huy_hieu_3};

    private StreakStore store;

    private TextView tvDay, tvStreakCurrent, tvStreakBest, tvTodayProgress, tvStreakNote, btnCheckIn;
    private LinearLayout llBadges;
    private android.widget.HorizontalScrollView hsvBadges;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_streak);

        store = StreakStore.get(this);

        tvDay = findViewById(R.id.tvDay);
        tvStreakCurrent = findViewById(R.id.tvStreakCurrent);
        tvStreakBest = findViewById(R.id.tvStreakBest);
        tvTodayProgress = findViewById(R.id.tvTodayProgress);
        tvStreakNote = findViewById(R.id.tvStreakNote);
        btnCheckIn = findViewById(R.id.btnCheckIn);
        llBadges = findViewById(R.id.llBadges);
        hsvBadges = findViewById(R.id.hsvBadges);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootStreak), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        findViewById(R.id.btnBack).setOnClickListener(v -> goHome());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                goHome();
            }
        });

        // Thanh navbar dưới (dùng NavHelper của nhóm)
        NavHelper.bind(this, R.id.navHabit, MainHabitActivity.class, true);
        NavHelper.bind(this, R.id.nav_statistics, StatisticsActivity.class, true);
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, true);

        findViewById(R.id.btnBell).setOnClickListener(v ->
                Toast.makeText(this, "Thông báo", Toast.LENGTH_SHORT).show());

        // Chạm vào từng ô ngày
        for (int i = 0; i < dayIds.length; i++) {
            final int index = i;
            View tile = (View) findViewById(dayIds[i]).getParent().getParent();
            tile.setOnClickListener(v -> onDayClicked(index));
        }
        btnCheckIn.setOnClickListener(v -> checkInToday());

        // Công cụ thử nghiệm: nhấn giữ chữ "Day"
        tvDay.setOnLongClickListener(v -> {
            showDevMenu();
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshUi(); // tính lại ngày giờ mỗi lần quay lại (kể cả qua nửa đêm / sang tuần mới)
    }

    private void goHome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }

    // ------------------------------------------------------------------ check-in

    private void onDayClicked(int index) {
        long today = StreakStore.today();
        long day = StreakStore.mondayOf(today) + index;
        Set<Long> days = store.getDays();
        StreakStore.DayState st = StreakStore.dayState(days, day, today, store.getStartDay());
        switch (st) {
            case TODAY_OPEN:
                checkInToday();
                break;
            case CHECKED:
                Toast.makeText(this, "Ngày này bạn đã check-in rồi", Toast.LENGTH_SHORT).show();
                break;
            case MISSED:
                Toast.makeText(this, "Ngày này đã bỏ qua, không thể check-in bù", Toast.LENGTH_SHORT).show();
                break;
            case FUTURE:
                Toast.makeText(this, "Chưa đến ngày này", Toast.LENGTH_SHORT).show();
                break;
            default:
                break;
        }
    }

    private void checkInToday() {
        long today = StreakStore.today();
        if (!store.checkInToday(today)) {
            Toast.makeText(this, "Hôm nay bạn đã check-in rồi", Toast.LENGTH_SHORT).show();
            return;
        }
        refreshUi();
        int streak = StreakStore.currentStreak(store.getDays(), today);
        Intent intent = new Intent(this, CongratulationActivity.class);
        intent.putExtra(CongratulationActivity.EXTRA_DAY, Math.max(1, streak));
        startActivity(intent);
    }

    private void showDevMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Công cụ thử nghiệm")
                .setItems(new String[]{
                        "Nạp mẫu: chuỗi 12 ngày + tiến độ thử thách",
                        "Nạp mẫu: chuỗi 19 ngày (check-in 1 lần nữa để mở huy hiệu kỉ lục)",
                        "Xóa tất cả (như tài khoản mới)"}, (d, which) -> {
                    long today = StreakStore.today();
                    if (which == 0) {
                        store.loadDemo(today, 12, true, chalHabit);
                    } else if (which == 1) {
                        store.loadDemo(today, 19, false, chalHabit);
                    } else {
                        store.clearAll(today);
                    }
                    refreshUi();
                })
                .setNegativeButton("Đóng", null)
                .show();
    }

    // ------------------------------------------------------------------ hiển thị

    private void refreshUi() {
        long today = StreakStore.today();
        long monday = StreakStore.mondayOf(today);
        Set<Long> days = store.getDays();

        int current = StreakStore.currentStreak(days, today);
        int best = StreakStore.bestStreak(days);
        boolean doneToday = days.contains(today);

        // Chưa check-in lần nào: Day 0. Đã từng check-in: tối thiểu Day 1 (đứt chuỗi thì quay về 1)
        tvDay.setText("Day " + (days.isEmpty() ? 0 : Math.max(1, current)));
        tvStreakCurrent.setText(String.valueOf(current));
        tvStreakBest.setText(String.valueOf(best));
        tvTodayProgress.setText(doneToday ? "Xong" : "Chưa");

        String note;
        if (doneToday) {
            note = "Bạn đã check-in hôm nay. Hẹn gặp lại vào ngày mai!";
        } else if (current > 0) {
            note = "Hôm nay chưa check-in: hãy check-in trước 24h để giữ chuỗi " + current + " ngày.";
        } else {
            note = "Hãy check-in hôm nay để bắt đầu chuỗi ngày của bạn.";
        }
        tvStreakNote.setText(note + "\nHôm nay: " + StreakStore.weekdayLabel(today) + ", " + StreakStore.format(today));
        styleCheckInButton(doneToday);

        for (int i = 0; i < dayIds.length; i++) {
            bindDayTile(i, monday + i, today, days);
        }

        List<Integer> newlyUnlocked = bindChallenges(current, best, today);
        buildBadgeBoard();
        if (!newlyUnlocked.isEmpty()) {
            showUnlockDialog(newlyUnlocked);
        }
    }

    private void styleCheckInButton(boolean done) {
        if (done) {
            btnCheckIn.setText("Đã check-in hôm nay");
            btnCheckIn.setTextColor(0xFF4A5A38);
            btnCheckIn.setBackground(pill(0xFFE4EBCB, 20, 0));
            btnCheckIn.setEnabled(false);
        } else {
            btnCheckIn.setText("Check-in hôm nay");
            btnCheckIn.setTextColor(WHITE);
            btnCheckIn.setBackground(pill(PRIMARY, 20, 0));
            btnCheckIn.setEnabled(true);
        }
        btnCheckIn.setVisibility(View.VISIBLE);
    }

    /** Ô ngày: vàng = đã check-in, mờ vừa = bỏ qua, mờ nhiều = trước ngày bắt đầu, viền đậm = hôm nay. */
    private void bindDayTile(int index, long day, long today, Set<Long> days) {
        ImageView img = findViewById(dayIds[index]);
        MaterialCardView tile = (MaterialCardView) img.getParent().getParent();
        StreakStore.DayState st = StreakStore.dayState(days, day, today, store.getStartDay());

        float alpha;
        String status;
        boolean checked = false;
        switch (st) {
            case CHECKED:
                alpha = 1f;
                status = "đã check-in";
                checked = true;
                break;
            case MISSED:
                alpha = 0.5f;
                status = "bỏ qua";
                break;
            case BEFORE_START:
                alpha = 0.25f;
                status = "trước ngày bạn bắt đầu";
                break;
            case FUTURE:
                alpha = 0.8f;
                status = "chưa đến";
                break;
            default:
                alpha = 1f;
                status = "chưa check-in";
                break;
        }
        img.setImageResource(checked ? R.drawable.check_mark_2 : R.drawable.check_mark);
        img.setAlpha(alpha);
        tile.setStrokeColor(day == today ? DARK : ContextCompat.getColor(this, R.color.green_tile_stroke));
        tile.setStrokeWidth(dp(day == today ? 2 : 1));
        tile.setContentDescription(StreakStore.weekdayLabel(day) + " " + StreakStore.format(day) + ": " + status);
    }

    /** Cập nhật thanh tiến độ; trả về các thử thách vừa đạt mục tiêu ở lần này. */
    private List<Integer> bindChallenges(int currentStreak, int bestStreak, long today) {
        List<Integer> fresh = new ArrayList<>();
        // Huy hiệu "Khởi đầu suôn sẻ": mở ngay khi check-in lần đầu (đủ 1 ngày)
        if (!store.getDays().isEmpty() && store.unlock(STARTER)) {
            fresh.add(STARTER);
        }
        for (int i = 0; i < chalCount.length; i++) {
            int goal = chalGoal[i];
            // Cập nhật chữ "(n ngày)" theo mục tiêu thật
            View nameView = findViewById(chalName[i]);
            ((TextView) ((android.view.ViewGroup) nameView.getParent()).getChildAt(1))
                    .setText(" (" + goal + " ngày)");
            int progress = Math.min(challengeProgress(i, bestStreak), goal);
            ((TextView) findViewById(chalCount[i])).setText(progress + "/" + goal);
            LinearProgressIndicator bar = findViewById(chalBar[i]);
            bar.setMax(goal);
            bar.setProgress(progress);
            boolean done = progress >= goal;
            if (done && store.unlock(i)) {
                fresh.add(i);
            }
            findViewById(chalLock[i]).setVisibility(store.isUnlocked(i) ? View.INVISIBLE : View.VISIBLE);
        }
        return fresh;
    }

    private int challengeProgress(int i, int bestStreak) {
        if (chalHabit[i] == null) {
            return bestStreak; // thử thách kỉ lục: chuỗi check-in dài nhất
        }
        return store.challengeStreak(chalHabit[i], StreakStore.today()); // chuỗi của thói quen đó. TODO(DB)
    }

    private int goalOf(int i) {
        return i == STARTER ? STARTER_GOAL : chalGoal[i];
    }

    private String challengeName(int i) {
        if (i == STARTER) {
            return STARTER_NAME;
        }
        return ((TextView) findViewById(chalName[i])).getText().toString();
    }

    private void showUnlockDialog(List<Integer> fresh) {
        StringBuilder sb = new StringBuilder();
        for (int i : fresh) {
            sb.append("• ").append(challengeName(i)).append(" (").append(goalOf(i)).append(" ngày)\n");
        }
        new AlertDialog.Builder(this)
                .setTitle("Hoàn thành thử thách!")
                .setMessage(sb.toString().trim() + "\n\nHuy hiệu đã được thêm vào bảng huy hiệu của bạn.")
                .setPositiveButton("Tuyệt vời", (d, w) -> hsvBadges.post(() -> hsvBadges.fullScroll(View.FOCUS_RIGHT)))
                .show();
    }

    /** Bảng huy hiệu: chỉ hiện huy hiệu đã mở khóa, theo thứ tự mở. */
    private void buildBadgeBoard() {
        llBadges.removeAllViews();
        List<Integer> list = store.getUnlockedIndexes();
        if (list.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có huy hiệu nào.\nCheck-in hôm nay để nhận huy hiệu đầu tiên.");
            empty.setTextColor(0xFF6B7A55);
            empty.setTextSize(12);
            empty.setGravity(Gravity.CENTER_VERTICAL);
            empty.setMinHeight(dp(116));
            llBadges.addView(empty);
            return;
        }
        for (int idx : list) {
            llBadges.addView(makeBadge(idx));
        }
    }

    private View makeBadge(int idx) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(dp(86), LinearLayout.LayoutParams.WRAP_CONTENT);
        boxLp.setMarginEnd(dp(10));
        box.setLayoutParams(boxLp);

        MaterialCardView card = new MaterialCardView(this);
        card.setCardBackgroundColor(0xFFF3F6E2);
        card.setRadius(dp(18));
        card.setCardElevation(0);
        card.setStrokeColor(ContextCompat.getColor(this, R.color.green_card_stroke));
        card.setStrokeWidth(dp(1));
        ImageView iv = new ImageView(this);
        iv.setImageResource(badgeImg[idx % badgeImg.length]);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        iv.setPadding(dp(6), dp(6), dp(6), dp(6));
        iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        card.addView(iv, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT));
        box.addView(card, new LinearLayout.LayoutParams(dp(78), dp(78)));

        TextView name = new TextView(this);
        name.setText(challengeName(idx));
        name.setTextColor(DARK);
        name.setTextSize(11);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        nameLp.topMargin = dp(8);
        box.addView(name, nameLp);

        TextView sub = new TextView(this);
        sub.setText("(" + goalOf(idx) + " ngày)");
        sub.setTextColor(0xFF6B7A55);
        sub.setTextSize(10);
        sub.setGravity(Gravity.CENTER);
        box.addView(sub);

        box.setContentDescription("Huy hiệu " + challengeName(idx));
        return box;
    }

    // ------------------------------------------------------------------ tiện ích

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