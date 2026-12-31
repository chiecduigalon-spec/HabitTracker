package vn.edu.hau.habit;

import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import java.util.List;

public class AiHistoryActivity extends AppCompatActivity {
    private DatabaseHelper database;
    private String userId;
    private LinearLayout list;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_ai_history);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.layout_bottom_bar), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(0, 0, 0, bars.bottom);
            return insets;
        });
        userId = getSharedPreferences("auth_session", MODE_PRIVATE).getString("user_id", null);
        if (userId == null) { finish(); return; }
        database = new DatabaseHelper(this);
        list = findViewById(R.id.layout_history_list);
        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_new_chat).setOnClickListener(v -> startActivity(new Intent(this, AiChatActivity.class)));
        NavHelper.bind(this, R.id.nav_habit, MainHabitActivity.class, true);
        NavHelper.bind(this, R.id.nav_statistics, StatisticsActivity.class, true);
        NavHelper.bind(this, R.id.nav_ai, MainAiActivity.class, true);
        NavHelper.bind(this, R.id.nav_profile, AccountActivity.class, true);
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, true);
    }

    @Override protected void onResume() { super.onResume(); if (database != null && list != null) loadSessions(); }

    private void loadSessions() {
        list.removeAllViews();
        List<DatabaseHelper.ChatSessionRow> sessions = database.getChatSessions(userId);
        if (sessions.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("Chưa có cuộc trò chuyện nào.\nNhấn + Mới để bắt đầu chat với Capi nhé!");
            empty.setTextColor(getColor(R.color.text_primary));
            empty.setTextSize(16);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(36), dp(24), dp(36));
            list.addView(empty);
            return;
        }
        for (DatabaseHelper.ChatSessionRow session : sessions) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(10), dp(10), dp(10));
            row.setBackgroundResource(R.drawable.bg_ai_history_item);
            row.setClickable(true);
            row.setFocusable(true);
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(60));
            rp.bottomMargin = dp(12);
            row.setLayoutParams(rp);

            TextView title = new TextView(this);
            title.setText(session.title == null || session.title.trim().isEmpty() ? "Cuộc trò chuyện" : session.title);
            title.setTextColor(Color.WHITE);
            title.setTextSize(15);
            title.setMaxLines(2);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(title, new LinearLayout.LayoutParams(0, -2, 1));

            TextView delete = new TextView(this);
            delete.setText("Xóa");
            delete.setTextColor(getColor(R.color.green_card_mid));
            delete.setTextSize(14);
            delete.setPadding(dp(12), dp(8), dp(8), dp(8));
            row.addView(delete);

            row.setOnClickListener(v -> {
                Intent intent = new Intent(this, AiChatActivity.class);
                intent.putExtra(AiChatActivity.EXTRA_SESSION_ID, session.id);
                startActivity(intent);
            });
            delete.setOnClickListener(v -> new android.app.AlertDialog.Builder(this)
                    .setTitle("Xóa cuộc trò chuyện?")
                    .setMessage("Tin nhắn trong cuộc trò chuyện này cũng sẽ bị xóa.")
                    .setNegativeButton("Giữ lại", null)
                    .setPositiveButton("Xóa", (dialog, which) -> {
                        database.deleteChatSession(userId, session.id);
                        Toast.makeText(this, "Đã xóa cuộc trò chuyện", Toast.LENGTH_SHORT).show();
                        loadSessions();
                    }).show());
            list.addView(row);
        }
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + .5f); }
    @Override protected void onDestroy() { if (database != null) database.close(); super.onDestroy(); }
}
