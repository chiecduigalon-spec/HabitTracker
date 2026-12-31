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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;


public class StreakActivity extends AppCompatActivity {

    private static final int PRIMARY = 0xFF3F6212;
    private static final int DARK = 0xFF2B4A10;
    private static final int WHITE = 0xFFFFFFFF;

    // 7 ô ngày T2..CN
    private final int[] dayIds = {R.id.imgDay1, R.id.imgDay2, R.id.imgDay3, R.id.imgDay4,
            R.id.imgDay5, R.id.imgDay6, R.id.imgDay7};

    // ---- 5 thử thách: kỉ lục, uống nước, đọc sách, ngủ sớm, đi bộ
    private final int[] chalName = {R.id.tvChalName1, R.id.tvChalName2, R.id.tvChalName3,
            R.id.tvChalName4, R.id.tvChalName5};
    private final int[] chalCount = {R.id.tvChalCount1, R.id.tvChalCount2, R.id.tvChalCount3,
            R.id.tvChalCount4, R.id.tvChalCount5};
    private final int[] chalBar = {R.id.pbChal1, R.id.pbChal2, R.id.pbChal3, R.id.pbChal4,
            R.id.pbChal5};
    private final int[] chalLock = {R.id.imgChalLock1, R.id.imgChalLock2, R.id.imgChalLock3,
            R.id.imgChalLock4, R.id.imgChalLock5};
    /** Mục tiêu (số ngày) của từng thử thách. */
    private final int[] chalGoal = {20, 10, 7, 5, 10};
    /** Huy hiệu mở đầu: chỉ cần check-in 1 ngày. Không có thẻ thử thách, chỉ số = 7. */
    private static final int STARTER = 7;
    private static final String STARTER_NAME = "Khởi đầu suôn sẻ";
    private static final int STARTER_GOAL = 1;
    /**
     * Khóa thử thách: null = chuỗi check-in dài nhất (thử thách kỉ lục); còn lại = số ngày hoàn thành
     * thói quen đó. Tiến độ = chuỗi ngày liên tiếp hoàn thành thói quen đó (StreakStore lấy từ màn Thói quen / CSDL).
     */
    private final String[] chalHabit = {null, "water", "book", "sleep", "walk"};
    /** Ảnh huy hiệu cho từng thử thách (có 5 ảnh, dùng lại theo vòng). */
    private final int[] badgeImg = {R.drawable.huy_hieu_1, R.drawable.huy_hieu_2, R.drawable.huy_hieu_4,
            R.drawable.huy_hieu_5, R.drawable.huy_hieu_1, R.drawable.huy_hieu_2, R.drawable.huy_hieu_4,
            R.drawable.huy_hieu_3};

    /** Thử thách của thói quen tự tạo: chuỗi 7 ngày đến hạn liên tiếp. */
    private static final int CUSTOM_GOAL = 7;
    /** Thẻ thử thách tự thêm cho thói quen tự tạo (vẽ lại mỗi lần refreshUi). */
    private final List<View> customCards = new ArrayList<>();
    private final Map<Integer, StreakStore.CustomHabit> customByIdx = new HashMap<>();
    private LinearLayout challengeList;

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
        // Khung chứa các thẻ thử thách (con duy nhất của ScrollView): thẻ cho thói quen tự tạo được thêm vào cuối
        challengeList = (LinearLayout) ((android.widget.ScrollView) findViewById(R.id.scrollChallenges)).getChildAt(0);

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
        NavHelper.bind(this, R.id.navAi, MainAiActivity.class, true);
        NavHelper.bind(this, R.id.navProfile, AccountActivity.class, false);
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, true);

        findViewById(R.id.btnBell).setOnClickListener(v ->
                Toast.makeText(this, "Thông báo", Toast.LENGTH_SHORT).show());

        // Chạm vào từng ô ngày
        for (int i = 0; i < dayIds.length; i++) {
            final int index = i;
            View tile = (View) findViewById(dayIds[i]).getParent().getParent();
            tile.setOnClickListener(v -> onDayClicked(index));
        }
        btnCheckIn.setOnClickListener(v -> Toast.makeText(this,
                "Check-in tự động khi bạn đăng nhập mỗi ngày", Toast.LENGTH_SHORT).show());

        // Công cụ thử nghiệm: nhấn giữ chữ "Day"
        tvDay.setOnLongClickListener(v -> {
            showDevMenu();
            return true;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Tự động check-in: chỉ cần đăng nhập và mở app trong ngày là được tính, không cần bấm nút.
        boolean fresh = store.hasUser() && store.checkInToday(StreakStore.today());
        refreshUi(); // tính lại ngày giờ mỗi lần quay lại (kể cả qua nửa đêm / sang tuần mới)
        if (fresh) {
            showCongrats();
        }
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
                Toast.makeText(this, "Hãy đăng nhập để được check-in tự động", Toast.LENGTH_SHORT).show();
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

    /** Mở màn chúc mừng với số "Day" hiện tại (gọi sau lần check-in tự động đầu tiên trong ngày). */
    private void showCongrats() {
        int streak = StreakStore.currentStreak(store.getDays(), StreakStore.today());
        Intent intent = new Intent(this, CongratulationActivity.class);
        intent.putExtra(CongratulationActivity.EXTRA_DAY, Math.max(1, streak));
        startActivity(intent);
    }

    private void showDevMenu() {
        new AlertDialog.Builder(this)
                .setTitle("Công cụ thử nghiệm")
                .setItems(new String[]{
                        "Nạp mẫu: chuỗi check-in 12 ngày (kết thúc hôm qua)",
                        "Nạp mẫu: chuỗi check-in 19 ngày (check-in 1 lần nữa để mở huy hiệu kỉ lục)",
                        "Xóa check-in và huy hiệu (như tài khoản mới)"}, (d, which) -> {
                    long today = StreakStore.today();
                    if (which == 0) {
                        store.loadDemo(today, 12);
                    } else if (which == 1) {
                        store.loadDemo(today, 19);
                    } else {
                        store.clearAll();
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
            note = "Đã tự động check-in khi bạn đăng nhập hôm nay. Hẹn gặp lại vào ngày mai!";
        } else {
            note = "Đăng nhập mỗi ngày, hệ thống tự check-in và giữ chuỗi cho bạn.";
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
            btnCheckIn.setText("Đã tự động check-in hôm nay");
            btnCheckIn.setTextColor(0xFF4A5A38);
            btnCheckIn.setBackground(pill(0xFFE4EBCB, 20, 0));
            btnCheckIn.setEnabled(false);
        } else {
            btnCheckIn.setText("Đăng nhập để check-in tự động");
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
        bindCustomChallenges(fresh, today);
        return fresh;
    }

    /** Mỗi thói quen tự tạo ở màn Thói quen = một thẻ thử thách ở cuối danh sách (tự thêm / tự bớt khi tạo / xóa). */
    private void bindCustomChallenges(List<Integer> fresh, long today) {
        for (View v : customCards) {
            challengeList.removeView(v);
        }
        customCards.clear();
        customByIdx.clear();
        for (StreakStore.CustomHabit h : store.getCustomHabits()) {
            int idx = h.badgeIndex();
            customByIdx.put(idx, h);
            int progress = Math.min(store.challengeStreak(h.key, today), CUSTOM_GOAL);
            if (progress >= CUSTOM_GOAL && store.unlock(idx)) {
                fresh.add(idx);
            }
            View card = makeChallengeCard(h.title, progress, store.isUnlocked(idx));
            challengeList.addView(card);
            customCards.add(card);
        }
    }

    /** Thẻ thử thách vẽ bằng code, cùng kiểu với các thẻ trong XML. */
    private View makeChallengeCard(String title, int progress, boolean unlocked) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cardLp.bottomMargin = dp(10);
        card.setLayoutParams(cardLp);
        card.setCardBackgroundColor(ContextCompat.getColor(this, R.color.green_card));
        card.setRadius(dp(12));
        card.setCardElevation(0);
        card.setStrokeColor(ContextCompat.getColor(this, R.color.green_card_stroke));
        card.setStrokeWidth(dp(1));

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(12), dp(12), dp(12), dp(12));
        card.addView(col, new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));

        int green = ContextCompat.getColor(this, R.color.green_dark);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        col.addView(row, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView name = new TextView(this);
        name.setText(title);
        name.setTextColor(green);
        name.setTextSize(12);
        name.setTypeface(null, android.graphics.Typeface.BOLD);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setMaxWidth(dp(170));
        row.addView(name);

        TextView goalText = new TextView(this);
        goalText.setText(" (" + CUSTOM_GOAL + " ngày)");
        goalText.setTextColor(green);
        goalText.setTextSize(12);
        row.addView(goalText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView count = new TextView(this);
        count.setText(progress + "/" + CUSTOM_GOAL);
        count.setTextColor(green);
        count.setTextSize(11);
        row.addView(count);

        ImageView lock = new ImageView(this);
        lock.setImageResource(R.drawable.ic_lock);
        lock.setContentDescription("Chưa mở khóa");
        lock.setVisibility(unlocked ? View.INVISIBLE : View.VISIBLE);
        LinearLayout.LayoutParams lockLp = new LinearLayout.LayoutParams(dp(14), dp(14));
        lockLp.setMarginStart(dp(4));
        row.addView(lock, lockLp);

        LinearProgressIndicator bar = new LinearProgressIndicator(this);
        bar.setMax(CUSTOM_GOAL);
        bar.setProgress(progress);
        bar.setIndicatorColor(green);
        bar.setTrackColor(WHITE);
        bar.setTrackCornerRadius(dp(5));
        bar.setTrackThickness(dp(10));
        LinearLayout.LayoutParams barLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        barLp.topMargin = dp(8);
        col.addView(bar, barLp);
        return card;
    }

    private int challengeProgress(int i, int bestStreak) {
        if (chalHabit[i] == null) {
            return bestStreak; // thử thách kỉ lục: chuỗi check-in dài nhất
        }
        return store.challengeStreak(chalHabit[i], StreakStore.today()); // chuỗi của thói quen đó (từ CSDL)
    }

    private int goalOf(int i) {
        if (customByIdx.containsKey(i)) {
            return CUSTOM_GOAL;
        }
        return i == STARTER ? STARTER_GOAL : chalGoal[i];
    }

    private String challengeName(int i) {
        if (i == STARTER) {
            return STARTER_NAME;
        }
        if (customByIdx.containsKey(i)) {
            return customByIdx.get(i).title;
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
            empty.setText("Chưa có huy hiệu nào.\nĐăng nhập hôm nay để nhận huy hiệu đầu tiên.");
            empty.setTextColor(0xFF6B7A55);
            empty.setTextSize(12);
            empty.setGravity(Gravity.CENTER_VERTICAL);
            empty.setMinHeight(dp(116));
            llBadges.addView(empty);
            return;
        }
        for (int idx : list) {
            boolean valid = idx == STARTER || (idx >= 0 && idx < chalCount.length)
                    || customByIdx.containsKey(idx);
            if (!valid) {
                continue; // huy hiệu của thử thách đã bỏ / thói quen đã xóa
            }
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