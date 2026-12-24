package cn.suishou.list;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.util.ArrayList;
import java.util.List;

final class Store extends SQLiteOpenHelper {
    private static Store instance;
    static synchronized Store get(Context c) {
        if (instance == null) instance = new Store(c.getApplicationContext());
        return instance;
    }
    private Store(Context c) { super(c, "lists.db", null, 1); }
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE entry (_id INTEGER PRIMARY KEY AUTOINCREMENT, goal INTEGER NOT NULL," +
            " label TEXT NOT NULL, closed INTEGER NOT NULL DEFAULT 0, changed INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX section ON entry(closed,goal,changed DESC)");
    }
    public void onUpgrade(SQLiteDatabase db, int old, int next) {
        throw new IllegalStateException("Missing migration");
    }
    static final class Item {
        final long id;
        final String label;
        final boolean goal, closed;
        Item(Cursor row) {
            id = row.getLong(0);
            label = row.getString(1);
            goal = row.getInt(2) != 0;
            closed = row.getInt(3) != 0;
        }
    }
    private static final String[] COLUMNS = {"_id","label","goal","closed"};
    List<Item> list(boolean goal, boolean closed, int limit) {
        List<Item> result = new ArrayList<>();
        try (Cursor rows = getReadableDatabase().query("entry", COLUMNS, "goal=? AND closed=?",
                new String[]{goal?"1":"0",closed?"1":"0"},null,null,"changed DESC,_id DESC",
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
}
