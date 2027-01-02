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
    private static final int DATABASE_VERSION = 5;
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
        public final String id, title, description, category, status, startDate, cadence, goalType, unit;
        public final Double goalValue;
        public final int weekdaysMask;
        public HabitRow(String id, String title, String description, String category,
                        String status, String startDate, String cadence, int weekdaysMask,
                        String goalType, Double goalValue, String unit) {
            this.id=id; this.title=title; this.description=description; this.category=category;
            this.status=status; this.startDate=startDate; this.cadence=cadence; this.weekdaysMask=weekdaysMask;
            this.goalType=goalType; this.goalValue=goalValue; this.unit=unit;
        }
    }

    public static class UserProfileRow {
        public final String displayName, email, phone, timezone;
        public UserProfileRow(String displayName, String email, String phone, String timezone) {
            this.displayName=displayName; this.email=email; this.phone=phone; this.timezone=timezone;
        }
    }

    public UserProfileRow getUserProfile(String userId) {
        try (Cursor c=getReadableDatabase().rawQuery("SELECT display_name,email,phone,timezone FROM users WHERE user_id=? AND status='active'",new String[]{userId})) {
            if(c.moveToFirst()) return new UserProfileRow(c.getString(0),c.getString(1),c.getString(2),c.getString(3));
        }
        return null;
    }

    public boolean updateUserProfile(String userId, String displayName, String phone, String timezone) {
        ContentValues v=new ContentValues(); v.put("display_name",displayName.trim());
        String normalized=normalizePhone(phone); if(normalized.isEmpty())v.putNull("phone");else v.put("phone",normalized);
        v.put("timezone",timezone);v.put("updated_at",nowDateTime());
        return getWritableDatabase().update(TABLE_USER,v,"user_id=? AND status='active'",new String[]{userId})==1;
    }

    public java.util.List<HabitRow> getArchivedHabits(String userId) {
        java.util.List<HabitRow> rows=new java.util.ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT habit_id,title,description,category,status,start_date,cadence_type,weekdays_mask,goal_type,goal_value,unit FROM habits WHERE user_id=? AND status='archived' ORDER BY archived_at DESC,created_at DESC",new String[]{userId})) {
            while(c.moveToNext()) rows.add(new HabitRow(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.isNull(7)?0:c.getInt(7),c.getString(8),c.isNull(9)?null:c.getDouble(9),c.getString(10)));
        }
        return rows;
    }

    public int[] getAccountHabitStats(String userId) {
        java.util.Set<String> activeDates=new java.util.HashSet<>(), allDates=new java.util.HashSet<>(); int expected=0,completed=0;
        java.util.Calendar today=java.util.Calendar.getInstance();today.set(java.util.Calendar.HOUR_OF_DAY,0);today.set(java.util.Calendar.MINUTE,0);today.set(java.util.Calendar.SECOND,0);today.set(java.util.Calendar.MILLISECOND,0);
        java.text.SimpleDateFormat fmt=new java.text.SimpleDateFormat("yyyy-MM-dd",java.util.Locale.US);
        try(Cursor c=getReadableDatabase().rawQuery("SELECT h.habit_id,h.start_date,h.cadence_type,h.weekdays_mask,ci.local_date FROM habits h LEFT JOIN harbitLog ci ON ci.habit_id=h.habit_id WHERE h.user_id=? AND h.status='active'",new String[]{userId})) {
            java.util.Map<String,java.util.Set<String>> logs=new java.util.HashMap<>();java.util.Map<String,String> starts=new java.util.HashMap<>(),cadences=new java.util.HashMap<>();java.util.Map<String,Integer> masks=new java.util.HashMap<>();
            while(c.moveToNext()){String id=c.getString(0);starts.put(id,c.getString(1));cadences.put(id,c.getString(2));masks.put(id,c.isNull(3)?127:c.getInt(3));if(!logs.containsKey(id))logs.put(id,new java.util.HashSet<>());if(!c.isNull(4)){logs.get(id).add(c.getString(4));allDates.add(c.getString(4));}}
            for(String id:logs.keySet()){java.util.Calendar d=(java.util.Calendar)today.clone();for(int i=0;i<30;i++){String date=fmt.format(d.getTime());String start=starts.get(id);if(start!=null&&date.compareTo(start)>=0){int dow=d.get(java.util.Calendar.DAY_OF_WEEK),bit=1<<(dow==java.util.Calendar.SUNDAY?6:dow-2);if(!"weekly".equals(cadences.get(id))||(masks.get(id)&bit)!=0){expected++;if(logs.get(id).contains(date)){completed++;activeDates.add(date);}}}d.add(java.util.Calendar.DAY_OF_MONTH,-1);}}
        }
        java.util.Calendar d=(java.util.Calendar)today.clone();int current=0,best=0,run=0;boolean currentOpen=true;
        for(int i=0;i<3660;i++){boolean hit=allDates.contains(fmt.format(d.getTime()));if(hit){run++;best=Math.max(best,run);if(currentOpen)current++;}else{run=0;if(i>0)currentOpen=false;}d.add(java.util.Calendar.DAY_OF_MONTH,-1);}
        return new int[]{current,best,expected==0?0:(int)Math.round(100d*completed/expected)};
    }

    public boolean changePassword(String userId,char[] oldPassword,char[] newPassword) {
        try(Cursor c=getReadableDatabase().rawQuery("SELECT password_salt,password_hash FROM user_credentials WHERE user_id=?",new String[]{userId})){
            if(!c.moveToFirst())return false;byte[] salt=Base64.decode(c.getString(0),Base64.NO_WRAP),expected=Base64.decode(c.getString(1),Base64.NO_WRAP);if(!MessageDigest.isEqual(expected,derivePasswordHash(oldPassword,salt)))return false;
        }catch(Exception e){return false;}
        byte[] salt=new byte[16];new SecureRandom().nextBytes(salt);try{ContentValues v=new ContentValues();v.put("password_salt",Base64.encodeToString(salt,Base64.NO_WRAP));v.put("password_hash",Base64.encodeToString(derivePasswordHash(newPassword,salt),Base64.NO_WRAP));return getWritableDatabase().update("user_credentials",v,"user_id=?",new String[]{userId})==1;}catch(Exception e){return false;}
    }

    public static class JournalRow { public final String title,body,date; public JournalRow(String title,String body,String date){this.title=title;this.body=body;this.date=date;} }

    public static class ChatSessionRow {
        public final String id, title, updatedAt;
        public ChatSessionRow(String id, String title, String updatedAt) {
            this.id = id; this.title = title; this.updatedAt = updatedAt;
        }
    }

    public static class ChatMessageRow {
        public final String id, role, content, sentAt, proposedHabitJson;
        public ChatMessageRow(String id, String role, String content, String sentAt, String proposedHabitJson) {
            this.id = id; this.role = role; this.content = content; this.sentAt = sentAt;
            this.proposedHabitJson = proposedHabitJson;
        }
    }

    public static class ReminderRow {
        public final String habitId, title, localTime;
        public final int weekdaysMask, notificationId;
        public ReminderRow(String habitId, String title, String localTime, int weekdaysMask, int notificationId) {
            this.habitId = habitId; this.title = title; this.localTime = localTime;
            this.weekdaysMask = weekdaysMask; this.notificationId = notificationId;
        }
    }

    public String createChatSession(String userId, String title) {
        String id = newId();
        String now = nowDateTime();
        ContentValues values = new ContentValues();
        values.put("session_id", id);
        values.put("user_id", userId);
        values.put("title", title);
        values.put("started_at", now);
        values.put("updated_at", now);
        getWritableDatabase().insertOrThrow(TABLE_CHAT_SESSION, null, values);
        return id;
    }

    public void updateChatSessionTitle(String sessionId, String title) {
        ContentValues values = new ContentValues();
        values.put("title", title);
        values.put("updated_at", nowDateTime());
        getWritableDatabase().update(TABLE_CHAT_SESSION, values, "session_id=?", new String[]{sessionId});
    }

    public void touchChatSession(String sessionId) {
        ContentValues values = new ContentValues();
        values.put("updated_at", nowDateTime());
        getWritableDatabase().update(TABLE_CHAT_SESSION, values, "session_id=?", new String[]{sessionId});
    }

    public String addChatMessage(String sessionId, String role, String content, String proposedHabitJson) {
        String id = newId();
        ContentValues values = new ContentValues();
        values.put("message_id", id);
        values.put("session_id", sessionId);
        values.put("role", role);
        values.put("content", content);
        values.put("sent_at", nowDateTime());
        if (proposedHabitJson != null && !proposedHabitJson.isEmpty()) values.put("proposed_habit_json", proposedHabitJson);
        getWritableDatabase().insertOrThrow(TABLE_CHAT_MESSAGE, null, values);
        touchChatSession(sessionId);
        return id;
    }

    public java.util.List<ChatSessionRow> getChatSessions(String userId) {
        java.util.List<ChatSessionRow> rows = new java.util.ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT session_id,title,updated_at FROM chatSessions WHERE user_id=? AND deleted_at IS NULL ORDER BY updated_at DESC",
                new String[]{userId})) {
            while (c.moveToNext()) rows.add(new ChatSessionRow(c.getString(0), c.getString(1), c.getString(2)));
        }
        return rows;
    }

    public java.util.List<ChatMessageRow> getChatMessages(String sessionId) {
        java.util.List<ChatMessageRow> rows = new java.util.ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT message_id,role,content,sent_at,proposed_habit_json FROM chatMessages WHERE session_id=? ORDER BY sent_at ASC,rowid ASC",
                new String[]{sessionId})) {
            while (c.moveToNext()) rows.add(new ChatMessageRow(c.getString(0), c.getString(1), c.getString(2), c.getString(3), c.getString(4)));
        }
        return rows;
    }

    public boolean deleteChatSession(String userId, String sessionId) {
        return getWritableDatabase().delete(TABLE_CHAT_SESSION, "session_id=? AND user_id=?", new String[]{sessionId, userId}) > 0;
    }

    public java.util.List<JournalRow> getRecentJournals(String userId,int limit){java.util.List<JournalRow> rows=new java.util.ArrayList<>();try(Cursor c=getReadableDatabase().rawQuery("SELECT title,body,entry_date FROM journals WHERE user_id=? ORDER BY entry_date DESC,created_at DESC LIMIT ?",new String[]{userId,String.valueOf(limit)})){while(c.moveToNext())rows.add(new JournalRow(c.getString(0),c.getString(1),c.getString(2)));}return rows;}

    public double ensureCoreHabit(String userId, String key, String title, String category,
                                  String goalType, double defaultGoal, String unit, String startDate) {
        String habitId = "core:" + userId + ":" + key;
        try (Cursor c = getReadableDatabase().rawQuery("SELECT goal_value FROM habits WHERE habit_id=? AND user_id=?", new String[]{habitId, userId})) {
            if (c.moveToFirst()) return c.isNull(0) ? defaultGoal : c.getDouble(0);
        }
        ContentValues values = new ContentValues();
        values.put("habit_id", habitId); values.put("user_id", userId); values.put("title", title);
        values.put("category", category); values.put("goal_type", goalType); values.put("goal_value", defaultGoal);
        values.put("unit", unit); values.put("start_date", startDate); values.put("cadence_type", "daily");
        values.put("weekdays_mask", 127); values.put("status", "active");
        values.put("created_at", nowDateTime()); values.put("updated_at", nowDateTime());
        getWritableDatabase().insertOrThrow(TABLE_HABIT, null, values);
        return defaultGoal;
    }

    public static String coreHabitId(String userId, String key) { return "core:" + userId + ":" + key; }

    public boolean updateHabitGoal(String userId, String habitId, double goal) {
        ContentValues values = new ContentValues(); values.put("goal_value", goal); values.put("updated_at", nowDateTime());
        return getWritableDatabase().update(TABLE_HABIT, values, "habit_id=? AND user_id=?", new String[]{habitId, userId}) == 1;
    }

    public double getDailyHabitValue(String habitId, String date) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT value FROM harbitLog WHERE habit_id=? AND local_date=?", new String[]{habitId, date})) {
            return c.moveToFirst() && !c.isNull(0) ? c.getDouble(0) : 0d;
        }
    }

    public void saveDailyHabitValue(String habitId, String date, double value) {
        SQLiteDatabase db = getWritableDatabase();
        if (value <= 0) {
            db.delete(TABLE_CHECK_IN, "habit_id=? AND local_date=?", new String[]{habitId, date});
            return;
        }
        ContentValues values = new ContentValues();
        values.put("checkin_id", newId()); values.put("habit_id", habitId); values.put("local_date", date);
        values.put("completed_at", nowDateTime()); values.put("value", value); values.put("created_at", nowDateTime());
        db.insertWithOnConflict(TABLE_CHECK_IN, null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    public java.util.List<HabitRow> getHabitsForUser(String userId) {
        java.util.List<HabitRow> rows = new java.util.ArrayList<>();
        try (Cursor c = getReadableDatabase().rawQuery("SELECT habit_id,title,description,category,status,start_date,cadence_type,weekdays_mask,goal_type,goal_value,unit FROM habits WHERE user_id=? AND status<>'archived' AND habit_id NOT LIKE 'core:%' ORDER BY created_at DESC", new String[]{userId})) {
            while (c.moveToNext()) rows.add(new HabitRow(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),c.getString(5),c.getString(6),c.isNull(7)?0:c.getInt(7),c.getString(8),c.isNull(9)?null:c.getDouble(9),c.getString(10)));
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

    public java.util.List<ReminderRow> getEnabledReminders() {
        java.util.List<ReminderRow> rows = new java.util.ArrayList<>();
        String sql = "SELECT h.habit_id,h.title,r.local_time,r.weekdays_mask,r.notification_id " +
                "FROM reminder r JOIN habits h ON h.habit_id=r.habit_id " +
                "WHERE r.enabled=1 AND h.status='active'";
        try (Cursor c = getReadableDatabase().rawQuery(sql, null)) {
            while (c.moveToNext()) rows.add(new ReminderRow(c.getString(0), c.getString(1), c.getString(2),
                    c.isNull(3) ? 127 : c.getInt(3), c.isNull(4) ? c.getString(0).hashCode() & 0x7fffffff : c.getInt(4)));
        }
        return rows;
    }

    public boolean hasEnabledReminder(String habitId) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT 1 FROM reminder r JOIN habits h ON h.habit_id=r.habit_id WHERE r.habit_id=? AND r.enabled=1 AND h.status='active' LIMIT 1",
                new String[]{habitId})) { return c.moveToFirst(); }
    }

    public String getHabitUserId(String habitId) {
        try (Cursor c=getReadableDatabase().rawQuery("SELECT user_id FROM habits WHERE habit_id=? LIMIT 1",new String[]{habitId})) {
            return c.moveToFirst()?c.getString(0):null;
        }
    }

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
        if (oldVersion < 5) ensureHabitAndJournalTables(db);
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_phone ON " + TABLE_USER +
                "(phone) WHERE phone IS NOT NULL AND phone <> ''");
    }

    private void ensureHabitAndJournalTables(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_HABIT + " (" +
                "habit_id TEXT PRIMARY KEY, user_id TEXT NOT NULL, title TEXT NOT NULL, description TEXT, " +
                "category TEXT, goal_type TEXT, goal_value REAL, unit TEXT, start_date DATE, end_date DATE, " +
                "cadence_type TEXT, weekdays_mask INTEGER, status TEXT, created_at DATETIME, updated_at DATETIME, " +
                "archived_at DATETIME, FOREIGN KEY(user_id) REFERENCES " + TABLE_USER + "(user_id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_CHECK_IN + " (" +
                "checkin_id TEXT PRIMARY KEY, habit_id TEXT NOT NULL, local_date DATE NOT NULL, " +
                "completed_at DATETIME NOT NULL, value REAL, note TEXT, created_at DATETIME, " +
                "UNIQUE(habit_id, local_date), FOREIGN KEY(habit_id) REFERENCES " + TABLE_HABIT + "(habit_id) ON DELETE CASCADE)");
        db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_JOURNAL_ENTRY + " (" +
                "journal_id TEXT PRIMARY KEY, user_id TEXT NOT NULL, title TEXT, body TEXT NOT NULL, " +
                "entry_date DATE, created_at DATETIME, updated_at DATETIME, " +
                "FOREIGN KEY(user_id) REFERENCES " + TABLE_USER + "(user_id) ON DELETE CASCADE)");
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
        db.insertOrThrow(TABLE_HABIT, null, cv);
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

    /** Returns [completed habits, habits scheduled for this user's date]. */
    public int[] getHabitProgressForDate(String userId, String localDate) {
        int done = 0;
        int total = 0;
        int dayOfWeek;
        try {
            java.util.Calendar day = java.util.Calendar.getInstance();
            day.setTime(new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(localDate));
            dayOfWeek = day.get(java.util.Calendar.DAY_OF_WEEK);
        } catch (Exception e) {
            return new int[]{0, 0};
        }
        int bit = 1 << (dayOfWeek == java.util.Calendar.SUNDAY ? 6 : dayOfWeek - 2);
        String sql = "SELECT h.cadence_type,h.weekdays_mask,h.goal_value,ci.checkin_id,ci.value " +
                "FROM habits h LEFT JOIN harbitLog ci ON ci.habit_id=h.habit_id AND ci.local_date=? " +
                "WHERE h.user_id=? AND h.status='active' AND h.start_date<=?";
        try (Cursor c = getReadableDatabase().rawQuery(sql, new String[]{localDate, userId, localDate})) {
            while (c.moveToNext()) {
                String cadence = c.getString(0);
                int mask = c.isNull(1) ? 127 : c.getInt(1);
                if ("weekly".equals(cadence) && (mask & bit) == 0) continue;
                total++;
                if (c.isNull(3)) continue;
                if (c.isNull(4) || c.isNull(2) || c.getDouble(4) >= c.getDouble(2)) done++;
            }
        }
        return new int[]{done, total};
    }

    public String getMoodCodeByDate(String userId, String localDate) {
        try (Cursor c = getReadableDatabase().rawQuery(
                "SELECT mood_code FROM moods WHERE user_id=? AND substr(logged_at,1,10)=? ORDER BY logged_at DESC LIMIT 1",
                new String[]{userId, localDate})) {
            return c.moveToFirst() ? c.getString(0) : null;
        }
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
        db.insertOrThrow(TABLE_JOURNAL_ENTRY, null, cv);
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
