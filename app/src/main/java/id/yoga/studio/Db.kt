package id.yoga.studio

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.io.File

// ======================= MODEL =======================

data class Kelompok(
    val id: Long = 0,
    val nama: String,
    val level: String = "",
    val instruktur: String = "",
    val kapasitas: Int = 0,      // 0 = tanpa batas
    val biaya: Long = 0,         // rupiah per bulan
    val catatan: String = "",
    val jumlahSiswa: Int = 0     // hitungan siswa aktif (hasil query)
)

enum class StatusBayar { LUNAS, KURANG, BELUM }

data class Siswa(
    val id: Long = 0,
    val nama: String,
    val telepon: String = "",
    val email: String = "",
    val tglLahir: String = "",   // yyyy-MM-dd, boleh kosong
    val tglDaftar: String = "",  // yyyy-MM-dd
    val kelompokId: Long? = null,
    val aktif: Boolean = true,
    val catatan: String = "",
    // hasil query
    val kelompokNama: String = "",
    val biaya: Long = 0,         // biaya kelompok per bulan
    val dibayar: Long = 0        // total bayar periode berjalan
) {
    val status: StatusBayar
        get() = when {
            dibayar <= 0 -> StatusBayar.BELUM
            biaya > 0 && dibayar < biaya -> StatusBayar.KURANG
            else -> StatusBayar.LUNAS
        }
    val sisa: Long get() = if (biaya > dibayar) biaya - dibayar else 0
}

data class Jadwal(
    val id: Long = 0,
    val kelompokId: Long,
    val hari: Int,               // 1=Senin .. 7=Minggu
    val mulai: Int,              // menit sejak 00:00
    val selesai: Int,
    val lokasi: String = "",
    // hasil query
    val kelompokNama: String = "",
    val instruktur: String = "",
    val level: String = "",
    val jumlahSiswa: Int = 0
)

data class Bayar(
    val id: Long = 0,
    val siswaId: Long,
    val tanggal: String,         // yyyy-MM-dd
    val periode: String,         // yyyy-MM (bulan iuran)
    val jumlah: Long,
    val metode: String = "",
    val keterangan: String = "",
    // hasil query
    val siswaNama: String = "",
    val siswaTelp: String = ""
)

// ======================= HELPER =======================

class DbHelper(ctx: Context) : SQLiteOpenHelper(ctx, Db.NAME, null, 1) {
    init {
        // Satu file .db saja (tanpa -wal) supaya backup/restore cukup copy file.
        setWriteAheadLoggingEnabled(false)
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE kelompok(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nama TEXT NOT NULL,
                level TEXT,
                instruktur TEXT,
                kapasitas INTEGER NOT NULL DEFAULT 0,
                biaya INTEGER NOT NULL DEFAULT 0,
                catatan TEXT)"""
        )
        db.execSQL(
            """CREATE TABLE siswa(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nama TEXT NOT NULL,
                telepon TEXT,
                email TEXT,
                tgl_lahir TEXT,
                tgl_daftar TEXT,
                kelompok_id INTEGER REFERENCES kelompok(id) ON DELETE SET NULL,
                aktif INTEGER NOT NULL DEFAULT 1,
                catatan TEXT)"""
        )
        db.execSQL(
            """CREATE TABLE jadwal(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                kelompok_id INTEGER NOT NULL REFERENCES kelompok(id) ON DELETE CASCADE,
                hari INTEGER NOT NULL,
                jam_mulai INTEGER NOT NULL,
                jam_selesai INTEGER NOT NULL,
                lokasi TEXT)"""
        )
        db.execSQL(
            """CREATE TABLE pembayaran(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                siswa_id INTEGER NOT NULL REFERENCES siswa(id) ON DELETE CASCADE,
                tanggal TEXT NOT NULL,
                periode TEXT NOT NULL,
                jumlah INTEGER NOT NULL,
                metode TEXT,
                keterangan TEXT)"""
        )
        db.execSQL("CREATE INDEX ix_siswa_kelompok ON siswa(kelompok_id)")
        db.execSQL("CREATE INDEX ix_jadwal_hari ON jadwal(hari, jam_mulai)")
        db.execSQL("CREATE INDEX ix_bayar_periode ON pembayaran(periode)")
        db.execSQL("CREATE INDEX ix_bayar_siswa ON pembayaran(siswa_id, periode)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Versi 1: belum ada migrasi.
    }
}

private fun Cursor.s(c: String): String = getString(getColumnIndexOrThrow(c)) ?: ""
private fun Cursor.l(c: String): Long = getLong(getColumnIndexOrThrow(c))
private fun Cursor.i(c: String): Int = getInt(getColumnIndexOrThrow(c))
private fun Cursor.ln(c: String): Long? {
    val i = getColumnIndexOrThrow(c)
    return if (isNull(i)) null else getLong(i)
}

object Db {
    const val NAME = "yoga.db"
    private var app: Context? = null
    private var helper: DbHelper? = null

    val db: SQLiteDatabase
        get() {
            val h = helper ?: DbHelper(app!!).also { helper = it }
            return h.writableDatabase
        }

    fun init(ctx: Context) {
        app = ctx.applicationContext
    }

    fun close() {
        helper?.close()
        helper = null
    }

    private inline fun <T> query(sql: String, args: Array<String>, map: (Cursor) -> T): List<T> =
        db.rawQuery(sql, args).use { c ->
            val out = ArrayList<T>(c.count)
            while (c.moveToNext()) out.add(map(c))
            out
        }

    private fun scalar(sql: String, args: Array<String>): Long =
        db.rawQuery(sql, args).use { if (it.moveToFirst()) it.getLong(0) else 0L }

    private fun save(table: String, id: Long, cv: ContentValues): Long =
        if (id == 0L) db.insertOrThrow(table, null, cv)
        else {
            db.update(table, cv, "id=?", arrayOf(id.toString()))
            id
        }

    fun delete(table: String, id: Long) {
        db.delete(table, "id=?", arrayOf(id.toString()))
    }

    // ---------------- KELOMPOK ----------------

    fun kelompokList(): List<Kelompok> = query(
        """SELECT k.*,
             (SELECT COUNT(*) FROM siswa s WHERE s.kelompok_id=k.id AND s.aktif=1) AS n
           FROM kelompok k ORDER BY k.nama COLLATE NOCASE""", arrayOf<String>()
    ) {
        Kelompok(
            id = it.l("id"), nama = it.s("nama"), level = it.s("level"),
            instruktur = it.s("instruktur"), kapasitas = it.i("kapasitas"),
            biaya = it.l("biaya"), catatan = it.s("catatan"), jumlahSiswa = it.i("n")
        )
    }

    fun saveKelompok(k: Kelompok): Long = save("kelompok", k.id, ContentValues().apply {
        put("nama", k.nama)
        put("level", k.level)
        put("instruktur", k.instruktur)
        put("kapasitas", k.kapasitas)
        put("biaya", k.biaya)
        put("catatan", k.catatan)
    })

    // ---------------- SISWA ----------------

    /**
     * status: 0 = semua, 1 = aktif, 2 = nonaktif
     * kelompokId: 0 = semua, -1 = tanpa kelas, >0 = kelompok tertentu
     */
    fun siswaList(cari: String = "", status: Int = 0, kelompokId: Long = 0): List<Siswa> {
        val args = arrayListOf(Fmt.periodeNow(), "%$cari%", "%$cari%")
        val w = StringBuilder("WHERE (s.nama LIKE ? OR IFNULL(s.telepon,'') LIKE ?)")
        when (status) {
            1 -> w.append(" AND s.aktif=1")
            2 -> w.append(" AND s.aktif=0")
        }
        when {
            kelompokId == -1L -> w.append(" AND s.kelompok_id IS NULL")
            kelompokId > 0 -> {
                w.append(" AND s.kelompok_id=?"); args.add(kelompokId.toString())
            }
        }
        return query(
            """SELECT s.*, IFNULL(k.nama,'') AS k_nama, IFNULL(k.biaya,0) AS k_biaya,
                 (SELECT IFNULL(SUM(p.jumlah),0) FROM pembayaran p
                   WHERE p.siswa_id=s.id AND p.periode=?) AS dibayar
               FROM siswa s LEFT JOIN kelompok k ON k.id=s.kelompok_id
               $w ORDER BY s.nama COLLATE NOCASE""", args.toTypedArray()
        ) {
            Siswa(
                id = it.l("id"), nama = it.s("nama"), telepon = it.s("telepon"),
                email = it.s("email"), tglLahir = it.s("tgl_lahir"), tglDaftar = it.s("tgl_daftar"),
                kelompokId = it.ln("kelompok_id"), aktif = it.i("aktif") == 1,
                catatan = it.s("catatan"), kelompokNama = it.s("k_nama"),
                biaya = it.l("k_biaya"), dibayar = it.l("dibayar")
            )
        }
    }

    fun saveSiswa(s: Siswa): Long = save("siswa", s.id, ContentValues().apply {
        put("nama", s.nama)
        put("telepon", s.telepon)
        put("email", s.email)
        put("tgl_lahir", s.tglLahir)
        put("tgl_daftar", s.tglDaftar)
        if (s.kelompokId == null) putNull("kelompok_id") else put("kelompok_id", s.kelompokId)
        put("aktif", if (s.aktif) 1 else 0)
        put("catatan", s.catatan)
    })

    // ---------------- JADWAL ----------------

    /** hari: 0 = semua hari */
    fun jadwalList(hari: Int = 0): List<Jadwal> {
        val where = if (hari > 0) "WHERE j.hari=?" else ""
        val args: Array<String> = if (hari > 0) arrayOf(hari.toString()) else arrayOf<String>()
        return query(
            """SELECT j.*, k.nama AS k_nama, IFNULL(k.instruktur,'') AS k_instr,
                 IFNULL(k.level,'') AS k_level,
                 (SELECT COUNT(*) FROM siswa s WHERE s.kelompok_id=k.id AND s.aktif=1) AS n
               FROM jadwal j JOIN kelompok k ON k.id=j.kelompok_id
               $where ORDER BY j.hari, j.jam_mulai""", args
        ) {
            Jadwal(
                id = it.l("id"), kelompokId = it.l("kelompok_id"), hari = it.i("hari"),
                mulai = it.i("jam_mulai"), selesai = it.i("jam_selesai"), lokasi = it.s("lokasi"),
                kelompokNama = it.s("k_nama"), instruktur = it.s("k_instr"),
                level = it.s("k_level"), jumlahSiswa = it.i("n")
            )
        }
    }

    fun saveJadwal(j: Jadwal): Long = save("jadwal", j.id, ContentValues().apply {
        put("kelompok_id", j.kelompokId)
        put("hari", j.hari)
        put("jam_mulai", j.mulai)
        put("jam_selesai", j.selesai)
        put("lokasi", j.lokasi)
    })

    /** Cek bentrok: kelompok sama, ruang sama, atau instruktur sama di jam yang tumpang tindih. */
    fun jadwalBentrok(j: Jadwal): String? {
        val instr = db.rawQuery(
            "SELECT IFNULL(instruktur,'') FROM kelompok WHERE id=?", arrayOf(j.kelompokId.toString())
        ).use { if (it.moveToFirst()) it.getString(0) else "" }.trim()
        val lokasi = j.lokasi.trim()
        val overlap = jadwalList(j.hari).filter { it.id != j.id && it.mulai < j.selesai && it.selesai > j.mulai }
        for (o in overlap) {
            val jam = "${Fmt.jam(o.mulai)}–${Fmt.jam(o.selesai)}"
            if (o.kelompokId == j.kelompokId)
                return "Kelompok ini sudah punya jadwal $jam di hari yang sama."
            if (lokasi.isNotEmpty() && o.lokasi.trim().equals(lokasi, ignoreCase = true))
                return "Ruang \"${o.lokasi}\" sudah dipakai ${o.kelompokNama} pukul $jam."
            if (instr.isNotEmpty() && o.instruktur.trim().equals(instr, ignoreCase = true))
                return "Instruktur $instr sudah mengajar ${o.kelompokNama} pukul $jam."
        }
        return null
    }

    // ---------------- PEMBAYARAN ----------------

    fun bayarList(periode: String = "", siswaId: Long = 0): List<Bayar> {
        val cond = ArrayList<String>()
        val args = ArrayList<String>()
        if (periode.isNotEmpty()) { cond.add("p.periode=?"); args.add(periode) }
        if (siswaId > 0) { cond.add("p.siswa_id=?"); args.add(siswaId.toString()) }
        val where = if (cond.isEmpty()) "" else "WHERE " + cond.joinToString(" AND ")
        return query(
            """SELECT p.*, s.nama AS s_nama, IFNULL(s.telepon,'') AS s_telp
               FROM pembayaran p JOIN siswa s ON s.id=p.siswa_id
               $where ORDER BY p.tanggal DESC, p.id DESC""", args.toTypedArray()
        ) {
            Bayar(
                id = it.l("id"), siswaId = it.l("siswa_id"), tanggal = it.s("tanggal"),
                periode = it.s("periode"), jumlah = it.l("jumlah"), metode = it.s("metode"),
                keterangan = it.s("keterangan"), siswaNama = it.s("s_nama"), siswaTelp = it.s("s_telp")
            )
        }
    }

    fun saveBayar(b: Bayar): Long = save("pembayaran", b.id, ContentValues().apply {
        put("siswa_id", b.siswaId)
        put("tanggal", b.tanggal)
        put("periode", b.periode)
        put("jumlah", b.jumlah)
        put("metode", b.metode)
        put("keterangan", b.keterangan)
    })

    fun adaBayar(siswaId: Long, periode: String, kecualiId: Long): Boolean = scalar(
        "SELECT COUNT(*) FROM pembayaran WHERE siswa_id=? AND periode=? AND id<>?",
        arrayOf(siswaId.toString(), periode, kecualiId.toString())
    ) > 0

    // ---------------- EXPORT / BACKUP ----------------

    private fun csv(v: Any?): String {
        val s = v?.toString() ?: ""
        return if (s.any { it == ',' || it == '"' || it == '\n' || it == ';' })
            "\"" + s.replace("\"", "\"\"") + "\"" else s
    }

    private fun csvLine(vararg v: Any?) = v.joinToString(",") { csv(it) } + "\r\n"

    fun csvSiswa(): String {
        val sb = StringBuilder(csvLine("ID", "Nama", "Telepon", "Email", "Tgl Lahir", "Tgl Daftar",
            "Kelompok", "Aktif", "Status ${Fmt.periodeNow()}", "Catatan"))
        for (s in siswaList()) sb.append(
            csvLine(s.id, s.nama, s.telepon, s.email, s.tglLahir, s.tglDaftar, s.kelompokNama,
                if (s.aktif) "Ya" else "Tidak", s.status.name, s.catatan)
        )
        return sb.toString()
    }

    fun csvBayar(): String {
        val sb = StringBuilder(csvLine("ID", "Tanggal", "Periode", "Siswa", "Jumlah", "Metode", "Keterangan"))
        for (b in bayarList()) sb.append(
            csvLine(b.id, b.tanggal, b.periode, b.siswaNama, b.jumlah, b.metode, b.keterangan)
        )
        return sb.toString()
    }

    /** Cek file backup: header SQLite + tabel lengkap. */
    fun validBackup(f: File): Boolean {
        val head = ByteArray(16)
        val n = f.inputStream().use { it.read(head) }
        if (n < 16 || String(head, Charsets.US_ASCII) != "SQLite format 3\u0000") return false
        return try {
            SQLiteDatabase.openDatabase(f.path, null, SQLiteDatabase.OPEN_READONLY).use { d ->
                d.rawQuery(
                    "SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('kelompok','siswa','jadwal','pembayaran')",
                    null
                ).use { it.moveToFirst() && it.getInt(0) == 4 }
            }
        } catch (e: Exception) {
            false
        }
    }
}
