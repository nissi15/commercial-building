package rw.diamondhouse.data

import android.content.ContentValues
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import androidx.room.withTransaction
import org.json.JSONArray
import org.json.JSONObject
import rw.diamondhouse.data.db.DhDatabase
import java.security.MessageDigest

/** The whole building as one JSON text: what the online backup stores. */
class BuildingCopy(val json: String, val tenants: Int, val payments: Int, val rooms: Int) {
    val isEmpty get() = tenants == 0 && rooms == 0
    /** The same building always gives the same digest, so an unchanged one isn't sent again. */
    val digest: String by lazy { MessageDigest.getInstance("SHA-256").digest(json.toByteArray()).joinToString("") { "%02x".format(it) } }
}

/** Every table, parents before children, so they can be put back in this order. */
private val tables = listOf(
    "rooms", "tenants", "agreements", "agreement_rooms", "rent_changes", "payments", "repairs", "expenses", "audit_log", "closed_months", "documents",
)

suspend fun DhDatabase.copyOut(): BuildingCopy = withTransaction {
    val sql = openHelper.writableDatabase
    val all = JSONObject().put("schema", sql.version)
    tables.forEach { table ->
        val rows = JSONArray()
        sql.query("SELECT * FROM $table ORDER BY rowid").use { c ->
            while (c.moveToNext()) rows.put(JSONObject().apply { for (i in 0 until c.columnCount) put(c.getColumnName(i), c.value(i)) })
        }
        all.put(table, rows)
    }
    BuildingCopy(all.toString(), all.getJSONArray("tenants").length(), all.getJSONArray("payments").length(), all.getJSONArray("rooms").length())
}

/** Replaces everything on this phone with [json], or changes nothing if it can't be read. */
suspend fun DhDatabase.copyIn(json: String) = withTransaction {
    val sql = openHelper.writableDatabase
    val all = JSONObject(json)
    if (all.getInt("schema") > sql.version) throw EntryRefused("This copy was made by a newer version of the app. Update the app first.")
    eraseBuilding()
    tables.forEach { table ->
        // A copy from an older version of the app has no table for what came later.
        val rows = all.optJSONArray(table) ?: if (table == "documents") JSONArray() else all.getJSONArray(table)
        for (i in 0 until rows.length()) {
            val row = rows.getJSONObject(i)
            val values = ContentValues()
            row.keys().forEach { name ->
                when (val v = row.get(name)) {
                    JSONObject.NULL -> values.putNull(name)
                    is Number -> values.put(name, v.toLong())
                    else -> values.put(name, v as String)
                }
            }
            sql.insert(table, SQLiteDatabase.CONFLICT_ABORT, values)
        }
    }
}

/** Empties every table. Call it inside a transaction. Receipts start again from DH-0001. */
fun DhDatabase.eraseBuilding() {
    val sql = openHelper.writableDatabase
    // Children first.
    tables.reversed().forEach { sql.execSQL("DELETE FROM $it") }
    sql.execSQL("DELETE FROM sqlite_sequence")
}

private fun Cursor.value(i: Int): Any = when (getType(i)) {
    Cursor.FIELD_TYPE_NULL -> JSONObject.NULL
    Cursor.FIELD_TYPE_INTEGER -> getLong(i)
    else -> getString(i)
}
