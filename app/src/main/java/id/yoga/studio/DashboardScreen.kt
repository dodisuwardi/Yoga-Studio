package id.yoga.studio

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView

class DashboardScreen(a: MainActivity) : Screen(a) {
    override val title: String get() = a.studioName()
    private lateinit var box: LinearLayout

    override fun build(): View {
        box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(a.dp(12), a.dp(12), a.dp(12), a.dp(24))
        }
        return ScrollView(a).apply {
            setBackgroundColor(C.BG)
            addView(box)
        }
    }

    override fun refresh() {
        box.removeAllViews()
        val per = Fmt.periodeNow()
        val aktif = Db.siswaList(status = 1)
        val belum = aktif.filter { it.status != StatusBayar.LUNAS }
        val iuran = Db.bayarList(periode = per).sumOf { it.jumlah }
        val kelas = Db.kelompokList()
        val hariIni = Db.jadwalList(Fmt.hariIni())

        box.addView(a.label(Fmt.tglPanjang(), 15f, C.PRIMARY, true).apply {
            setPadding(a.dp(4), 0, 0, a.dp(8))
        })

        statRow(
            stat(aktif.size.toString(), "Siswa aktif", C.PRIMARY),
            stat(kelas.size.toString(), "Kelompok kelas", C.PRIMARY)
        )
        statRow(
            stat(Fmt.rupiah(iuran), "Iuran ${Fmt.periode(per)}", C.GREEN),
            stat(belum.size.toString(), "Belum lunas", if (belum.isEmpty()) C.GREEN else C.RED)
        )

        // ---- Jadwal hari ini ----
        section("Jadwal hari ini")
        val c1 = card()
        if (hariIni.isEmpty()) {
            c1.addView(a.label("Tidak ada kelas hari ini 🌿", 14f, C.GRAY))
        }
        hariIni.forEachIndexed { i, j ->
            if (i > 0) c1.addView(divider())
            c1.addView(item(
                "${Fmt.jam(j.mulai)}–${Fmt.jam(j.selesai)}  ${j.kelompokNama}",
                listOf(j.instruktur, j.lokasi, "${j.jumlahSiswa} siswa").filter { it.isNotBlank() }
                    .joinToString(" • "),
                "", C.GRAY
            ))
        }

        // ---- Belum lunas ----
        section("Belum lunas — ${Fmt.periode(per)}")
        val c2 = card()
        if (belum.isEmpty()) {
            c2.addView(a.label("Semua siswa aktif sudah lunas 🎉", 14f, C.GRAY))
        } else {
            c2.addView(a.label("Ketuk = catat pembayaran • Tekan lama = kirim pengingat WA", 12f, C.GRAY).apply {
                setPadding(0, 0, 0, a.dp(6))
            })
        }
        belum.forEachIndexed { i, s ->
            if (i > 0) c2.addView(divider())
            val (txt, col) = statusText(s)
            c2.addView(item(s.nama, s.kelompokNama.ifEmpty { "Tanpa kelas" }, txt, col).apply {
                setOnClickListener { formBayar(a, null, s.id) }
                setOnLongClickListener {
                    if (s.telepon.isBlank()) a.toast("${s.nama} belum punya nomor telepon")
                    else a.openWa(s.telepon, pesanPengingat(s, per))
                    true
                }
            })
        }
    }

    private fun pesanPengingat(s: Siswa, per: String): String {
        val nominal = if (s.sisa > 0) " sebesar ${Fmt.rupiah(s.sisa)}" else ""
        return "Halo ${s.nama} 🙏\nKami ingin mengingatkan iuran yoga periode ${Fmt.periode(per)}$nominal " +
                "belum kami terima. Terima kasih.\n\nNamaste,\n${a.studioName()}"
    }

    // ---------- komponen kecil ----------

    private fun card(): LinearLayout {
        val c = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(C.WHITE, a.dp(12).toFloat())
            elevation = a.dp(2).toFloat()
            setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(12))
        }
        box.addView(c, lp().apply { bottomMargin = a.dp(10) })
        return c
    }

    private fun section(t: String) {
        box.addView(a.label(t, 14f, C.TEXT, true).apply {
            setPadding(a.dp(4), a.dp(10), 0, a.dp(6))
        })
    }

    private fun stat(value: String, label: String, color: Int): LinearLayout =
        LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(C.WHITE, a.dp(12).toFloat())
            elevation = a.dp(2).toFloat()
            setPadding(a.dp(14), a.dp(12), a.dp(14), a.dp(12))
            addView(a.label(value, 20f, color, true))
            addView(a.label(label, 12f, C.GRAY))
        }

    private fun statRow(l: View, r: View) {
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(l, lp(0, WRAP, 1f).apply { rightMargin = a.dp(5) })
        row.addView(r, lp(0, WRAP, 1f).apply { leftMargin = a.dp(5) })
        box.addView(row, lp().apply { bottomMargin = a.dp(10) })
    }

    private fun item(title: String, sub: String, right: String, rightColor: Int): LinearLayout =
        LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, a.dp(8), 0, a.dp(8))
            val left = LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL
                addView(a.label(title, 15f, C.TEXT, true))
                if (sub.isNotEmpty()) addView(a.label(sub, 12f, C.GRAY))
            }
            addView(left, lp(0, WRAP, 1f))
            if (right.isNotEmpty()) addView(a.label(right, 13f, rightColor, true), lp(WRAP, WRAP))
        }

    private fun divider() = View(a).apply {
        setBackgroundColor(C.LINE)
        layoutParams = lp(MATCH, a.dp(1))
    }
}
