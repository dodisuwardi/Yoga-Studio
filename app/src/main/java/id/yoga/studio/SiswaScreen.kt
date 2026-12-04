package id.yoga.studio

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner

class SiswaScreen(a: MainActivity) : ListScreen(a) {
    override val title = "Data Siswa"
    private var data = listOf<Siswa>()
    private var kelompok = listOf<Kelompok>()
    private lateinit var cari: EditText
    private lateinit var spStatus: Spinner
    private lateinit var spKelas: Spinner

    override fun buildTop(top: LinearLayout) {
        cari = EditText(a).apply {
            hint = "🔍  Cari nama / telepon"
            inputType = InputType.TYPE_CLASS_TEXT
            maxLines = 1
            background = rounded(C.WHITE, a.dp(8).toFloat(), a.dp(1), C.LINE)
            setPadding(a.dp(12), a.dp(10), a.dp(12), a.dp(10))
            onChange { refresh() }
        }
        top.addView(cari, lp())

        spStatus = a.spinner(listOf("Aktif", "Nonaktif", "Semua status"))
        spStatus.onPick { refresh() }
        spKelas = a.spinner(listOf("Semua kelas"))
        spKelas.onPick { refresh() }
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(spStatus, lp(0, WRAP, 1f))
        row.addView(spKelas, lp(0, WRAP, 1.4f))
        top.addView(row, lp())
    }

    override fun onShow() {
        // Muat ulang pilihan kelas (bisa berubah dari tab Kelas), pertahankan pilihan lama.
        val oldId = selectedKelompokId()
        kelompok = Db.kelompokList()
        val items = listOf("Semua kelas", "Tanpa kelas") + kelompok.map { it.nama }
        val sel = when (oldId) {
            0L -> 0
            -1L -> 1
            else -> kelompok.indexOfFirst { it.id == oldId }.let { if (it < 0) 0 else it + 2 }
        }
        spKelas.setItems(items, sel)
        refresh()
    }

    private fun selectedKelompokId(): Long {
        val p = spKelas.selectedItemPosition
        return when {
            p <= 0 -> 0L
            p == 1 -> -1L
            else -> kelompok.getOrNull(p - 2)?.id ?: 0L
        }
    }

    override fun refresh() {
        val status = when (spStatus.selectedItemPosition) { 0 -> 1; 1 -> 2; else -> 0 }
        data = Db.siswaList(cari.str(), status, selectedKelompokId())
        adapter.items = data.map { s ->
            val (txt, col) = statusText(s)
            Row(
                s.id, s.nama,
                listOf(s.kelompokNama.ifEmpty { "Tanpa kelas" }, s.telepon).filter { it.isNotBlank() }
                    .joinToString(" • "),
                txt, col
            )
        }
        summary.text = "${data.size} siswa • status bayar ${Fmt.periode(Fmt.periodeNow())}"
    }

    override fun onAdd() = form(null)

    override fun onClick(id: Long) {
        data.find { it.id == id }?.let { detail(it) }
    }

    override fun onLongClick(id: Long) {
        data.find { it.id == id }?.let { form(it) }
    }

    private fun detail(s: Siswa) {
        val sb = StringBuilder()
        sb.append("Kelas: ${s.kelompokNama.ifEmpty { "-" }}\n")
        sb.append("Telepon: ${s.telepon.ifEmpty { "-" }}\n")
        if (s.email.isNotEmpty()) sb.append("Email: ${s.email}\n")
        if (s.tglLahir.isNotEmpty()) {
            val u = Fmt.umur(s.tglLahir)
            sb.append("Tgl lahir: ${Fmt.tgl(s.tglLahir)}${if (u != null) " ($u th)" else ""}\n")
        }
        sb.append("Terdaftar: ${Fmt.tgl(s.tglDaftar)}\n")
        sb.append("Status: ${if (s.aktif) "Aktif" else "Nonaktif"} • ${statusText(s).first}\n")
        if (s.catatan.isNotEmpty()) sb.append("\nCatatan:\n${s.catatan}\n")

        val riwayat = Db.bayarList(siswaId = s.id)
        sb.append("\nRiwayat pembayaran (${riwayat.size}):\n")
        if (riwayat.isEmpty()) sb.append("  belum ada\n")
        for (b in riwayat.take(12)) {
            sb.append("• ${Fmt.periode(b.periode)} — ${Fmt.rupiah(b.jumlah)} (${b.metode}, ${Fmt.tgl(b.tanggal)})\n")
        }
        if (riwayat.size > 12) sb.append("  … dan ${riwayat.size - 12} lainnya (lihat tab Bayar)\n")
        val total = riwayat.sumOf { it.jumlah }
        if (total > 0) sb.append("\nTotal dibayar: ${Fmt.rupiah(total)}")

        val b = AlertDialog.Builder(a)
            .setTitle(s.nama)
            .setMessage(sb)
            .setPositiveButton("+ Bayar") { _, _ -> formBayar(a, null, s.id) }
            .setNegativeButton("Edit") { _, _ -> form(s) }
        if (s.telepon.isNotBlank()) b.setNeutralButton("WhatsApp") { _, _ -> a.openWa(s.telepon) }
        b.show()
    }

    private fun form(s: Siswa?) {
        val ks = Db.kelompokList()
        val f = Form(a)
        val nama = f.text("Nama lengkap *", s?.nama)
        val telp = f.text("No. telepon / WhatsApp", s?.telepon, InputType.TYPE_CLASS_PHONE)
        val email = f.text(
            "Email", s?.email,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        )
        val lahir = f.date("Tanggal lahir (tekan lama untuk mengosongkan)", s?.tglLahir ?: "", allowEmpty = true)
        val daftar = f.date("Tanggal daftar", s?.tglDaftar?.takeIf { it.isNotEmpty() } ?: Fmt.today())

        val kelItems = listOf("— Tanpa kelas —") + ks.map {
            "${it.nama} (${it.jumlahSiswa}${if (it.kapasitas > 0) "/${it.kapasitas}" else ""})"
        }
        // Siswa baru: default ikut filter kelas yang sedang dipilih
        val targetKel = if (s != null) s.kelompokId else selectedKelompokId()
        val kelSel = ks.indexOfFirst { it.id == targetKel }.let { if (it < 0) 0 else it + 1 }
        val kel = f.choice("Kelompok kelas", kelItems, kelSel)
        val aktif = f.check("Siswa aktif", s?.aktif ?: true)
        val cat = f.multi("Catatan (kondisi fisik, cedera, dll.)", s?.catatan)

        a.showForm(
            if (s == null) "Siswa baru" else "Edit siswa", f,
            onDelete = if (s == null) null else ({ Db.delete("siswa", s.id); a.refreshCurrent() }),
            deleteMsg = "Hapus ${s?.nama ?: "siswa"} beserta SELURUH riwayat pembayarannya?\n\n" +
                    "Jika siswa berhenti, sebaiknya cukup hilangkan centang \"Siswa aktif\"."
        ) { close ->
            val n = nama.str()
            if (n.isEmpty()) { a.toast("Nama wajib diisi"); return@showForm }
            val k = if (kel.selectedItemPosition == 0) null else ks[kel.selectedItemPosition - 1]

            if (k != null && aktif.isChecked && k.kapasitas > 0) {
                val sudahDiKelas = s != null && s.aktif && s.kelompokId == k.id
                if (!sudahDiKelas && k.jumlahSiswa >= k.kapasitas) {
                    a.toast("Kelas ${k.nama} sudah penuh (${k.jumlahSiswa}/${k.kapasitas})", true)
                    return@showForm
                }
            }
            Db.saveSiswa(
                Siswa(
                    id = s?.id ?: 0, nama = n, telepon = telp.str(), email = email.str(),
                    tglLahir = lahir.iso, tglDaftar = daftar.iso, kelompokId = k?.id,
                    aktif = aktif.isChecked, catatan = cat.str()
                )
            )
            a.toast("Data siswa tersimpan")
            close()
            a.refreshCurrent()
        }
    }
}
