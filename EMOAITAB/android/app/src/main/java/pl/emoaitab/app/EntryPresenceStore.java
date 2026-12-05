package pl.emoaitab.app;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.nio.ByteBuffer;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.util.ArrayList;
import java.util.List;

/** Local, transactional person state and one-use entry events. Face images are never stored here. */
public final class EntryPresenceStore extends SQLiteOpenHelper {
    private static final String DATABASE = "emoaitab-presence.db";
    private static final int VERSION = 3;
    private static final String FACE_KEY_ALIAS = "emoaitab.face.profiles.aes";

    public EntryPresenceStore(Context context) {
        super(context, DATABASE, null, VERSION);
        setWriteAheadLoggingEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE people (person_id TEXT PRIMARY KEY NOT NULL, display_name TEXT NOT NULL, presence TEXT NOT NULL DEFAULT 'UNKNOWN', encrypted_embedding BLOB, encrypted_voice BLOB)");
        db.execSQL("CREATE TABLE entry_events (entry_id TEXT PRIMARY KEY NOT NULL, person_id TEXT NOT NULL, direction TEXT NOT NULL, confirmed INTEGER NOT NULL, created_at_ms INTEGER NOT NULL, greeting_state TEXT NOT NULL)");
        db.execSQL("CREATE INDEX entry_events_person_idx ON entry_events(person_id, created_at_ms)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE people ADD COLUMN encrypted_embedding BLOB");
        if (oldVersion < 3) db.execSQL("ALTER TABLE people ADD COLUMN encrypted_voice BLOB");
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

    /** Stores only a KeyStore-encrypted normalized SFace vector; no face image is persisted. */
    public synchronized void savePerson(String personId, String displayName, float[] embedding) {
        requireId(personId, "personId");
        if (displayName == null || displayName.trim().isEmpty() || displayName.length() > 80) throw new IllegalArgumentException("Invalid display name");
        if (embedding == null || embedding.length < 64 || embedding.length > 2048) throw new IllegalArgumentException("Invalid face embedding");
        ByteBuffer bytes = ByteBuffer.allocate(embedding.length * Float.BYTES);
        double norm = 0;
        for (float value : embedding) {
            if (!Float.isFinite(value)) throw new IllegalArgumentException("Invalid face embedding");
            bytes.putFloat(value);
            norm += value * value;
        }
        if (norm < 0.9 || norm > 1.1) throw new IllegalArgumentException("Face embedding must be normalized");
        ContentValues values = new ContentValues();
        values.put("person_id", personId);
        values.put("display_name", displayName.trim());
        values.put("encrypted_embedding", encrypt(bytes.array()));
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.insertWithOnConflict("people", null, values, SQLiteDatabase.CONFLICT_IGNORE);
            db.update("people", values, "person_id=?", new String[]{personId});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public synchronized List<PersonProfile> getPeople() {
        List<PersonProfile> people = new ArrayList<>();
        try (Cursor cursor = getReadableDatabase().query("people", new String[]{"person_id", "display_name", "presence", "encrypted_embedding"}, null, null, null, null, "display_name")) {
            while (cursor.moveToNext()) {
                float[] embedding = cursor.isNull(3) ? null : decryptEmbedding(cursor.getBlob(3));
                people.add(new PersonProfile(cursor.getString(0), cursor.getString(1), cursor.getString(2), embedding));
            }
        }
        return people;
    }

    public synchronized void saveVoice(String personId, float[] embedding) {
        requireId(personId, "personId");
        if (embedding == null || embedding.length != 128) throw new IllegalArgumentException("Invalid voice vector");
        double norm=0;
        for(float value:embedding) { if(!Float.isFinite(value)) throw new IllegalArgumentException("Invalid voice vector"); norm+=value*value; }
        if(norm <= 0) throw new IllegalArgumentException("Empty voice vector");
        ByteBuffer bytes=ByteBuffer.allocate(embedding.length*Float.BYTES);
        for(float value:embedding) bytes.putFloat((float)(value/Math.sqrt(norm)));
        ContentValues values=new ContentValues(); values.put("encrypted_voice",encrypt(bytes.array()));
        if(getWritableDatabase().update("people",values,"person_id=?",new String[]{personId})!=1) throw new IllegalArgumentException("Unknown person");
    }

    public synchronized List<PersonProfile> getVoiceProfiles() {
        List<PersonProfile> people=new ArrayList<>();
        try(Cursor cursor=getReadableDatabase().query("people",new String[]{"person_id","display_name","presence","encrypted_voice"},"encrypted_voice IS NOT NULL",null,null,null,null)) {
            while(cursor.moveToNext()) people.add(new PersonProfile(cursor.getString(0),cursor.getString(1),cursor.getString(2),decryptEmbedding(cursor.getBlob(3))));
        }
        return people;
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

    /** Explicitly confirmed duplicate; retains target face, transfers voice and historical events. */
    public synchronized void mergePersonInto(String sourceId, String targetId) {
        requireId(sourceId, "sourceId"); requireId(targetId, "targetId");
        if (sourceId.equals(targetId)) throw new IllegalArgumentException("Same person");
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (!exists(db, "people", "person_id", targetId)) throw new IllegalArgumentException("Unknown target");
            if (!exists(db, "people", "person_id", sourceId)) { db.setTransactionSuccessful(); return; }
            try (Cursor voices = db.rawQuery("SELECT encrypted_voice FROM people WHERE person_id=?", new String[]{sourceId})) {
                if (voices.moveToFirst() && !voices.isNull(0)) {
                    ContentValues voice = new ContentValues(); voice.put("encrypted_voice", voices.getBlob(0));
                    if (db.update("people", voice, "person_id=? AND encrypted_voice IS NULL", new String[]{targetId}) != 1)
                        throw new IllegalStateException("Both profiles have voices; resolve explicitly before merging");
                }
            }
            ContentValues target = new ContentValues(); target.put("person_id", targetId);
            db.update("entry_events", target, "person_id=?", new String[]{sourceId});
            db.delete("people", "person_id=?", new String[]{sourceId});
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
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

    public static final class PersonProfile {
        public final String personId;
        public final String displayName;
        public final String presence;
        public final float[] embedding;
        private PersonProfile(String id, String name, String state, float[] vector) {
            personId = id; displayName = name; presence = state; embedding = vector;
        }
    }

    private static byte[] encrypt(byte[] clear) {
        try {
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, faceKey());
            byte[] iv = cipher.getIV();
            byte[] encrypted = cipher.doFinal(clear);
            return ByteBuffer.allocate(1 + iv.length + encrypted.length).put((byte) iv.length).put(iv).put(encrypted).array();
        } catch (Exception error) { throw new IllegalStateException("Unable to encrypt local face profile", error); }
    }

    private static float[] decryptEmbedding(byte[] stored) {
        try {
            ByteBuffer input = ByteBuffer.wrap(stored);
            int ivLength = Byte.toUnsignedInt(input.get());
            if (ivLength != 12 || input.remaining() <= ivLength) throw new IllegalArgumentException("Invalid face profile");
            byte[] iv = new byte[ivLength]; input.get(iv);
            byte[] encrypted = new byte[input.remaining()]; input.get(encrypted);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, faceKey(), new GCMParameterSpec(128, iv));
            ByteBuffer vector = ByteBuffer.wrap(cipher.doFinal(encrypted));
            if (vector.remaining() == 0 || vector.remaining() % Float.BYTES != 0) throw new IllegalArgumentException("Invalid face embedding");
            float[] result = new float[vector.remaining() / Float.BYTES];
            for (int i = 0; i < result.length; i++) result[i] = vector.getFloat();
            return result;
        } catch (Exception error) { throw new IllegalStateException("Unable to read local face profile", error); }
    }

    private static SecretKey faceKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        java.security.Key existing = store.getKey(FACE_KEY_ALIAS, null);
        if (existing instanceof SecretKey) return (SecretKey) existing;
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(FACE_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }
}
