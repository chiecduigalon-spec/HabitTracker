package vn.edu.hau.habit;

import android.os.Bundle;
import android.content.Intent;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

public class MainAiActivity  extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_ai_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        NavHelper.bind(this, R.id.nav_statistics, StatisticsActivity.class, true);
        NavHelper.bind(this, R.id.navHabit, MainHabitActivity.class, true);
        NavHelper.bind(this, R.id.btnCenterCapy, MainActivity.class, true);

        NavHelper.bind(this,R.id.navAi, MainAiActivity.class, false );
        NavHelper.bind(this, R.id.navProfile, AccountActivity.class, false);

        findViewById(R.id.btn_start_chat).setOnClickListener(v -> openChat(null, null));
        findViewById(R.id.btn_open_history).setOnClickListener(v ->
                startActivity(new Intent(this, AiHistoryActivity.class)));
        bindTopic(R.id.chip_sleep, "Gợi ý giúp tôi ngủ đúng giờ và ngủ ngon hơn.");
        bindTopic(R.id.chip_walk, "Gợi ý mục tiêu đi bộ phù hợp để tôi bắt đầu.");
        bindTopic(R.id.chip_water, "Tôi nên xây dựng thói quen uống nước thế nào?");
        bindTopic(R.id.chip_relax, "Gợi ý một thói quen thư giãn ngắn mỗi ngày.");
        bindTopic(R.id.chip_read, "Gợi ý cách tạo thói quen đọc sách mỗi ngày.");
        bindTopic(R.id.chip_exercise, "Gợi ý lịch tập thể dục nhẹ nhàng cho người mới.");
    }

    private void bindTopic(int viewId, String prompt) {
        View view = findViewById(viewId);
        if (view != null) view.setOnClickListener(v -> openChat(null, prompt));
    }

    private void openChat(String sessionId, String prompt) {
        Intent intent = new Intent(this, AiChatActivity.class);
        if (sessionId != null) intent.putExtra(AiChatActivity.EXTRA_SESSION_ID, sessionId);
        if (prompt != null) intent.putExtra(AiChatActivity.EXTRA_INITIAL_PROMPT, prompt);
        startActivity(intent);
    }


}
