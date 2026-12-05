package pl.emoaitab.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.time.OffsetDateTime
import java.util.UUID

/** Private app database. Persisted across process restarts and APK updates. */
class LocalAgenda(context: Context, databaseName: String = "iskra-agenda.db") : SQLiteOpenHelper(context, databaseName, null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE items(id TEXT PRIMARY KEY, request_id TEXT UNIQUE NOT NULL, kind TEXT NOT NULL, text TEXT NOT NULL, person_id TEXT, due_ms INTEGER, remind_ms INTEGER, notified INTEGER NOT NULL DEFAULT 0, delivered INTEGER NOT NULL DEFAULT 0, cancelled INTEGER NOT NULL DEFAULT 0, created_ms INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX reminder_due ON items(kind,cancelled,notified,remind_ms)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun add(kind: String, text: String, requestId: String, personId: String? = null, due: Long? = null, remind: Long? = null): String {
        require(kind in listOf("note", "event", "message") && text.isNotBlank() && text.length <= 1200)
        val id = UUID.randomUUID().toString()
        val values = ContentValues().apply {
            put("id", id); put("request_id", requestId); put("kind", kind); put("text", text.trim()); put("person_id", personId)
            if (due != null) put("due_ms", due)
            if (remind != null) put("remind_ms", remind)
            put("created_ms", System.currentTimeMillis())
        }
        writableDatabase.insertWithOnConflict("items", null, values, SQLiteDatabase.CONFLICT_IGNORE)
        readableDatabase.rawQuery("SELECT id FROM items WHERE request_id=?", arrayOf(requestId)).use { require(it.moveToFirst()); return it.getString(0) }
    }
    fun items(selection: String, args: Array<String> = emptyArray(), order: String = "COALESCE(due_ms,created_ms) ASC"): JSONArray {
        val output = JSONArray()
        readableDatabase.query("items", arrayOf("id", "kind", "text", "person_id", "due_ms", "remind_ms"), selection, args, null, null, order, "30").use { c ->
            while (c.moveToNext()) output.put(JSONObject().put("id", c.getString(0)).put("kind", c.getString(1)).put("text", c.getString(2))
                .put("person_id", if (c.isNull(3)) JSONObject.NULL else c.getString(3))
                .put("due_at", if (c.isNull(4)) JSONObject.NULL else java.time.Instant.ofEpochMilli(c.getLong(4)).atZone(java.time.ZoneId.of("Europe/Warsaw")).toOffsetDateTime().toString()))
        }
        return output
    }
    fun find(kind: String, query: String): JSONArray {
        require(kind == "note" || kind == "event")
        val phrase = query.trim().take(200).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        return items("kind=? AND cancelled=0 AND text LIKE ? ESCAPE '\\'", arrayOf(kind, "%$phrase%"), if (kind == "note") "created_ms DESC, rowid DESC" else "due_ms ASC, rowid ASC")
    }
    fun cancel(id: String, kind: String): Boolean {
        require(kind in listOf("note", "event", "message"))
        return writableDatabase.update("items", ContentValues().apply { put("cancelled", 1) }, "id=? AND kind=? AND cancelled=0", arrayOf(id, kind)) == 1
    }
    fun due(spoken: Boolean): JSONArray = items("kind='event' AND cancelled=0 AND ${if (spoken) "delivered" else "notified"}=0 AND remind_ms<=?", arrayOf(System.currentTimeMillis().toString()))
    fun messages(personId: String): JSONArray = items("kind='message' AND cancelled=0 AND delivered=0 AND person_id=?", arrayOf(personId))
    fun transferRecipient(sourceId: String, targetId: String): Int {
        require(sourceId != targetId && sourceId.isNotBlank() && targetId.isNotBlank())
        return writableDatabase.update("items", ContentValues().apply { put("person_id", targetId) }, "person_id=?", arrayOf(sourceId))
    }
    fun mark(id: String, column: String) {
        require(column in listOf("notified", "delivered", "cancelled"))
        writableDatabase.update("items", ContentValues().apply { put(column, 1) }, "id=?", arrayOf(id))
    }
    fun nextAlarm(): Long? = readableDatabase.rawQuery("SELECT MIN(remind_ms) FROM items WHERE kind='event' AND cancelled=0 AND notified=0", null).use {
        if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null
    }
    companion object {
        fun futureTime(value: String): Long = OffsetDateTime.parse(value).toInstant().toEpochMilli().also {
            require(it > System.currentTimeMillis()) { "event_must_be_in_future" }
        }
    }
}
