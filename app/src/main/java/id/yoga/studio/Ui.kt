package id.yoga.studio

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

// ======================= WARNA & UKURAN =======================

object C {
    val PRIMARY = 0xFF6A4C93.toInt()
    val ACCENT = 0xFFE07A5F.toInt()
    val GREEN = 0xFF2E7D32.toInt()
    val RED = 0xFFC62828.toInt()
    val ORANGE = 0xFFEF6C00.toInt()
    val GRAY = 0xFF757575.toInt()
    val LINE = 0xFFE6E0EE.toInt()
    val TEXT = 0xFF212121.toInt()
    val BG = 0xFFF5F2FA.toInt()
    val WHITE = 0xFFFFFFFF.toInt()
}

const val MATCH = -1  // ViewGroup.LayoutParams.MATCH_PARENT
const val WRAP = -2   // ViewGroup.LayoutParams.WRAP_CONTENT

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun lp(w: Int = MATCH, h: Int = WRAP, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)

fun rounded(color: Int, radius: Float, strokeW: Int = 0, strokeColor: Int = 0) =
    GradientDrawable().apply {
        setColor(color)
        cornerRadius = radius
        if (strokeW > 0) setStroke(strokeW, strokeColor)
    }

// ======================= FORMAT =======================

object Fmt {
    val BULAN = listOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )
    val HARI = listOf("Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu", "Minggu")

    /** 350000 -> "Rp 350.000" (aritmatika integer, tanpa floating point) */
    fun rupiah(v: Long): String {
        val neg = v < 0
        val s = (if (neg) -v else v).toString()
        val sb = StringBuilder()
        for (i in s.indices) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append('.')
            sb.append(s[i])
        }
        return (if (neg) "-Rp " else "Rp ") + sb
    }

    fun jam(m: Int): String = String.format(Locale.US, "%02d:%02d", m / 60, m % 60)

    /** "2026-12-04" -> "04/12/2026" */
    fun tgl(iso: String): String =
        if (iso.length >= 10) "${iso.substring(8, 10)}/${iso.substring(5, 7)}/${iso.substring(0, 4)}" else "-"

    /** "2026-12" -> "Desember 2026" */
    fun periode(p: String): String {
        val ym = try { YearMonth.parse(p) } catch (e: Exception) { return p }
        return "${BULAN[ym.monthValue - 1]} ${ym.year}"
    }

    fun periodeNow(): String = YearMonth.now().toString()

    /** Daftar periode dari terbaru ke terlama: (sekarang+ahead) .. (sekarang-back) */
    fun periodeList(back: Int, ahead: Int): List<String> {
        val now = YearMonth.now()
        return (ahead downTo -back).map { now.plusMonths(it.toLong()).toString() }
    }

    fun today(): String = LocalDate.now().toString()

    fun hariIni(): Int = LocalDate.now().dayOfWeek.value   // 1=Senin .. 7=Minggu

    fun tglPanjang(): String {
        val d = LocalDate.now()
        return "${HARI[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${BULAN[d.monthValue - 1]} ${d.year}"
    }

    fun umur(iso: String): Int? = try {
        val lahir = LocalDate.parse(iso)
        val now = LocalDate.now()
        var u = now.year - lahir.year
        if (now.dayOfYear < lahir.dayOfYear) u--
        u
    } catch (e: Exception) {
        null
    }
}

fun statusText(s: Siswa): Pair<String, Int> = when {
    !s.aktif -> "Nonaktif" to C.GRAY
    s.status == StatusBayar.LUNAS -> "Lunas" to C.GREEN
    s.status == StatusBayar.KURANG -> "Kurang ${Fmt.rupiah(s.sisa)}" to C.ORANGE
    else -> "Belum bayar" to C.RED
}

// ======================= UMUM =======================

fun Context.label(s: CharSequence, size: Float = 14f, color: Int = C.TEXT, bold: Boolean = false): TextView =
    TextView(this).apply {
        text = s
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

fun Context.toast(s: String, long: Boolean = false) =
    Toast.makeText(this, s, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

fun Context.confirm(msg: String, yes: String = "Ya", onYes: () -> Unit) {
    AlertDialog.Builder(this)
        .setMessage(msg)
        .setPositiveButton(yes) { _, _ -> onYes() }
        .setNegativeButton("Batal", null)
        .show()
}

fun Context.studioName(): String =
    getSharedPreferences("cfg", Context.MODE_PRIVATE).getString("studio", null) ?: "Yoga Studio"

fun Context.setStudioName(n: String) {
    getSharedPreferences("cfg", Context.MODE_PRIVATE).edit().putString("studio", n).apply()
}

/** Buka chat WhatsApp; nomor 08xx otomatis jadi 628xx. */
fun Context.openWa(telp: String, pesan: String = "") {
    var n = telp.filter { it.isDigit() }
    if (n.startsWith("0")) n = "62" + n.substring(1)
    if (n.isEmpty()) { toast("Nomor telepon kosong"); return }
    val url = "https://wa.me/$n" + if (pesan.isNotEmpty()) "?text=" + Uri.encode(pesan) else ""
    try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (e: Exception) {
        toast("Tidak bisa membuka WhatsApp")
    }
}

fun Context.shareText(judul: String, isi: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, isi)
    startActivity(Intent.createChooser(i, judul))
}

fun EditText.str(): String = text.toString().trim()

fun EditText.onChange(f: (String) -> Unit) = addTextChangedListener(object : TextWatcher {
    override fun afterTextChanged(s: Editable?) = f(s?.toString() ?: "")
    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
})

fun Context.spinner(items: List<String>, sel: Int = 0): Spinner =
    Spinner(this).apply { setItems(items, sel) }

fun Spinner.setItems(items: List<String>, sel: Int) {
    adapter = ArrayAdapter(context, android.R.layout.simple_spinner_dropdown_item, items)
    if (items.isNotEmpty()) setSelection(sel.coerceIn(0, items.size - 1))
}

/** Listener pilihan; hanya terpanggil bila posisi benar-benar berubah (cegah loop refresh). */
fun Spinner.onPick(f: (Int) -> Unit) {
    var last = selectedItemPosition
    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
            if (pos != last) {
                last = pos
                f(pos)
            }
        }
        override fun onNothingSelected(p: AdapterView<*>?) {}
    }
}

// ======================= FORM DIALOG =======================

class DateField(var iso: String)
class TimeField(var minutes: Int)

class Form(private val ctx: Context) {
    val root = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(ctx.dp(20), ctx.dp(4), ctx.dp(20), ctx.dp(12))
    }

    private fun add(label: String, v: View) {
        root.addView(ctx.label(label, 12f, C.GRAY).apply { setPadding(0, ctx.dp(12), 0, ctx.dp(2)) })
        root.addView(v, lp())
    }

    fun text(
        label: String, value: String?,
        type: Int = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
    ): EditText {
        val e = EditText(ctx).apply {
            inputType = type
            maxLines = 1
            setText(value ?: "")
        }
        add(label, e)
        return e
    }

    fun number(label: String, value: Long?): EditText =
        text(label, value?.takeIf { it > 0 }?.toString(), InputType.TYPE_CLASS_NUMBER)

    fun multi(label: String, value: String?): EditText {
        val e = EditText(ctx).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                    InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            minLines = 2
            maxLines = 5
            gravity = Gravity.TOP or Gravity.START
            setText(value ?: "")
        }
        add(label, e)
        return e
    }

    fun choice(label: String, items: List<String>, sel: Int): Spinner {
        val s = ctx.spinner(items, sel)
        add(label, s)
        return s
    }

    fun check(label: String, v: Boolean): CheckBox {
        val c = CheckBox(ctx).apply { text = label; isChecked = v }
        root.addView(c, lp().apply { topMargin = ctx.dp(10) })
        return c
    }

    private fun pickerView() = ctx.label("", 16f).apply {
        setPadding(ctx.dp(12), ctx.dp(10), ctx.dp(12), ctx.dp(10))
        background = rounded(C.WHITE, ctx.dp(6).toFloat(), ctx.dp(1), C.LINE)
    }

    fun date(label: String, iso: String, allowEmpty: Boolean = false): DateField {
        val tv = pickerView()
        val f = DateField(iso)
        fun show() {
            tv.text = if (f.iso.isEmpty()) "— pilih tanggal —" else Fmt.tgl(f.iso)
        }
        show()
        tv.setOnClickListener {
            val d = try {
                LocalDate.parse(f.iso)
            } catch (e: Exception) {
                if (allowEmpty) LocalDate.now().minusYears(25) else LocalDate.now()
            }
            DatePickerDialog(ctx, { _, y, m, dd ->
                f.iso = LocalDate.of(y, m + 1, dd).toString()
                show()
            }, d.year, d.monthValue - 1, d.dayOfMonth).show()
        }
        if (allowEmpty) tv.setOnLongClickListener {
            f.iso = ""; show(); ctx.toast("Tanggal dikosongkan"); true
        }
        add(label, tv)
        return f
    }

    fun time(label: String, minutes: Int): TimeField {
        val tv = pickerView()
        val f = TimeField(minutes)
        tv.text = Fmt.jam(minutes)
        tv.setOnClickListener {
            TimePickerDialog(ctx, { _, h, m ->
                f.minutes = h * 60 + m
                tv.text = Fmt.jam(f.minutes)
            }, f.minutes / 60, f.minutes % 60, true).show()
        }
        add(label, tv)
        return f
    }

    fun view(): View = ScrollView(ctx).apply { addView(root) }
}

/**
 * Dialog form. onSave menerima fungsi close(): panggil bila simpan berhasil;
 * jika validasi gagal cukup tampilkan toast dan return (dialog tetap terbuka).
 */
fun Context.showForm(
    title: String,
    form: Form,
    onDelete: (() -> Unit)? = null,
    deleteMsg: String = "Hapus data ini?",
    onSave: (close: () -> Unit) -> Unit
) {
    val b = AlertDialog.Builder(this)
        .setTitle(title)
        .setView(form.view())
        .setPositiveButton("Simpan", null)
        .setNegativeButton("Batal", null)
    if (onDelete != null) b.setNeutralButton("Hapus", null)
    val d = b.create()
    d.setOnShowListener {
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { onSave { d.dismiss() } }
        if (onDelete != null) d.getButton(AlertDialog.BUTTON_NEUTRAL).apply {
            setTextColor(C.RED)
            setOnClickListener { confirm(deleteMsg, "Hapus") { onDelete(); d.dismiss() } }
        }
    }
    d.show()
}

// ======================= LIST =======================

class Row(
    val id: Long,
    val title: String,
    val sub: String = "",
    val right: String = "",
    val rightColor: Int = C.GRAY,
    val header: Boolean = false
)

class RowAdapter(private val ctx: Context) : BaseAdapter() {
    var items: List<Row> = emptyList()
        set(v) {
            field = v
            notifyDataSetChanged()
        }

    override fun getCount() = items.size
    override fun getItem(p: Int): Any = items[p]
    override fun getItemId(p: Int) = items[p].id
    override fun getViewTypeCount() = 2
    override fun getItemViewType(p: Int) = if (items[p].header) 1 else 0
    override fun areAllItemsEnabled() = false
    override fun isEnabled(p: Int) = !items[p].header

    override fun getView(p: Int, convert: View?, parent: ViewGroup?): View {
        val r = items[p]
        if (r.header) {
            val tv = (convert as? TextView) ?: ctx.label("", 13f, C.PRIMARY, true).apply {
                setPadding(ctx.dp(16), ctx.dp(14), ctx.dp(16), ctx.dp(6))
                setBackgroundColor(C.BG)
            }
            tv.text = r.title
            return tv
        }
        val h = (convert?.tag as? Holder) ?: Holder(ctx)
        h.title.text = r.title
        h.sub.text = r.sub
        h.sub.visibility = if (r.sub.isEmpty()) View.GONE else View.VISIBLE
        h.right.text = r.right
        h.right.setTextColor(r.rightColor)
        return h.root
    }

    private class Holder(ctx: Context) {
        val title = ctx.label("", 16f, C.TEXT, true)
        val sub = ctx.label("", 13f, C.GRAY)
        val right = ctx.label("", 13f, C.GRAY, true).apply { gravity = Gravity.END }
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(ctx.dp(16), ctx.dp(12), ctx.dp(16), ctx.dp(12))
            val left = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                addView(title)
                addView(sub)
            }
            addView(left, lp(0, WRAP, 1f))
            addView(this@Holder,right, lp(WRAP, WRAP).apply { leftMargin = ctx.dp(8) })
            tag = this@Holder
        }
    }
}
