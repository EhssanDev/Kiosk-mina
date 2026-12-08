package dev.ehssan.kioskmina

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class Product(
    val id: Long,
    var name: String,
    var qty: Int,
    var sellPrice: Double,
    /** Optional: null means "not recorded". */
    var buyPrice: Double?,
    val created: Long,
    var updated: Long = 0
)

class Db(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "kiosk_mina.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE products(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, qty INTEGER, " +
                "sellPrice REAL, buyPrice REAL, created INTEGER, updated INTEGER)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // No schema changes yet.
    }

    private fun values(p: Product): ContentValues {
        val v = ContentValues()
        v.put("name", p.name)
        v.put("qty", p.qty)
        v.put("sellPrice", p.sellPrice)
        if (p.buyPrice == null) v.putNull("buyPrice") else v.put("buyPrice", p.buyPrice)
        v.put("created", p.created)
        v.put("updated", p.updated)
        return v
    }

    private fun read(c: Cursor) = Product(
        c.getLong(0),
        c.getString(1) ?: "",
        c.getInt(2),
        c.getDouble(3),
        if (c.isNull(4)) null else c.getDouble(4),
        c.getLong(5),
        c.getLong(6)
    )

    private val cols = "id,name,qty,sellPrice,buyPrice,created,updated"

    fun insert(p: Product): Long = writableDatabase.insert("products", null, values(p))

    fun update(p: Product) {
        writableDatabase.update("products", values(p), "id=?", arrayOf(p.id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("products", "id=?", arrayOf(id.toString()))
    }

    fun all(): List<Product> {
        val out = ArrayList<Product>()
        readableDatabase.rawQuery("SELECT $cols FROM products ORDER BY name COLLATE NOCASE ASC", null).use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        return out
    }
}
