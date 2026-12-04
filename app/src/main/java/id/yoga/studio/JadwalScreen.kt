package id.yoga.studio

import android.widget.LinearLayout
import android.widget.Spinner

class JadwalScreen(a: MainActivity) : ListScreen(a) {
    override val title = "Jadwal Yoga"
    private var data = listOf<Jadwal>()
    private lateinit var spHari: Spinner

    override fun buildTop(top: LinearLayout) {
        spHari = a.spinner(listOf("Semua hari") + Fmt.HARI, 0)
        spHari.onPick { refresh() }
        top.addView(spHari, lp())
    }

    override fun refresh() {
        val hari = spHari.selectedItemPosition       // 0 = semua, 1..7 = Senin..Minggu
        data = Db.jadwalList(hari)
        val rows = ArrayList<Row>()
        var lastHari = 0
        for (j in data) {
            if (hari == 0 && j.hari != lastHari) {
                lastHari = j.hari
                val tanda = if (j.hari == Fmt.hariIni()) "  • hari ini" else ""
                rows.add(Row(-j.hari.toLong(), Fmt.HARI[j.hari - 1].uppercase() + tanda, header = true))
            }
            rows.add(
                Row(
                    j.id,
                    "${Fmt.jam(j.mulai)}–${Fmt.jam(j.selesai)}   ${j.kelompokNama}",
                    listOf(j.level, j.instruktur, j.lokasi).filter { it.isNotBlank() }.joinToString(" • "),
                    "${j.jumlahSiswa} siswa"
                )
            )
        }
        adapter.items = rows
        val totalMenit = data.sumOf { it.selesai - it.mulai }
        summary.text = "${data.size} sesi • total ${totalMenit / 60} jam ${totalMenit % 60} menit per minggu"
    }

    override fun onAdd() = form(null)

    override fun onClick(id: Long) {
        data.find { it.id == id }?.let { form(it) }
    }

    private fun form(j: Jadwal?) {
        val ks = Db.kelompokList()
        if (ks.isEmpty()) {
            a.toast("Buat kelompok kelas dulu di tab Kelas", true)
            return
        }
        val f = Form(a)
        val kel = f.choice(
            "Kelompok kelas *",
            ks.map { "${it.nama}${if (it.instruktur.isNotBlank()) " — ${it.instruktur}" else ""}" },
            ks.indexOfFirst { it.id == j?.kelompokId }.coerceAtLeast(0)
        )
        val defHari = j?.hari ?: spHari.selectedItemPosition.takeIf { it > 0 } ?: Fmt.hariIni()
        val hari = f.choice("Hari", Fmt.HARI, defHari - 1)
        val mulai = f.time("Jam mulai", j?.mulai ?: (7 * 60))
        val selesai = f.time("Jam selesai", j?.selesai ?: (8 * 60 + 30))
        val lokasi = f.text("Ruang / lokasi (mis. Studio 1, Taman)", j?.lokasi)

        a.showForm(
            if (j == null) "Jadwal baru" else "Edit jadwal", f,
            onDelete = if (j == null) null else ({ Db.delete("jadwal", j.id); a.refreshCurrent() }),
            deleteMsg = "Hapus jadwal ini?"
        ) { close ->
            if (selesai.minutes <= mulai.minutes) {
                a.toast("Jam selesai harus setelah jam mulai"); return@showForm
            }
            val baru = Jadwal(
                id = j?.id ?: 0, kelompokId = ks[kel.selectedItemPosition].id,
                hari = hari.selectedItemPosition + 1, mulai = mulai.minutes,
                selesai = selesai.minutes, lokasi = lokasi.str()
            )
            val bentrok = Db.jadwalBentrok(baru)
            if (bentrok != null) {
                a.toast("Bentrok: $bentrok", true); return@showForm
            }
            Db.saveJadwal(baru)
            a.toast("Jadwal tersimpan")
            close()
            a.refreshCurrent()
        }
    }
}
