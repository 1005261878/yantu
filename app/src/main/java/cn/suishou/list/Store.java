package cn.suishou.list;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteStatement;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

final class Store extends SQLiteOpenHelper {
    private static Store instance;
    static synchronized Store get(Context c) {
        if (instance == null) instance = new Store(c.getApplicationContext());
        return instance;
    }
    private Store(Context c) { super(c, "lists.db", null, 2); }
    @Override public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE entry (_id INTEGER PRIMARY KEY AUTOINCREMENT, goal INTEGER NOT NULL," +
            " label TEXT NOT NULL, closed INTEGER NOT NULL DEFAULT 0, changed INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX section ON entry(closed,goal,changed DESC)");
        createCheckins(db);
    }
    public void onUpgrade(SQLiteDatabase db, int old, int next) {
        if (old != 1 || next != 2) throw new IllegalStateException("Missing migration");
        createCheckins(db);
    }
    private static void createCheckins(SQLiteDatabase db) {
        // Keep the local date as recorded, even if the device changes time zones later.
        db.execSQL("CREATE TABLE checkin (goal_id INTEGER NOT NULL REFERENCES entry(_id) ON DELETE CASCADE," +
            " day TEXT NOT NULL, PRIMARY KEY(goal_id,day))");
    }
    static final class Item {
        final long id, changed;
        final String label;
        final boolean goal, closed;
        Item(Cursor row) {
            id = row.getLong(0);
            label = row.getString(1);
            goal = row.getInt(2) != 0;
            closed = row.getInt(3) != 0;
            changed = row.getLong(4);
        }
    }
    private static final String[] COLUMNS = {"_id","label","goal","closed","changed"};
    List<Item> goals() {
        return list(true,false,0);
    }
    int count(boolean goal) {
        try (Cursor row=getReadableDatabase().rawQuery("SELECT COUNT(*) FROM entry WHERE closed=0 AND goal=?",
                new String[]{goal?"1":"0"})) {
            row.moveToFirst();
            return row.getInt(0);
        }
    }
    List<Item> list(boolean goal, boolean closed, int limit) {
        List<Item> result = new ArrayList<>();
        // Keep each active goal on its page when its name changes.
        String order = goal && !closed ? "_id ASC" : "changed DESC,_id DESC";
        try (Cursor rows = getReadableDatabase().query("entry", COLUMNS, "goal=? AND closed=?",
                new String[]{goal?"1":"0",closed?"1":"0"},null,null,order,
                limit > 0 ? String.valueOf(limit) : null)) {
            while (rows.moveToNext()) result.add(new Item(rows));
        }
        return result;
    }
    Item find(long id) {
        try (Cursor row = getReadableDatabase().query("entry",COLUMNS,"_id=?",
                new String[]{String.valueOf(id)},null,null,null)) {
            return row.moveToFirst() ? new Item(row) : null;
        }
    }
    void save(long id, boolean goal, String label) {
        ContentValues v = new ContentValues();
        v.put("label",label);
        v.put("changed",System.currentTimeMillis());
        if (id == 0) {
            v.put("goal",goal);
            getWritableDatabase().insertOrThrow("entry",null,v);
        } else {
            getWritableDatabase().update("entry",v,"_id=?",new String[]{String.valueOf(id)});
        }
    }
    // Explicit destination state makes duplicate widget taps idempotent.
    void close(long id, boolean goal, boolean closed) {
        ContentValues v = new ContentValues();
        v.put("closed",closed);
        v.put("changed",System.currentTimeMillis());
        getWritableDatabase().update("entry",v,"_id=? AND goal=? AND closed=?",
            new String[]{String.valueOf(id),goal?"1":"0",closed?"0":"1"});
    }
    void delete(long id) {
        getWritableDatabase().delete("entry","_id=?",new String[]{String.valueOf(id)});
    }
    void undoTask(long id,long changed) {
        ContentValues previous=new ContentValues();
        previous.put("closed",0);
        previous.put("changed",changed);
        getWritableDatabase().update("entry",previous,"_id=? AND goal=0 AND closed=1",
                new String[]{Long.toString(id)});
    }

    private static int weekday(Calendar date) {
        return (date.get(Calendar.DAY_OF_WEEK) + 5) % 7;
    }
    private static String dayKey(Calendar date) {
        return String.format(Locale.US,"%04d-%02d-%02d",date.get(Calendar.YEAR),
                date.get(Calendar.MONTH)+1,date.get(Calendar.DAY_OF_MONTH));
    }
    static String today() {
        return dayKey(Calendar.getInstance(Locale.US));
    }
    static int todayIndex() {
        return weekday(Calendar.getInstance(Locale.US));
    }
    int weekMask(long goalId) {
        Calendar date=Calendar.getInstance(Locale.US);
        date.add(Calendar.DAY_OF_MONTH,-weekday(date));
        String[] days=new String[7];
        for (int i=0;i<7;i++) {
            days[i]=dayKey(date);
            date.add(Calendar.DAY_OF_MONTH,1);
        }
        int mask=0;
        try (Cursor rows=getReadableDatabase().rawQuery(
                "SELECT day FROM checkin WHERE goal_id=? AND day BETWEEN ? AND ?",
                new String[]{String.valueOf(goalId),days[0],days[6]})) {
            while (rows.moveToNext()) {
                String day=rows.getString(0);
                for (int i=0;i<7;i++) if (day.equals(days[i])) mask |= 1 << i;
            }
        }
        return mask;
    }
    boolean setCheckin(long goalId,String day,boolean checked) {
        if (goalId<=0 || !today().equals(day)) return false;
        // A stale widget action cannot toggle twice or change an archived goal.
        String active="SELECT _id FROM entry WHERE _id=? AND goal=1 AND closed=0";
        String sql=checked
            ? "INSERT OR IGNORE INTO checkin(goal_id,day) SELECT _id,? FROM ("+active+")"
            : "DELETE FROM checkin WHERE day=? AND goal_id=("+active+")";
        try (SQLiteStatement change=getWritableDatabase().compileStatement(sql)) {
            change.bindString(1,day);
            change.bindLong(2,goalId);
            return change.executeUpdateDelete()>0;
        }
    }
    List<String> checkins(long goalId) {
        List<String> result=new ArrayList<>();
        try (Cursor rows=getReadableDatabase().rawQuery(
                "SELECT day FROM checkin WHERE goal_id=? ORDER BY day DESC",
                new String[]{String.valueOf(goalId)})) {
            while (rows.moveToNext()) result.add(rows.getString(0));
        }
        return result;
    }
}
