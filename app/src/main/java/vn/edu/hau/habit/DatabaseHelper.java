package vn.edu.hau.habit;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "habit.db";
    private static final int DATABASE_VERSION = 1;

    // Tên 8 bảng theo thiết kế ERD
    public static final String TABLE_USER = "users";
    public static final String TABLE_HABIT = "habits";
    public static final String TABLE_CHECK_IN = "harbitLog";
    public static final String TABLE_REMINDER = "reminder";
    public static final String TABLE_MOOD_ENTRY = "moods";
    public static final String TABLE_JOURNAL_ENTRY = "journals";
    public static final String TABLE_CHAT_SESSION = "chatSessions";
    public static final String TABLE_CHAT_MESSAGE = "chatMessages";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    // Bắt buộc bật khóa ngoại trong SQLite
    @Override
    public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE_USER + " (" +
                "user_id TEXT PRIMARY KEY, " +
                "email TEXT UNIQUE NOT NULL, " +
                "display_name TEXT, " +
                "timezone TEXT, " +
                "created_at DATETIME NOT NULL, " +
                "updated_at DATETIME, " +
                "status TEXT NOT NULL" +
                ");");

        db.execSQL("CREATE TABLE " + TABLE_HABIT + " (" +
                "habit_id TEXT PRIMARY KEY, " +
                "user_id TEXT NOT NULL, " +
                "title TEXT NOT NULL, " +
                "description TEXT, " +
                "category TEXT, " +
                "goal_type TEXT, " +
                "goal_value REAL, " +
                "unit TEXT, " +
                "start_date DATE, " +
                "end_date DATE, " +
                "cadence_type TEXT, " +
                "weekdays_mask INTEGER, " +
                "status TEXT, " + // active / paused / archived
                "created_at DATETIME, " +
                "updated_at DATETIME, " +
                "archived_at DATETIME, " +
                "FOREIGN KEY(user_id) REFERENCES " + TABLE_USER + "(user_id) ON DELETE CASCADE" +
                ");");

        db.execSQL("CREATE TABLE " + TABLE_CHECK_IN + " (" +
                "checkin_id TEXT PRIMARY KEY, " +
                "habit_id TEXT NOT NULL, " +
                "local_date DATE NOT NULL, " +
                "completed_at DATETIME NOT NULL, " +
                "value REAL, " +
                "note TEXT, " +
                "created_at DATETIME, " +
                "UNIQUE(habit_id, local_date), " +
                "FOREIGN KEY(habit_id) REFERENCES " + TABLE_HABIT + "(habit_id) ON DELETE CASCADE" +
                ");");

        db.execSQL("CREATE TABLE " + TABLE_REMINDER + " (" +
                "reminder_id TEXT PRIMARY KEY, " +
                "habit_id TEXT NOT NULL, " +
                "local_time TIME NOT NULL, " +
                "weekdays_mask INTEGER, " +
                "enabled BOOLEAN, " +
                "notification_id INTEGER UNIQUE, " +
                "created_at DATETIME, " +
                "updated_at DATETIME, " +
                "FOREIGN KEY(habit_id) REFERENCES " + TABLE_HABIT + "(habit_id) ON DELETE CASCADE" +
                ");");

        db.execSQL("CREATE TABLE " + TABLE_MOOD_ENTRY + " (" +
                "mood_id TEXT PRIMARY KEY, " +
                "user_id TEXT NOT NULL, " +
                "mood_code TEXT NOT NULL, " +
                "intensity INTEGER, " +
                "note TEXT, " +
                "logged_at DATETIME NOT NULL, " +
                "created_at DATETIME, " +
                "FOREIGN KEY(user_id) REFERENCES " + TABLE_USER + "(user_id) ON DELETE CASCADE" +
                ");");

        db.execSQL("CREATE TABLE " + TABLE_JOURNAL_ENTRY + " (" +
                "journal_id TEXT PRIMARY KEY, " +
                "user_id TEXT NOT NULL, " +
                "title TEXT, " +
                "body TEXT NOT NULL, " +
                "entry_date DATE, " +
                "created_at DATETIME, " +
                "updated_at DATETIME, " +
                "FOREIGN KEY(user_id) REFERENCES " + TABLE_USER + "(user_id) ON DELETE CASCADE" +
                ");");

        db.execSQL("CREATE TABLE " + TABLE_CHAT_SESSION + " (" +
                "session_id TEXT PRIMARY KEY, " +
                "user_id TEXT NOT NULL, " +
                "title TEXT, " +
                "started_at DATETIME, " +
                "updated_at DATETIME, " +
                "deleted_at DATETIME, " +
                "FOREIGN KEY(user_id) REFERENCES " + TABLE_USER + "(user_id) ON DELETE CASCADE" +
                ");");

        db.execSQL("CREATE TABLE " + TABLE_CHAT_MESSAGE + " (" +
                "message_id TEXT PRIMARY KEY, " +
                "session_id TEXT NOT NULL, " +
                "role TEXT NOT NULL CHECK(role IN ('user', 'assistant', 'system')), " +
                "content TEXT NOT NULL, " +
                "sent_at DATETIME NOT NULL, " +
                "safety_flag TEXT, " +
                "proposed_habit_json TEXT, " +
                "user_confirmed_at DATETIME, " +
                "FOREIGN KEY(session_id) REFERENCES " + TABLE_CHAT_SESSION + "(session_id) ON DELETE CASCADE" +
                ");");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CHAT_MESSAGE);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CHAT_SESSION);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_JOURNAL_ENTRY);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_MOOD_ENTRY);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_REMINDER);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_CHECK_IN);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_HABIT);
        db.execSQL("DROP TABLE IF EXISTS " + TABLE_USER);
        onCreate(db);
    }

    // ==================== TIỆN ÍCH ====================

    public static String newId() {
        return UUID.randomUUID().toString();
    }

    public static String nowDateTime() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(new Date());
    }

    // ==================== CÁC HÀM THAO TÁC MẪU ====================

    // 1. Tạo USER mới (trả về user_id)
    public String insertUser(String email, String displayName, String timezone) {
        SQLiteDatabase db = getWritableDatabase();
        String userId = newId();
        ContentValues cv = new ContentValues();
        cv.put("user_id", userId);
        cv.put("email", email);
        cv.put("display_name", displayName);
        cv.put("timezone", timezone);
        cv.put("created_at", nowDateTime());
        cv.put("status", "active");
        db.insert(TABLE_USER, null, cv);
        return userId;
    }

    // 2. Tạo HABIT mới
    public String insertHabit(String userId, String title, String category,
                              String goalType, Double goalValue, String unit,
                              String startDate, String cadenceType, int weekdaysMask) {
        SQLiteDatabase db = getWritableDatabase();
        String habitId = newId();
        String now = nowDateTime();
        ContentValues cv = new ContentValues();
        cv.put("habit_id", habitId);
        cv.put("user_id", userId);
        cv.put("title", title);
        cv.put("category", category);
        cv.put("goal_type", goalType);
        if (goalValue != null) cv.put("goal_value", goalValue);
        cv.put("unit", unit);
        cv.put("start_date", startDate);
        cv.put("cadence_type", cadenceType);
        cv.put("weekdays_mask", weekdaysMask);
        cv.put("status", "active");
        cv.put("created_at", now);
        cv.put("updated_at", now);
        db.insert(TABLE_HABIT, null, cv);
        return habitId;
    }

    // 3. Ghi nhận hoàn thành HABIT trong ngày (CHECK_IN)
    public void upsertCheckIn(String habitId, String localDate, Double value, String note) {
        SQLiteDatabase db = getWritableDatabase();
        String now = nowDateTime();
        ContentValues cv = new ContentValues();
        cv.put("checkin_id", newId());
        cv.put("habit_id", habitId);
        cv.put("local_date", localDate);
        cv.put("completed_at", now);
        if (value != null) cv.put("value", value);
        cv.put("note", note);
        cv.put("created_at", now);
        db.insertWithOnConflict(TABLE_CHECK_IN, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
    }

    // 4. Đếm số habit đã check-in của 1 user trong 1 ngày
    public int getCheckInCountByDate(String userId, String localDate) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT COUNT(*) FROM " + TABLE_CHECK_IN + " ci " +
                        "INNER JOIN " + TABLE_HABIT + " h ON ci.habit_id = h.habit_id " +
                        "WHERE h.user_id = ? AND ci.local_date = ?",
                new String[]{userId, localDate}
        );
        int count = 0;
        if (c.moveToFirst()) count = c.getInt(0);
        c.close();
        return count;
    }

    // 5. Thêm hoặc cập nhật nhật ký (JOURNAL_ENTRY)
    public String insertJournal(String userId, String title, String body, String entryDate) {
        SQLiteDatabase db = getWritableDatabase();
        String journalId = newId();
        String now = nowDateTime();
        ContentValues cv = new ContentValues();
        cv.put("journal_id", journalId);
        cv.put("user_id", userId);
        cv.put("title", title);
        cv.put("body", body);
        cv.put("entry_date", entryDate);
        cv.put("created_at", now);
        cv.put("updated_at", now);
        db.insert(TABLE_JOURNAL_ENTRY, null, cv);
        return journalId;
    }

    // 6. Lấy nhật ký theo ngày (trả về mảng [title, body])
    public String[] getJournalByDate(String userId, String entryDate) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery(
                "SELECT title, body FROM " + TABLE_JOURNAL_ENTRY +
                        " WHERE user_id = ? AND entry_date = ? ORDER BY updated_at DESC LIMIT 1",
                new String[]{userId, entryDate}
        );
        String[] result = null;
        if (c.moveToFirst()) {
            result = new String[]{c.getString(0), c.getString(1)};
        }
        c.close();
        return result;
    }

    // 7. Ghi nhận cảm xúc (MOOD_ENTRY)
    public String insertMood(String userId, String moodCode, int intensity, String note) {
        SQLiteDatabase db = getWritableDatabase();
        String moodId = newId();
        String now = nowDateTime();
        ContentValues cv = new ContentValues();
        cv.put("mood_id", moodId);
        cv.put("user_id", userId);
        cv.put("mood_code", moodCode);
        cv.put("intensity", intensity);
        cv.put("note", note);
        cv.put("logged_at", now);
        cv.put("created_at", now);
        db.insert(TABLE_MOOD_ENTRY, null, cv);
        return moodId;
    }

    public String getOrCreateDefaultUser(String email, String displayName) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT user_id FROM " + TABLE_USER + " LIMIT 1", null);
        if (c.moveToFirst()) {
            String userId = c.getString(0);
            c.close();
            return userId;
        }
        c.close();
        return insertUser(email, displayName, "Asia/Ho_Chi_Minh");
    }

    public void seedSampleDataIfEmpty(String userId, String todayDate) {
        if (getCheckInCountByDate(userId, todayDate) > 0) return;

        String h1 = insertHabit(userId, "Uống nước", "Sức khỏe", "quantitative", 2.0, "lít", todayDate, "daily", 127);
        String h2 = insertHabit(userId, "Đọc sách", "Học tập", "quantitative", 15.0, "trang", todayDate, "daily", 127);
        insertHabit(userId, "Đi ngủ sớm", "Sinh hoạt", "boolean", 1.0, "lần", todayDate, "daily", 127);

        // Đánh dấu hoàn thành thử 2 thói quen trong ngày hôm nay
        upsertCheckIn(h1, todayDate, 2.0, "Đã uống đủ nước");
        upsertCheckIn(h2, todayDate, 15.0, "Đọc xong 1 chương");

        // Thêm nhật ký mẫu cho ngày hôm nay
        insertJournal(userId, "Suy nghĩ hôm nay",
                "• Một ngày bình yên 🌿\n• Đọc 15 trang & uống 2L nước\n• Đang hoàn thành tốt thói quen! ✨",
                todayDate);
    }
}