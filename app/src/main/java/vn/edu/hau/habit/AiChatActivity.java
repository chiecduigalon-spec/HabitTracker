package vn.edu.hau.habit;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.widget.NestedScrollView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.text.Normalizer;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AiChatActivity extends AppCompatActivity {
    public static final String EXTRA_SESSION_ID = "chat_session_id";
    public static final String EXTRA_INITIAL_PROMPT = "chat_initial_prompt";
    private static final String MODEL = "gemini-3.5-flash-lite";
    private static final String FALLBACK_MODEL = "gemini-3.8-flash";
    private static String processApiKey;
    private static final String PLAN_MARKER = "[[HABIT_PLAN:";
    private static final String SYSTEM_INSTRUCTION = "Bạn là Capipii AI, trợ lý tiếng Việt của ứng dụng Habit & Wellness Tracker. " +
            "Phạm vi duy nhất: giúp người dùng lập kế hoạch và tạo mục tiêu thói quen phù hợp, đưa gợi ý tự chăm sóc lành mạnh. " +
            "Không chẩn đoán, kê thuốc, điều trị hoặc khẳng định thay thế bác sĩ; nếu bị hỏi việc y tế, nhắc người dùng hỏi chuyên gia y tế và chỉ gợi ý thói quen chung an toàn. " +
            "Nếu người dùng yêu cầu tạo/lập mục tiêu, hãy phân tích TẤT CẢ thói quen trong lời nhắn thành một kế hoạch. Trả lời tóm tắt dễ hiểu rồi thêm đúng một dòng cuối theo mẫu " +
            "[[HABIT_PLAN:{\"start_date\":\"YYYY-MM-DD\",\"habits\":[{\"title\":\"Uống nước\",\"description\":\"\",\"category\":\"Sức khỏe|Tinh thần|Học tập|Khác\",\"goal_type\":\"duration|quantity|done\",\"goal_value\":2000,\"unit\":\"ml|phút|km|bước|lần\",\"cadence_type\":\"daily|weekly\",\"weekdays_mask\":127}]}]]. " +
            "Dùng ngày hiện tại được gửi trong ngữ cảnh; nếu người dùng không chỉ rõ năm thì chọn lần xuất hiện tiếp theo của ngày đó. " +
            "Chuẩn hóa nước sang ml (2 lít=2000 ml), đọc sách sang phút, đi bộ giữ đơn vị km nếu người dùng nói km. Không tự đổi km thành bước. " +
            "Chỉ thêm dòng HABIT_PLAN khi người dùng thực sự yêu cầu tạo mục tiêu; hỏi lại nếu thiếu dữ liệu khiến kế hoạch không rõ. Không tạo thói quen từ câu hỏi thông thường.";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private DatabaseHelper database;
    private String userId;
    private String sessionId;
    private String apiKey;
    private LinearLayout messageList;
    private NestedScrollView chatScroll;
    private View emptyView;
    private EditText input;
    private ImageButton sendButton;
    private boolean busy;
    private boolean persistHistory = true;
    private final java.util.ArrayList<DatabaseHelper.ChatMessageRow> transientHistory = new java.util.ArrayList<>();

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_ai_chatnew);
        View root = findViewById(R.id.main);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        userId = getSharedPreferences("auth_session", MODE_PRIVATE).getString("user_id", null);
        if (userId == null) {
            Toast.makeText(this, "Vui lòng đăng nhập để dùng chat AI", Toast.LENGTH_LONG).show();
            finish();
            return;
        }
        database = new DatabaseHelper(this);
        persistHistory = getSharedPreferences("account_settings", MODE_PRIVATE).getBoolean("chat_history_" + userId, true);
        apiKey = processApiKey;
        if (apiKey == null || apiKey.isEmpty()) {
            apiKey = GeminiKeyStore.load(this);
            processApiKey = apiKey;
        }
        sessionId = persistHistory ? getIntent().getStringExtra(EXTRA_SESSION_ID) : null;
        messageList = findViewById(R.id.chat_messages);
        chatScroll = findViewById(R.id.scroll_chat);
        emptyView = findViewById(R.id.layout_empty_chat);
        input = findViewById(R.id.et_message);
        sendButton = findViewById(R.id.btn_send);

        findViewById(R.id.btn_back).setOnClickListener(v -> finish());
        findViewById(R.id.btn_history).setOnClickListener(v -> startActivity(new Intent(this, AiHistoryActivity.class)));
        findViewById(R.id.btn_api_key).setOnClickListener(v -> askForApiKey(""));
        sendButton.setOnClickListener(v -> sendCurrentMessage());
        input.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEND) { sendCurrentMessage(); return true; }
            return false;
        });

        if (sessionId != null) loadMessages();
        String initial = getIntent().getStringExtra(EXTRA_INITIAL_PROMPT);
        if (initial != null && !initial.trim().isEmpty()) {
            input.setText(initial);
            input.post(this::sendCurrentMessage);
        }
    }

    private void loadMessages() {
        List<DatabaseHelper.ChatMessageRow> rows = database.getChatMessages(sessionId);
        for (DatabaseHelper.ChatMessageRow row : rows) {
            renderMessage(row.role, row.content, row.proposedHabitJson, row.id, false);
        }
        updateEmptyState();
    }

    private void sendCurrentMessage() {
        if (busy) return;
        persistHistory = getSharedPreferences("account_settings", MODE_PRIVATE).getBoolean("chat_history_" + userId, true);
        if (!persistHistory) sessionId = null;
        String text = input.getText().toString().trim();
        if (text.isEmpty()) return;
        if (apiKey == null || apiKey.isEmpty()) { askForApiKey(text); return; }
        if (persistHistory && sessionId == null) {
            sessionId = database.createChatSession(userId, titleFrom(text));
        } else if (persistHistory && database.getChatMessages(sessionId).isEmpty()) {
            database.updateChatSessionTitle(sessionId, titleFrom(text));
        }

        input.setText("");
        hideKeyboard();
        if (persistHistory) database.addChatMessage(sessionId, "user", text, null);
        else transientHistory.add(new DatabaseHelper.ChatMessageRow("", "user", text, DatabaseHelper.nowDateTime(), null));
        renderMessage("user", text, null, null, true);
        updateEmptyState();
        setBusy(true);
        TextView pending = renderMessage("assistant", "Capi đang nghĩ một chút…", null, null, true);

        List<DatabaseHelper.ChatMessageRow> history = persistHistory ? database.getChatMessages(sessionId) : new java.util.ArrayList<>(transientHistory);
        executor.execute(() -> {
            String answer = null;
            String error = null;
            try { answer = requestGemini(history, apiKey); }
            catch (Exception e) { error = friendlyError(e); }
            final String result = answer;
            final String failure = error;
            runOnUiThread(() -> {
                messageList.removeView((View) pending.getParent());
                if (result != null) {
                    DraftParts parts = extractPlan(result);
                    String assistantText = parts.text.trim();
                    if (assistantText.isEmpty()) assistantText = "Mình đã chuẩn bị gợi ý cho bạn.";
                    String messageId = persistHistory ? database.addChatMessage(sessionId, "assistant", assistantText, parts.draftJson) : null;
                    if (!persistHistory) transientHistory.add(new DatabaseHelper.ChatMessageRow("", "assistant", assistantText, DatabaseHelper.nowDateTime(), parts.draftJson));
                    renderMessage("assistant", assistantText, parts.draftJson, messageId, true);
                } else {
                    renderMessage("assistant", failure, null, null, true);
                }
                setBusy(false);
                scrollToBottom();
            });
        });
    }

    private void askForApiKey(String firstPrompt) {
        EditText keyInput = new EditText(this);
        keyInput.setSingleLine(true);
        keyInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        keyInput.setHint("AIza…");
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        keyInput.setPadding(pad, pad / 2, pad, pad / 2);
        new AlertDialog.Builder(this)
                .setTitle(apiKey == null || apiKey.isEmpty() ? "Kết nối Gemini AI" : "Cập nhật Gemini API key")
                .setMessage("Nhập key mới từ Google AI Studio. Key sẽ được mã hóa trên thiết bị nên không cần nhập lại cho mỗi cuộc chat.")
                .setView(keyInput)
                .setNegativeButton("Để sau", (dialog, which) -> { })
                .setPositiveButton("Kết nối", (dialog, which) -> {
                    String entered = keyInput.getText().toString().trim();
                    if (entered.isEmpty()) {
                        Toast.makeText(this, "Bạn chưa nhập API key", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        GeminiKeyStore.save(this, entered);
                        apiKey = entered;
                        processApiKey = entered;
                        Toast.makeText(this, "API key đã lưu trên thiết bị", Toast.LENGTH_SHORT).show();
                        if (firstPrompt != null && !firstPrompt.trim().isEmpty()) {
                            input.setText(firstPrompt);
                            sendCurrentMessage();
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, "Không lưu được API key trên thiết bị", Toast.LENGTH_LONG).show();
                    }
                }).show();
    }

    private String requestGemini(List<DatabaseHelper.ChatMessageRow> history, String key) throws Exception {
        GeminiHttpException lastUnavailable = null;
        String[] models = {MODEL, FALLBACK_MODEL};
        for (String model : models) {
            for (int attempt = 0; attempt < 2; attempt++) {
                try {
                    return requestGeminiOnce(history, key, model);
                } catch (GeminiHttpException e) {
                    if (e.statusCode == 429) throw e;
                    if (e.statusCode != 503 && e.statusCode != 404) throw e;
                    lastUnavailable = e;
                    if (attempt == 0) Thread.sleep(900);
                }
            }
        }
        throw lastUnavailable == null ? new Exception("Gemini tạm thời không khả dụng.") : lastUnavailable;
    }

    private String requestGeminiOnce(List<DatabaseHelper.ChatMessageRow> history, String key, String model) throws Exception {
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        StringBuilder transcript = new StringBuilder("Ngày hiện tại trên thiết bị: ").append(today)
                .append(". Hãy dùng ngày này để chuẩn hóa ngày người dùng yêu cầu.\nHội thoại trước đây:\n");
        for (DatabaseHelper.ChatMessageRow row : history) {
            transcript.append("user".equals(row.role) ? "Người dùng: " : "Capi: ")
                    .append(row.content).append('\n');
        }
        JSONObject body = new JSONObject();
        body.put("model", model);
        body.put("system_instruction", SYSTEM_INSTRUCTION);
        body.put("input", transcript.toString());
        body.put("store", false);
        body.put("generation_config", new JSONObject().put("max_output_tokens", 700));

        HttpURLConnection connection = (HttpURLConnection) new URL("https://generativelanguage.googleapis.com/v1beta/interactions").openConnection();
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(45000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setRequestProperty("x-goog-api-key", key);
        connection.setRequestProperty("Api-Revision", "2026-05-20");
        try (OutputStream out = connection.getOutputStream()) {
            out.write(body.toString().getBytes(StandardCharsets.UTF_8));
        }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
        String responseText = readAll(stream);
        connection.disconnect();
        JSONObject response;
        try { response = new JSONObject(responseText); }
        catch (Exception parseError) {
            if (status < 200 || status >= 300) throw new GeminiHttpException(status, "HTTP " + status);
            throw parseError;
        }
        if (status < 200 || status >= 300) {
            String detail = response.optJSONObject("error") == null ? "" : response.optJSONObject("error").optString("message", "");
            throw new GeminiHttpException(status, "HTTP " + status + (detail.isEmpty() ? "" : ": " + detail));
        }
        String answer = response.optString("output_text", "").trim();
        if (answer.isEmpty()) answer = collectText(response.optJSONArray("output"));
        if (answer.isEmpty()) answer = collectText(response.optJSONArray("steps"));
        if (answer.isEmpty()) throw new Exception("Gemini không trả về nội dung văn bản.");
        return answer;
    }

    private static String collectText(JSONArray output) {
        if (output == null) return "";
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < output.length(); i++) {
            Object item = output.opt(i);
            if (item instanceof JSONObject) collectText((JSONObject) item, text);
        }
        return text.toString().trim();
    }

    private static void collectText(JSONObject object, StringBuilder result) {
        if (object.has("text") && object.opt("text") instanceof String) {
            result.append(object.optString("text"));
            return;
        }
        JSONArray names = object.names();
        if (names == null) return;
        for (int i = 0; i < names.length(); i++) {
            Object value = object.opt(names.optString(i));
            if (value instanceof JSONObject) collectText((JSONObject) value, result);
            else if (value instanceof JSONArray) {
                JSONArray array = (JSONArray) value;
                for (int j = 0; j < array.length(); j++) if (array.opt(j) instanceof JSONObject) collectText((JSONObject) array.opt(j), result);
            }
        }
    }

    private TextView renderMessage(String role, String text, String draftJson, String messageId, boolean scroll) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity("user".equals(role) ? Gravity.END : Gravity.START);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, -2);
        rowParams.setMargins(0, 0, 0, dp(12));
        row.setLayoutParams(rowParams);

        TextView bubble = new TextView(this);
        bubble.setText(text);
        bubble.setTextSize(14);
        bubble.setTextColor(Color.WHITE);
        bubble.setPadding(dp(16), dp(11), dp(16), dp(11));
        bubble.setMaxWidth(dp(300));
        bubble.setBackgroundResource("user".equals(role) ? R.drawable.bg_ai_msg_user : R.drawable.bg_ai_msg_bot);
        if (!"user".equals(role)) bubble.setTextColor(getColor(R.color.text_primary));
        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(-2, -2);
        bubbleParams.setMargins("user".equals(role) ? dp(48) : dp(8), 0, "user".equals(role) ? dp(8) : dp(28), 0);
        row.addView(bubble, bubbleParams);

        if (draftJson != null && !draftJson.isEmpty()) addPlanCard(row, draftJson, messageId);
        messageList.addView(row);
        if (scroll) scrollToBottom();
        return bubble;
    }

    private void addPlanCard(LinearLayout parent, String json, String messageId) {
        try {
            JSONObject plan = new JSONObject(json);
            JSONArray habits = plan.optJSONArray("habits");
            if (habits == null || habits.length() == 0) return;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(16), dp(14), dp(16), dp(14));
            card.setBackgroundResource(R.drawable.bg_ai_draft_card);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.setMargins(dp(40), dp(10), dp(8), 0);
            card.setLayoutParams(cp);
            TextView heading = new TextView(this);
            heading.setText("Kế hoạch thói quen • " + habits.length() + " mục tiêu"); heading.setTextSize(17); heading.setTextColor(getColor(R.color.text_primary)); heading.setTypeface(null, 1);
            TextView details = new TextView(this);
            StringBuilder summary = new StringBuilder("Bắt đầu: ").append(plan.optString("start_date", "Hôm nay"));
            for (int i = 0; i < habits.length(); i++) {
                JSONObject habit = habits.optJSONObject(i);
                if (habit == null) continue;
                summary.append("\n• ").append(habit.optString("title", "Thói quen mới"))
                        .append(" — ").append(habit.optString("goal_value", "1"))
                        .append(" ").append(habit.optString("unit", "lần"));
            }
            details.setText(summary.toString());
            details.setTextColor(getColor(R.color.text_primary)); details.setPadding(0, dp(8), 0, dp(10));
            TextView confirm = new TextView(this);
            confirm.setText("Xác nhận tạo cả " + habits.length() + " mục tiêu"); confirm.setGravity(Gravity.CENTER); confirm.setTextColor(Color.WHITE); confirm.setPadding(dp(14), dp(10), dp(14), dp(10));
            confirm.setBackgroundResource(R.drawable.bg_ai_btn_history);
            card.addView(heading); card.addView(details); card.addView(confirm);
            confirm.setOnClickListener(v -> confirmHabitPlan(plan, messageId, confirm));
            parent.addView(card);
        } catch (Exception ignored) { }
    }

    private void confirmHabitPlan(JSONObject plan, String messageId, TextView button) {
        JSONArray habits = plan.optJSONArray("habits");
        if (habits == null || habits.length() == 0) return;
        new AlertDialog.Builder(this).setTitle("Cập nhật mục tiêu thói quen?")
                .setMessage("AI sẽ cập nhật mục tiêu cho các thói quen đang có. Không tạo thêm thói quen mới.")
                .setNegativeButton("Hủy", null)
                .setPositiveButton("Cập nhật mục tiêu", (dialog, which) -> {
                    android.database.sqlite.SQLiteDatabase db = database.getWritableDatabase();
                    int updated = 0;
                    int newWater = -1, newReading = -1, newWalking = -1;
                    db.beginTransaction();
                    try {
                        java.util.List<DatabaseHelper.HabitRow> existing = database.getHabitsForUser(userId);
                        for (int i = 0; i < habits.length(); i++) {
                            JSONObject item = habits.optJSONObject(i);
                            if (item == null) continue;
                            String title = item.optString("title", "").trim();
                            if (title.isEmpty()) continue;
                            String normalized = normalizeHabitName(title);
                            String unit = normalizeHabitName(item.optString("unit", ""));
                            double value = item.optDouble("goal_value", 0);
                            if (value <= 0) continue;

                            String coreKey = coreKeyForHabitName(normalized);

                            if (coreKey != null) {
                                double goal = value;
                                if ("water".equals(coreKey)) {
                                    if (unit.equals("lit") || unit.equals("l") || unit.equals("litru")) goal *= 1000;
                                } else if ("reading".equals(coreKey)) {
                                    if (unit.equals("giay") || unit.equals("second")) goal /= 60.0;
                                } else {
                                    if (unit.equals("km")) goal *= 2000.0;
                                    else if (unit.equals("m") || unit.equals("met")) goal *= 2.0;
                                }
                                String coreId = DatabaseHelper.coreHabitId(userId, coreKey);
                                if (database.updateHabitGoal(userId, coreId, Math.max(1, Math.round(goal)))) {
                                    updated++;
                                    if ("water".equals(coreKey)) newWater = (int) Math.round(goal);
                                    else if ("reading".equals(coreKey)) newReading = (int) Math.round(goal);
                                    else newWalking = (int) Math.round(goal);
                                    for (DatabaseHelper.HabitRow row : existing) {
                                        if (coreKey.equals(coreKeyForHabitName(normalizeHabitName(row.title)))) {
                                            database.setHabitStatus(userId, row.id, "archived");
                                        }
                                    }
                                }
                                continue;
                            }

                            DatabaseHelper.HabitRow match = null;
                            for (DatabaseHelper.HabitRow row : existing) {
                                String oldName = normalizeHabitName(row.title);
                                if (oldName.equals(normalized) || (Math.min(oldName.length(), normalized.length()) >= 4 &&
                                        (oldName.startsWith(normalized) || normalized.startsWith(oldName)))) {
                                    match = row;
                                    break;
                                }
                            }
                            if (match != null && database.updateHabitGoal(userId, match.id, value)) updated++;
                        }
                        if (messageId != null && updated > 0) {
                            android.content.ContentValues values = new android.content.ContentValues();
                            values.put("user_confirmed_at", DatabaseHelper.nowDateTime());
                            db.update(DatabaseHelper.TABLE_CHAT_MESSAGE, values, "message_id=?", new String[]{messageId});
                        }
                        db.setTransactionSuccessful();
                    } catch (Exception e) {
                        Toast.makeText(this, "Chưa cập nhật được mục tiêu: " + e.getMessage(), Toast.LENGTH_LONG).show();
                        return;
                    } finally {
                        db.endTransaction();
                    }
                    if (updated == 0) {
                        Toast.makeText(this, "Không tìm thấy thói quen phù hợp để cập nhật. Không có mục mới nào được tạo.", Toast.LENGTH_LONG).show();
                        return;
                    }
                    String suffix = userId;
                    android.content.SharedPreferences.Editor prefs = getSharedPreferences("habit_goals", MODE_PRIVATE).edit();
                    if (newWater > 0) prefs.putInt(suffix + "_water_goal", newWater);
                    if (newReading > 0) prefs.putInt(suffix + "_reading_goal", newReading);
                    if (newWalking > 0) prefs.putInt(suffix + "_walking_goal", newWalking);
                    prefs.apply();
                    button.setText("Đã cập nhật " + updated + " mục tiêu ✓"); button.setEnabled(false);
                    Toast.makeText(this, "Đã cập nhật " + updated + " mục tiêu thói quen đang có", Toast.LENGTH_SHORT).show();
                }).show();
    }

    private static String normalizeHabitName(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "").replaceAll("[^a-z0-9]+", "").trim();
    }

    private static String coreKeyForHabitName(String normalized) {
        if (normalized.contains("nuoc") || normalized.contains("water")) return "water";
        if (normalized.contains("sach") || normalized.contains("reading") || normalized.contains("book")) return "reading";
        if (normalized.startsWith("ibo") || normalized.startsWith("dibo") || normalized.contains("walking") || normalized.equals("walk")) return "walking";
        return null;
    }

    private void updateEmptyState() {
        boolean empty = messageList.getChildCount() == 0;
        emptyView.setVisibility(empty ? View.VISIBLE : View.GONE);
        chatScroll.setVisibility(empty ? View.GONE : View.VISIBLE);
    }

    private void setBusy(boolean value) {
        busy = value;
        sendButton.setEnabled(!value);
        input.setEnabled(!value);
        sendButton.setAlpha(value ? .55f : 1f);
    }

    private void scrollToBottom() {
        chatScroll.post(() -> chatScroll.fullScroll(View.FOCUS_DOWN));
    }

    private void hideKeyboard() {
        InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + .5f); }
    private static String titleFrom(String text) { return text.length() > 70 ? text.substring(0, 67) + "…" : text; }

    private static String friendlyError(Exception e) {
        if (e instanceof GeminiHttpException && ((GeminiHttpException) e).statusCode == 404) {
            return "Gemini API báo model không khả dụng với key này. Hãy cập nhật app hoặc kiểm tra model được bật trong AI Studio.";
        }
        if (e instanceof GeminiHttpException && ((GeminiHttpException) e).statusCode == 503) {
            return "Gemini đang quá tải ở các model miễn phí. Ứng dụng đã tự thử lại và chuyển model; bạn thử lại sau ít phút nhé.";
        }
        String message = e.getMessage() == null ? "" : e.getMessage();
        if (message.contains("HTTP 401") || message.contains("HTTP 403")) return "API key chưa hợp lệ hoặc tài khoản chưa được cấp quyền Gemini. Hãy kiểm tra key trong Google AI Studio.";
        if (message.contains("HTTP 429")) return "Gemini đang giới hạn số lượt miễn phí. Bạn thử lại sau nhé.";
        if (message.contains("HTTP 400")) return "Gemini từ chối yêu cầu. Hãy thử viết câu ngắn gọn hơn.";
        if (message.contains("Unable to resolve host") || message.contains("Failed to connect")) return "Không có kết nối Internet. Kiểm tra mạng rồi thử lại.";
        return "Capi chưa gửi được câu trả lời. " + message;
    }

    private static String readAll(InputStream input) throws Exception {
        if (input == null) return "{}";
        StringBuilder text = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8))) {
            String line; while ((line = reader.readLine()) != null) text.append(line);
        }
        return text.toString();
    }

    private static class GeminiHttpException extends Exception {
        final int statusCode;
        GeminiHttpException(int statusCode, String message) { super(message); this.statusCode = statusCode; }
    }

    private static class DraftParts { String text; String draftJson; }
    private static DraftParts extractPlan(String response) {
        DraftParts parts = new DraftParts();
        parts.text = response;
        int start = response.lastIndexOf(PLAN_MARKER);
        if (start < 0) return parts;
        int end = response.indexOf("]]", start);
        if (end < 0) return parts;
        String candidate = response.substring(start + PLAN_MARKER.length(), end).trim();
        try {
            JSONObject draft = new JSONObject(candidate);
            JSONArray habits = draft.optJSONArray("habits");
            if (habits == null || habits.length() == 0) return parts;
            parts.draftJson = draft.toString();
            parts.text = (response.substring(0, start) + response.substring(end + 2)).trim();
        } catch (Exception ignored) { }
        return parts;
    }

    private static String validDate(String date) {
        try {
            SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
            format.setLenient(false);
            Date parsed = format.parse(date);
            return parsed == null ? null : format.format(parsed);
        } catch (Exception e) { return null; }
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        if (database != null) database.close();
        super.onDestroy();
    }
}





