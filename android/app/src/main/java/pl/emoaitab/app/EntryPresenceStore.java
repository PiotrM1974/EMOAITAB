package pl.emoaitab.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

/** Local, transactional person state and one-use entry events. Face images are never stored here. */
public final class EntryPresenceStore extends SQLiteOpenHelper {
    private static final String DATABASE = "emoaitab-presence.db";
    private static final int VERSION = 1;

    public EntryPresenceStore(Context context) {
        super(context, DATABASE, null, VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE people (person_id TEXT PRIMARY KEY NOT NULL, display_name TEXT NOT NULL, presence TEXT NOT NULL DEFAULT 'UNKNOWN')");
        db.execSQL("CREATE TABLE entry_events (entry_id TEXT PRIMARY KEY NOT NULL, person_id TEXT NOT NULL, direction TEXT NOT NULL, confirmed INTEGER NOT NULL, created_at_ms INTEGER NOT NULL, greeting_state TEXT NOT NULL)");
        db.execSQL("CREATE INDEX entry_events_person_idx ON entry_events(person_id, created_at_ms)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("No automatic migration is defined for EMOAITAB presence data.");
    }

    public synchronized void savePerson(String personId, String displayName) {
        requireId(personId, "personId");
        if (displayName == null || displayName.trim().isEmpty() || displayName.length() > 80) throw new IllegalArgumentException("Invalid display name");
        ContentValues values = new ContentValues();
        values.put("person_id", personId);
        values.put("display_name", displayName.trim());
        SQLiteDatabase db = getWritableDatabase();
        db.insertWithOnConflict("people", null, values, SQLiteDatabase.CONFLICT_IGNORE);
        db.update("people", values, "person_id=?", new String[]{personId});
    }

    /** Stores the state change and greeting event in a single transaction. */
    public synchronized Result recordTransition(String personId, String entryId, EntryTransition.Direction direction, boolean trackConfident, long nowMs) {
        requireId(personId, "personId");
        requireId(entryId, "entryId");
        if (direction == null) throw new IllegalArgumentException("Invalid direction");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (!exists(db, "people", "person_id", personId)) throw new IllegalStateException("Person must be enrolled before presence tracking");
            if (exists(db, "entry_events", "entry_id", entryId)) {
                db.setTransactionSuccessful();
                return new Result(true, false, readPresence(db, personId));
            }
            EntryTransition.Presence current = readPresence(db, personId);
            EntryTransition.Decision decision = EntryTransition.apply(current, direction, trackConfident);
            ContentValues event = new ContentValues();
            event.put("entry_id", entryId);
            event.put("person_id", personId);
            event.put("direction", direction.name());
            event.put("confirmed", trackConfident ? 1 : 0);
            event.put("created_at_ms", nowMs);
            event.put("greeting_state", decision.greet ? "PENDING" : "NONE");
            db.insertOrThrow("entry_events", null, event);

            if (decision.next != current) {
                ContentValues person = new ContentValues();
                person.put("person_id", personId);
                person.put("presence", decision.next.name());
                db.insertWithOnConflict("people", null, person, SQLiteDatabase.CONFLICT_IGNORE);
                db.update("people", presenceValues(decision.next), "person_id=?", new String[]{personId});
            }
            db.setTransactionSuccessful();
            return new Result(false, decision.greet, decision.next);
        } finally {
            db.endTransaction();
        }
    }

    /** A claimed event cannot be played again after a crash or reconnect. */
    public synchronized boolean claimGreeting(String entryId) {
        requireId(entryId, "entryId");
        ContentValues values = new ContentValues();
        values.put("greeting_state", "CLAIMED");
        return getWritableDatabase().update("entry_events", values, "entry_id=? AND greeting_state='PENDING'", new String[]{entryId}) == 1;
    }

    public synchronized void finishGreeting(String entryId) {
        requireId(entryId, "entryId");
        ContentValues values = new ContentValues();
        values.put("greeting_state", "DONE");
        getWritableDatabase().update("entry_events", values, "entry_id=? AND greeting_state='CLAIMED'", new String[]{entryId});
    }

    public synchronized void deletePerson(String personId) {
        requireId(personId, "personId");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete("entry_events", "person_id=?", new String[]{personId});
            db.delete("people", "person_id=?", new String[]{personId});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static ContentValues presenceValues(EntryTransition.Presence presence) {
        ContentValues values = new ContentValues();
        values.put("presence", presence.name());
        return values;
    }

    private static EntryTransition.Presence readPresence(SQLiteDatabase db, String personId) {
        try (Cursor cursor = db.query("people", new String[]{"presence"}, "person_id=?", new String[]{personId}, null, null, null)) {
            if (!cursor.moveToFirst()) return EntryTransition.Presence.UNKNOWN;
            try { return EntryTransition.Presence.valueOf(cursor.getString(0)); }
            catch (RuntimeException ignored) { return EntryTransition.Presence.UNKNOWN; }
        }
    }

    private static boolean exists(SQLiteDatabase db, String table, String column, String value) {
        try (Cursor cursor = db.query(table, new String[]{column}, column + "=?", new String[]{value}, null, null, null, "1")) {
            return cursor.moveToFirst();
        }
    }

    private static void requireId(String value, String name) {
        if (value == null || value.isBlank() || value.length() > 120 || !value.matches("[A-Za-z0-9_-]+")) throw new IllegalArgumentException("Invalid " + name);
    }

    public static final class Result {
        public final boolean duplicate;
        public final boolean greet;
        public final EntryTransition.Presence presence;

        private Result(boolean duplicate, boolean greet, EntryTransition.Presence presence) {
            this.duplicate = duplicate;
            this.greet = greet;
            this.presence = presence;
        }
    }
}
