package vn.edu.hau.habit;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.util.Base64;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class DatabaseHelper extends SQLiteOpenHelper {

    private static final String DATABASE_NAME = "habit.db";
    private static final int DATABASE_VERSION = 4;
    private static final int PASSWORD_ITERATIONS = 150_000;
    private static final int PASSWORD_HASH_BITS = 256;

    public static final int AUTH_SUCCESS = 0;
    public static final int AUTH_EMAIL_EXISTS = 1;
    public static final int AUTH_INVALID_CREDENTIALS = 2;
    public static final int AUTH_DATABASE_ERROR = 3;

    public static class AuthResult {
        public final int code;
        public final String userId;
        public final String displayName;
        public final String email;

        AuthResult(int code, String userId, String displayName, String email) {
            this.code = code;
            this.userId = userId;
            this.displayName = displayName;
            this.email = email;
        }
    }

    public static class HabitRow {
        public final String id, title, description, category, status, startDate, cadence;
        public final int weekdaysMask;
        public HabitRow(String id, String title, String description, String category,
                        String status, String startDate, String cadence, int weekdaysMask) {
            this.id=id; this.title=title; this.description=description; this.category=category;
            this.status=status; this.startDate=startDate; this.cadence=cadence; this.weekdaysMask=weekdaysMask;
        }
    }

    public static class JournalRow { public final String title,body,date; public JournalRow(String title,String body,String date){this.title=title;this.body=body;this.date=date;} }

    public java.util.List<JournalRow> getRecentJournals(String userId,int limit){java.util.List<JournalRow> rows=new java.util.ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT title,body,entry_date FROM journals WHERE user_id=? ORDER BY entry_date DESC,created_at DESC LIMIT ?",new String[]{userId,String.valueOf(limit)})){while(c.moveToNext())rows.add(new JournalRow(c.getString(0),c.getString(1),c.getString(2)));}return rows;}

    public java.util.List<HabitRow> getHabitsForUser(String userId) {
        java.util.List<HabitRow> rows = new java.util.ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT habit_id,title,description,category,status,start_date,cadence_type,weekdays_mask FROM habits WHERE user_id=? AND status<>'archived' ORDER BY created_at DESC", new String[]{userId})) {
            while (c.moveToNext()) rows.add(new HabitRow(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.isNull(7)?0:c.getInt(7)));
        }
        return rows;
    }

    public boolean setHabitStatus(String userId, String habitId, String status) {
        ContentValues v = new ContentValues(); v.put("status", status); v.put("updated_at", nowDateTime());
        return getWritableDatabase().update(TABLE_HABIT,v,"habit_id=? AND user_id=?",new String[]{habitId,userId}) == 1;
    }

    public boolean deleteHabit(String userId,String habitId){return getWritableDatabase().delete(TABLE_HABIT,"habit_id=? AND user_id=?",new String[]{habitId,userId})==1;}

    public boolean editHabit(String userId, String habitId, String title, String category) {
        ContentValues v = new ContentValues(); v.put("title",title.trim()); v.put("category",category.trim()); v.put("updated_at",nowDateTime());
        return getWritableDatabase().update(TABLE_HABIT,v,"habit_id=? AND user_id=?",new String[]{habitId,userId}) == 1;
    }

    public java.util.List<String> getCheckInDates(String userId,String habitId){
        java.util.List<String> dates=new java.util.ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT local_date FROM harbitLog ci JOIN habits h ON h.habit_id=ci.habit_id WHERE h.user_id=? AND h.habit_id=? ORDER BY local_date DESC",new String[]{userId,habitId})){while(c.moveToNext())dates.add(c.getString(0));}
        return dates;
    }

    public int[] getStreaks(String userId,String habitId,String cadence,int weekdaysMask,String startDate){
        java.util.Set<String> completed=new java.util.HashSet<>(getCheckInDates(userId,habitId));
        java.util.Calendar day=java.util.Calendar.getInstance(); day.set(java.util.Calendar.HOUR_OF_DAY,0);day.set(java.util.Calendar.MINUTE,0);day.set(java.util.Calendar.SECOND,0);day.set(java.util.Calendar.MILLISECOND,0);
        java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US);
        int current=0,best=0,run=0; boolean currentOpen=true;
        for(int i=0;i<3660;i++){
            String date=fmt.format(day.getTime());if(date.compareTo(startDate)<0)break;
            int dow=day.get(java.util.Calendar.DAY_OF_WEEK);int bit=1<<(dow==java.util.Calendar.SUNDAY?6:dow-2);
            boolean due=!"weekly".equals(cadence)||(weekdaysMask&bit)!=0;
            if(due){boolean hit=completed.contains(date);if(hit){run++;best=Math.max(best,run);if(currentOpen)current++;}else{if(i>0||!date.equals(fmt.format(new Date()))){run=0;currentOpen=false;}}}
            day.add(java.util.Calendar.DAY_OF_MONTH,-1);
        }
        return new int[]{current,best};
    }

    public void saveReminder(String habitId,String time,int weekdaysMask,int notificationId){
        SQLiteDatabase db=getWritableDatabase();db.delete(TABLE_REMINDER,"habit_id=?",new String[]{habitId});
        ContentValues v=new ContentValues();v.put("reminder_id",newId());v.put("habit_id",habitId);v.put("local_time",time);v.put("weekdays_mask",weekdaysMask);v.put("enabled",1);v.put("notification_id",notificationId);v.put("created_at",nowDateTime());v.put("updated_at",nowDateTime());db.insertOrThrow(TABLE_REMINDER,null,v);
    }

    public void disableReminder(String habitId){getWritableDatabase().delete(TABLE_REMINDER,"habit_id=?",new String[]{habitId});}

    public boolean hasCheckIn(String habitId, String date) {
        try (Cursor c=getReadableDatabase().rawQuery("SELECT 1 FROM harbitLog WHERE habit_id=? AND local_date=? LIMIT 1",new String[]{habitId,date})) { return c.moveToFirst(); }
    }

    public boolean toggleCheckIn(String userId, String habitId, String date, boolean checked) {
        if (checked) {
            try (Cursor c=getReadableDatabase().rawQuery("SELECT h.start_date,h.cadence_type,h.weekdays_mask,h.status FROM habits h WHERE h.habit_id=? AND h.user_id=?",new String[]{habitId,userId})) {
                if (!c.moveToFirst() || !"active".equals(c.getString(3)) || date.compareTo(c.getString(0))<0) return false;
                int dow;
                try { java.util.Calendar d=java.util.Calendar.getInstance(); d.setTime(new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).parse(date)); dow=d.get(java.util.Calendar.DAY_OF_WEEK); }
                catch (Exception e) { return false; }
                int bit = 1 << (dow == java.util.Calendar.SUNDAY ? 6 : dow-2);
                if ("weekly".equals(c.getString(1)) && (c.getInt(2)&bit)==0) return false;
            }
            try { ContentValues v=new ContentValues(); v.put("checkin_id",newId()); v.put("habit_id",habitId); v.put("local_date",date); v.put("completed_at",nowDateTime()); v.put("created_at",nowDateTime()); getWritableDatabase().insertOrThrow(TABLE_CHECK_IN,null,v); return true; }
            catch (SQLiteConstraintException e) { return false; }
        }
        return getWritableDatabase().delete(TABLE_CHECK_IN,"habit_id=? AND local_date=?",new String[]{habitId,date})>0;
    }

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
                "phone TEXT, " +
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
        createUserCredentialsTable(db);
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_phone ON " + TABLE_USER +
                "(phone) WHERE phone IS NOT NULL AND phone <> ''");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        // Keep user data when upgrading. Create new structures without dropping tables.
        if (oldVersion < 3) createUserCredentialsTable(db);
        if (oldVersion < 4 && !hasColumn(db, TABLE_USER, "phone")) {
            db.execSQL("ALTER TABLE " + TABLE_USER + " ADD COLUMN phone TEXT");
        }
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_phone ON " + TABLE_USER +
                "(phone) WHERE phone IS NOT NULL AND phone <> ''");
    }

    private boolean hasColumn(SQLiteDatabase db, String table, String column) {
        try (Cursor cursor = db.rawQuery("PRAGMA table_info(" + table + ")", null)) {
            int nameColumn = cursor.getColumnIndex("name");
            while (cursor.moveToNext()) {
                if (nameColumn >= 0 && column.equals(cursor.getString(nameColumn))) return true;
            }
        }
        return false;
    }

    private void createUserCredentialsTable(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS user_credentials (" +
                "user_id TEXT PRIMARY KEY NOT NULL, " +
                "password_salt TEXT NOT NULL, " +
                "password_hash TEXT NOT NULL, " +
                "FOREIGN KEY(user_id) REFERENCES " + TABLE_USER + "(user_id) ON DELETE CASCADE" +
                ");");
    }

    public AuthResult registerAccount(String displayName, String email, char[] password) {
        return registerAccount(displayName, email, "", password);
    }

    public AuthResult registerAccount(String displayName, String email, String phone, char[] password) {
        String normalizedEmail = normalizeEmail(email);
        String normalizedPhone = normalizePhone(phone);
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);

        try {
            byte[] hash = derivePasswordHash(password, salt);
            String userId = newId();
            SQLiteDatabase db = getWritableDatabase();
            db.beginTransaction();
            try {
                ContentValues user = new ContentValues();
                user.put("user_id", userId);
                user.put("email", normalizedEmail);
                if (normalizedPhone.isEmpty()) user.putNull("phone");
                else user.put("phone", normalizedPhone);
                user.put("display_name", displayName.trim());
                user.put("timezone", java.util.TimeZone.getDefault().getID());
                user.put("created_at", nowDateTime());
                user.put("status", "active");
                db.insertOrThrow(TABLE_USER, null, user);

                ContentValues credential = new ContentValues();
                credential.put("user_id", userId);
                credential.put("password_salt", Base64.encodeToString(salt, Base64.NO_WRAP));
                credential.put("password_hash", Base64.encodeToString(hash, Base64.NO_WRAP));
                db.insertOrThrow("user_credentials", null, credential);
                db.setTransactionSuccessful();
                return new AuthResult(AUTH_SUCCESS, userId, displayName.trim(), normalizedEmail);
            } catch (SQLiteConstraintException e) {
                return new AuthResult(AUTH_EMAIL_EXISTS, null, null, null);
            } finally {
                db.endTransaction();
            }
        } catch (Exception e) {
            return new AuthResult(AUTH_DATABASE_ERROR, null, null, null);
        }
    }

    public AuthResult authenticate(String emailOrPhone, char[] password) {
        String identifier = emailOrPhone == null ? "" : emailOrPhone.trim();
        boolean isPhone = !identifier.contains("@");
        String sql = "SELECT u.user_id, u.display_name, u.email, c.password_salt, c.password_hash " +
                "FROM " + TABLE_USER + " u INNER JOIN user_credentials c ON c.user_id = u.user_id " +
                "WHERE (lower(u.email) = ? OR u.phone = ?) AND u.status = 'active' LIMIT 1";
        try (Cursor cursor = getReadableDatabase().rawQuery(sql,
                new String[]{isPhone ? "" : normalizeEmail(identifier),
                        isPhone ? normalizePhone(identifier) : ""})) {
            if (!cursor.moveToFirst()) {
                return new AuthResult(AUTH_INVALID_CREDENTIALS, null, null, null);
            }
            byte[] salt = Base64.decode(cursor.getString(3), Base64.NO_WRAP);
            byte[] expected = Base64.decode(cursor.getString(4), Base64.NO_WRAP);
            byte[] actual = derivePasswordHash(password, salt);
            if (!MessageDigest.isEqual(expected, actual)) {
                return new AuthResult(AUTH_INVALID_CREDENTIALS, null, null, null);
            }
            return new AuthResult(AUTH_SUCCESS, cursor.getString(0), cursor.getString(1), cursor.getString(2));
        } catch (Exception e) {
            return new AuthResult(AUTH_DATABASE_ERROR, null, null, null);
        }
    }

    private static byte[] derivePasswordHash(char[] password, byte[] salt) throws Exception {
        PBEKeySpec spec = new PBEKeySpec(password, salt, PASSWORD_ITERATIONS, PASSWORD_HASH_BITS);
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                    .generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizePhone(String phone) {
        if (phone == null) return "";
        return phone.trim().replaceAll("[\\s().-]", "");
    }

    public static void saveSession(Context context, AuthResult result) {
        context.getSharedPreferences("auth_session", Context.MODE_PRIVATE)
                .edit()
                .putString("user_id", result.userId)
                .putString("email", result.email)
                .putString("display_name", result.displayName)
                .putBoolean("signed_in", true)
                .apply();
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
}
