package id.yoga.studio

import android.widget.LinearLayout

val LEVELS = listOf("Pemula", "Menengah", "Lanjutan", "Semua level", "Privat", "Prenatal", "Anak-anak", "Lansia")

class KelasScreen(a: MainActivity) : ListScreen(a) {
    override val title = "Kelompok Kelas"
    private var data = listOf<Kelompok>()

    override fun buildTop(top: LinearLayout) {
        // tidak ada filter
    }

    override fun refresh() {
        data = Db.kelompokList()
        adapter.items = data.map { k ->
            val penuh = k.kapasitas > 0 && k.jumlahSiswa >= k.kapasitas
            val isi = "${k.jumlahSiswa}${if (k.kapasitas > 0) "/${k.kapasitas}" else ""} siswa"
            Row(
                k.id, k.nama,
                listOf(k.level, k.instruktur).filter { it.isNotBlank() }.joinToString(" • "),
                "$isi${if (penuh) " (penuh)" else ""}\n${Fmt.rupiah(k.biaya)}/bln",
                if (penuh) C.RED else C.GRAY
            )
        }
        summary.text = "${data.size} kelompok • ${data.sumOf { it.jumlahSiswa }} siswa aktif terbagi"
    }

    override fun onAdd() = form(null)

    override fun onClick(id: Long) {
        data.find { it.id == id }?.let { form(it) }
    }

    private fun form(k: Kelompok?) {
        val f = Form(a)
        val nama = f.text("Nama kelompok * (mis. Hatha Pagi A)", k?.nama)
        val levels = if (k != null && k.level.isNotEmpty() && k.level !in LEVELS) LEVELS + k.level else LEVELS
        val level = f.choice("Level", levels, levels.indexOf(k?.level ?: "").coerceAtLeast(0))
        val instr = f.text("Instruktur", k?.instruktur)
        val kap = f.number("Kapasitas maksimal (kosong = tanpa batas)", k?.kapasitas?.toLong())
        val biaya = f.number("Biaya per bulan (Rp)", k?.biaya)
        val cat = f.multi("Catatan", k?.catatan)

        a.showForm(
            if (k == null) "Kelompok baru" else "Edit kelompok", f,
            onDelete = if (k == null) null else ({ Db.delete("kelompok", k.id); a.refreshCurrent() }),
            deleteMsg = "Hapus kelompok ${k?.nama ?: ""}?\n\nJadwalnya ikut terhapus dan siswanya menjadi \"tanpa kelas\"."
        ) { close ->
            val n = nama.str()
            if (n.isEmpty()) { a.toast("Nama kelompok wajib diisi"); return@showForm }
            Db.saveKelompok(
                Kelompok(
                    id = k?.id ?: 0, nama = n, level = levels[level.selectedItemPosition],
                    instruktur = instr.str(), kapasitas = kap.str().toIntOrNull() ?: 0,
                    biaya = biaya.str().toLongOrNull() ?: 0, catatan = cat.str()
                )
            )
            a.toast("Kelompok tersimpan")
            close()
            a.refreshCurrent()
        }
    }
}
