package id.yoga.studio

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import java.io.File
import java.time.LocalDate

class MainActivity : Activity() {

    private lateinit var screens: List<Screen>
    private lateinit var tabs: List<TextView>
    private lateinit var content: FrameLayout
    private var cur = 0

    companion object {
        private const val REQ_BACKUP = 1
        private const val REQ_RESTORE = 2
        private const val REQ_CSV_SISWA = 3
        private const val REQ_CSV_BAYAR = 4
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        Db.init(this)

        content = FrameLayout(this).apply { setBackgroundColor(C.BG) }
        screens = listOf(
            DashboardScreen(this), SiswaScreen(this), KelasScreen(this),
            JadwalScreen(this), BayarScreen(this)
        )

        val names = listOf("🏠\nBeranda", "🧘\nSiswa", "👥\nKelas", "📅\nJadwal", "💰\nBayar")
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setBackgroundColor(C.WHITE)
            elevation = dp(8).toFloat()
        }
        tabs = names.mapIndexed { i, n ->
            label(n, 12f, C.GRAY).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(6), 0, dp(6))
                setOnClickListener { show(i) }
            }.also { bar.addView(it, lp(0, WRAP, 1f)) }
        }

        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(content, lp(MATCH, 0, 1f))
            addView(bar, lp())
        })
        show(saved?.getInt("tab") ?: 0)
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("tab", cur)
    }

    fun show(i: Int) {
        cur = i
        val s = screens[i]
        content.removeAllViews()
        content.addView(s.root, FrameLayout.LayoutParams(MATCH, MATCH))
        title = s.title
        tabs.forEachIndexed { k, t ->
            t.setTextColor(if (k == i) C.PRIMARY else C.GRAY)
            t.setTypeface(null, if (k == i) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
        }
        s.onShow()
    }

    fun refreshCurrent() {
        title = screens[cur].title
        screens[cur].onShow()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (cur != 0) show(0) else super.onBackPressed()
    }

    // ======================= MENU =======================

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(0, 1, 0, "Nama studio")
        menu.add(0, 2, 0, "Backup database")
        menu.add(0, 3, 0, "Restore database")
        menu.add(0, 4, 0, "Export CSV siswa")
        menu.add(0, 5, 0, "Export CSV pembayaran")
        menu.add(0, 6, 0, "Tentang")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        val tgl = LocalDate.now().toString().replace("-", "")
        when (item.itemId) {
            1 -> gantiNamaStudio()
            2 -> createDoc(REQ_BACKUP, "application/octet-stream", "yoga_backup_$tgl.db")
            3 -> startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),
                REQ_RESTORE
            )
            4 -> createDoc(REQ_CSV_SISWA, "text/csv", "siswa_$tgl.csv")
            5 -> createDoc(REQ_CSV_BAYAR, "text/csv", "pembayaran_$tgl.csv")
            6 -> AlertDialog.Builder(this).setTitle("Yoga Studio 1.0")
                .setMessage(
                    "Database siswa, kelompok kelas, jadwal, dan pembayaran yoga.\n\n" +
                            "Data tersimpan lokal di HP (SQLite). Lakukan Backup secara rutin " +
                            "dan simpan file backup di Google Drive / komputer."
                )
                .setPositiveButton("OK", null).show()
            else -> return super.onOptionsItemSelected(item)
        }
        return true
    }

    private fun createDoc(req: Int, mime: String, name: String) {
        val i = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mime)
            .putExtra(Intent.EXTRA_TITLE, name)
        startActivityForResult(i, req)
    }

    private fun gantiNamaStudio() {
        val e = EditText(this).apply {
            setText(studioName())
            setSelection(text.length)
        }
        val box = FrameLayout(this).apply {
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(e)
        }
        AlertDialog.Builder(this)
            .setTitle("Nama studio")
            .setView(box)
            .setPositiveButton("Simpan") { _, _ ->
                val n = e.str()
                if (n.isNotEmpty()) setStudioName(n)
                refreshCurrent()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    override fun onActivityResult(req: Int, res: Int, data: Intent?) {
        super.onActivityResult(req, res, data)
        if (res != RESULT_OK) return
        val uri = data?.data ?: return
        when (req) {
            REQ_BACKUP -> backup(uri)
            REQ_RESTORE -> confirm(
                "Restore akan MENGGANTI semua data saat ini dengan isi file backup. Lanjutkan?",
                "Restore"
            ) { restore(uri) }
            REQ_CSV_SISWA -> writeCsv(uri, Db.csvSiswa())
            REQ_CSV_BAYAR -> writeCsv(uri, Db.csvBayar())
        }
    }

    private fun backup(uri: Uri) {
        try {
            Db.close() // pastikan semua data sudah tertulis ke file
            val f = getDatabasePath(Db.NAME)
            if (!f.exists()) {
                toast("Database masih kosong")
                return
            }
            contentResolver.openOutputStream(uri)!!.use { out -> f.inputStream().use { it.copyTo(out) } }
            toast("Backup berhasil disimpan")
        } catch (e: Exception) {
            toast("Backup gagal: ${e.message}", true)
        }
    }

    private fun restore(uri: Uri) {
        val tmp = File(cacheDir, "restore.db")
        try {
            contentResolver.openInputStream(uri)!!.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
            if (!Db.validBackup(tmp)) {
                toast("File bukan backup Yoga Studio yang valid", true)
                return
            }
            Db.close()
            val dst = getDatabasePath(Db.NAME)
            dst.parentFile?.mkdirs()
            tmp.copyTo(dst, overwrite = true)
            for (ext in listOf("-journal", "-wal", "-shm")) File(dst.path + ext).delete()
            toast("Restore berhasil")
            refreshCurrent()
        } catch (e: Exception) {
            toast("Restore gagal: ${e.message}", true)
        } finally {
            tmp.delete()
        }
    }

    private fun writeCsv(uri: Uri, csv: String) {
        try {
            contentResolver.openOutputStream(uri)!!.use {
                // BOM UTF-8 agar Excel membaca karakter dengan benar
                it.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                it.write(csv.toByteArray(Charsets.UTF_8))
            }
            toast("Export CSV berhasil")
        } catch (e: Exception) {
            toast("Export gagal: ${e.message}", true)
        }
    }
}
