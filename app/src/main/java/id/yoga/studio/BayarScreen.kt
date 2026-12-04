package id.yoga.studio

import android.widget.LinearLayout
import android.widget.Spinner

val METODE = listOf("Tunai", "Transfer", "QRIS", "E-wallet", "Lainnya")

class BayarScreen(a: MainActivity) : ListScreen(a) {
    override val title = "Pembayaran"
    private var data = listOf<Bayar>()
    private val periodes = Fmt.periodeList(24, 3)
    private lateinit var spPer: Spinner

    override fun buildTop(top: LinearLayout) {
        val items = listOf("Semua periode") + periodes.map { Fmt.periode(it) }
        spPer = a.spinner(items, periodes.indexOf(Fmt.periodeNow()) + 1)
        spPer.onPick { refresh() }
        top.addView(spPer, lp())
    }

    override fun refresh() {
        val p = spPer.selectedItemPosition
        val per = if (p <= 0) "" else periodes[p - 1]
        data = Db.bayarList(periode = per)
        adapter.items = data.map { b ->
            Row(
                b.id, b.siswaNama,
                "${Fmt.periode(b.periode)} • ${Fmt.tgl(b.tanggal)} • ${b.metode}",
                Fmt.rupiah(b.jumlah), C.GREEN
            )
        }
        summary.text = "Total ${Fmt.rupiah(data.sumOf { it.jumlah })} • ${data.size} transaksi" +
                "  (tekan lama = kirim kwitansi)"
    }

    override fun onAdd() = formBayar(a, null)

    override fun onClick(id: Long) {
        data.find { it.id == id }?.let { formBayar(a, it) }
    }

    override fun onLongClick(id: Long) {
        val b = data.find { it.id == id } ?: return
        val isi = kwitansi(a, b)
        if (b.siswaTelp.isNotBlank()) a.openWa(b.siswaTelp, isi) else a.shareText("Kirim kwitansi", isi)
    }
}

fun kwitansi(a: MainActivity, b: Bayar): String = buildString {
    append("🧘 *${a.studioName()}*\n")
    append("KWITANSI PEMBAYARAN No. ${b.id.toString().padStart(5, '0')}\n\n")
    append("Nama     : ${b.siswaNama}\n")
    append("Periode  : ${Fmt.periode(b.periode)}\n")
    append("Tanggal  : ${Fmt.tgl(b.tanggal)}\n")
    append("Jumlah   : ${Fmt.rupiah(b.jumlah)}\n")
    append("Metode   : ${b.metode}\n")
    if (b.keterangan.isNotEmpty()) append("Ket.     : ${b.keterangan}\n")
    append("\nTerima kasih 🙏 Namaste")
}

/** Form pembayaran; bisa dipanggil dari tab mana pun. siswaId untuk pra-pilih siswa. */
fun formBayar(a: MainActivity, b: Bayar?, siswaId: Long = 0) {
    // Siswa aktif di atas, nonaktif di bawah
    val siswa = Db.siswaList(status = 0).sortedBy { if (it.aktif) 0 else 1 }
    if (siswa.isEmpty()) {
        a.toast("Belum ada data siswa", true)
        return
    }
    val targetId = b?.siswaId ?: siswaId
    val f = Form(a)
    val spS = f.choice(
        "Siswa *",
        siswa.map { it.nama + (if (it.kelompokNama.isNotEmpty()) " — ${it.kelompokNama}" else "") + (if (!it.aktif) " (nonaktif)" else "") },
        siswa.indexOfFirst { it.id == targetId }.coerceAtLeast(0)
    )

    val pers = Fmt.periodeList(24, 3).toMutableList()
    if (b != null && b.periode !in pers) {
        pers.add(b.periode)
        pers.sortDescending()
    }
    val spP = f.choice("Periode iuran (bulan)", pers.map { Fmt.periode(it) }, pers.indexOf(b?.periode ?: Fmt.periodeNow()))
    val tgl = f.date("Tanggal bayar", b?.tanggal ?: Fmt.today())

    fun saran(s: Siswa): Long = if (s.sisa > 0) s.sisa else s.biaya
    val jml = f.number("Jumlah (Rp) *", b?.jumlah ?: saran(siswa[spS.selectedItemPosition]))
    val met = f.choice("Metode", METODE, METODE.indexOf(b?.metode ?: "").coerceAtLeast(0))
    val ket = f.multi("Keterangan", b?.keterangan)

    // Siswa diganti → isi otomatis jumlah sesuai biaya kelasnya (hanya untuk input baru)
    if (b == null) spS.onPick { p ->
        val v = saran(siswa[p])
        jml.setText(if (v > 0) v.toString() else "")
    }

    a.showForm(
        if (b == null) "Catat pembayaran" else "Edit pembayaran", f,
        onDelete = if (b == null) null else ({ Db.delete("pembayaran", b.id); a.refreshCurrent() }),
        deleteMsg = "Hapus pembayaran ini?"
    ) { close ->
        val s = siswa[spS.selectedItemPosition]
        val j = jml.str().toLongOrNull() ?: 0L
        if (j <= 0) { a.toast("Jumlah harus lebih dari 0"); return@showForm }
        val nb = Bayar(
            id = b?.id ?: 0, siswaId = s.id, tanggal = tgl.iso,
            periode = pers[spP.selectedItemPosition], jumlah = j,
            metode = METODE[met.selectedItemPosition], keterangan = ket.str()
        )
        val simpan = {
            Db.saveBayar(nb)
            a.toast("Pembayaran tersimpan")
            close()
            a.refreshCurrent()
        }
        if (Db.adaBayar(s.id, nb.periode, nb.id)) {
            a.confirm(
                "${s.nama} sudah punya pembayaran untuk ${Fmt.periode(nb.periode)}.\n" +
                        "Simpan sebagai pembayaran tambahan?", "Simpan"
            ) { simpan() }
        } else simpan()
    }
}
