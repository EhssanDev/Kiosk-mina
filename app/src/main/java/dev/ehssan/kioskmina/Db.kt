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
    var updated: Long = 0,
    var gid: String = "",
    /** Local image file name (see Img.kt), empty = no photo. */
    var photo: String = "",
    /** Scanned barcode value, empty = none. */
    var barcode: String = "",
    /** Name of whoever last saved this product (for shared kiosks), empty = unset. */
    var by: String = ""
)

class Db(ctx: Context) : SQLiteOpenHelper(ctx.applicationContext, "kiosk_mina.db", null, 2) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE products(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, qty INTEGER, " +
                "sellPrice REAL, buyPrice REAL, created INTEGER, updated INTEGER, gid TEXT, " +
                "photo TEXT, barcode TEXT, by TEXT)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE products ADD COLUMN gid TEXT")
            db.execSQL("ALTER TABLE products ADD COLUMN photo TEXT")
            db.execSQL("ALTER TABLE products ADD COLUMN barcode TEXT")
            db.execSQL("ALTER TABLE products ADD COLUMN by TEXT")
            // Existing rows need a gid before they can be synced.
            db.rawQuery("SELECT id FROM products", null).use { c ->
                val ids = ArrayList<Long>()
                while (c.moveToNext()) ids.add(c.getLong(0))
                for (id in ids) {
                    db.execSQL(
                        "UPDATE products SET gid=?, updated=created WHERE id=?",
                        arrayOf<Any>(java.util.UUID.randomUUID().toString(), id)
                    )
                }
            }
        }
    }

    private fun values(p: Product): ContentValues {
        val v = ContentValues()
        v.put("name", p.name)
        v.put("qty", p.qty)
        v.put("sellPrice", p.sellPrice)
        if (p.buyPrice == null) v.putNull("buyPrice") else v.put("buyPrice", p.buyPrice)
        v.put("created", p.created)
        v.put("updated", p.updated)
        v.put("gid", p.gid)
        v.put("photo", p.photo)
        v.put("barcode", p.barcode)
        v.put("by", p.by)
        return v
    }

    private fun read(c: Cursor) = Product(
        c.getLong(0),
        c.getString(1) ?: "",
        c.getInt(2),
        c.getDouble(3),
        if (c.isNull(4)) null else c.getDouble(4),
        c.getLong(5),
        c.getLong(6),
        c.getString(7) ?: "",
        c.getString(8) ?: "",
        c.getString(9) ?: "",
        c.getString(10) ?: ""
    )

    private val cols = "id,name,qty,sellPrice,buyPrice,created,updated,gid,photo,barcode,by"

    fun insert(p: Product): Long = writableDatabase.insert("products", null, values(p))

    fun update(p: Product) {
        writableDatabase.update("products", values(p), "id=?", arrayOf(p.id.toString()))
    }

    fun delete(id: Long) {
        writableDatabase.delete("products", "id=?", arrayOf(id.toString()))
    }

    fun get(id: Long): Product? {
        readableDatabase.rawQuery("SELECT $cols FROM products WHERE id=?", arrayOf(id.toString())).use { c ->
            return if (c.moveToFirst()) read(c) else null
        }
    }

    fun getByGid(gid: String): Product? {
        readableDatabase.rawQuery("SELECT $cols FROM products WHERE gid=?", arrayOf(gid)).use { c ->
            return if (c.moveToFirst()) read(c) else null
        }
    }

    fun getByBarcode(barcode: String): Product? {
        if (barcode.isEmpty()) return null
        readableDatabase.rawQuery("SELECT $cols FROM products WHERE barcode=? LIMIT 1", arrayOf(barcode)).use { c ->
            return if (c.moveToFirst()) read(c) else null
        }
    }

    /** Applies a product that came from the cloud. Returns 1 if inserted, 2 if updated, 0 if ignored. */
    fun upsertRemote(p: Product): Int {
        val old = getByGid(p.gid)
        if (old == null) {
            writableDatabase.insert("products", null, values(p))
            return 1
        }
        if (p.updated < old.updated) return 0
        val p2 = Product(old.id, p.name, p.qty, p.sellPrice, p.buyPrice, p.created, p.updated, p.gid, p.photo, p.barcode, p.by)
        update(p2)
        return 2
    }

    fun deleteByGid(gid: String): Product? {
        val old = getByGid(gid) ?: return null
        delete(old.id)
        return old
    }

    fun clearAll(): List<Product> {
        val out = ArrayList<Product>()
        readableDatabase.rawQuery("SELECT $cols FROM products", null).use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        writableDatabase.delete("products", null, null)
        return out
    }

    fun all(): List<Product> {
        val out = ArrayList<Product>()
        readableDatabase.rawQuery("SELECT $cols FROM products ORDER BY name COLLATE NOCASE ASC", null).use { c ->
            while (c.moveToNext()) out.add(read(c))
        }
        return out
    }
}
