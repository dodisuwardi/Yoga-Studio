package id.yoga.studio

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView

abstract class Screen(val a: MainActivity) {
    abstract val title: String
    val root: View by lazy { build() }
    protected abstract fun build(): View
    abstract fun refresh()

    /** Dipanggil saat tab dibuka / data berubah. Override untuk memuat ulang pilihan filter. */
    open fun onShow() = refresh()
}

/** Layar daftar standar: area filter di atas, ListView, ringkasan, dan tombol + mengambang. */
abstract class ListScreen(a: MainActivity) : Screen(a) {
    protected val adapter = RowAdapter(a)
    protected val summary = a.label("", 13f, C.GRAY).apply {
        setPadding(a.dp(16), a.dp(6), a.dp(16), a.dp(6))
    }
    protected open val emptyText = "Belum ada data.\nTekan tombol + untuk menambah."

    protected abstract fun buildTop(top: LinearLayout)
    protected abstract fun onAdd()
    protected abstract fun onClick(id: Long)
    protected open fun onLongClick(id: Long) {}

    override fun build(): View {
        val top = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(a.dp(12), a.dp(8), a.dp(12), 0)
        }
        buildTop(top)

        val list = ListView(a).apply {
            this.adapter = this@ListScreen.adapter
            setBackgroundColor(C.WHITE)
            clipToPadding = false
            setPadding(0, 0, 0, a.dp(88))
            setOnItemClickListener { _, _, _, id -> onClick(id) }
            setOnItemLongClickListener { _, _, _, id -> onLongClick(id); true }
        }
        val empty = a.label(emptyText, 14f, C.GRAY).apply {
            gravity = Gravity.CENTER
            setPadding(a.dp(24), a.dp(24), a.dp(24), a.dp(24))
        }
        val listFrame = FrameLayout(a).apply {
            addView(list, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(empty, FrameLayout.LayoutParams(MATCH, MATCH))
        }
        list.emptyView = empty

        val column = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(C.BG)
            addView(top, lp())
            addView(summary, lp())
            addView(listFrame, lp(MATCH, 0, 1f))
        }

        val fab = a.label("+", 28f, C.WHITE).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(C.ACCENT)
            }
            elevation = a.dp(6).toFloat()
            setOnClickListener { onAdd() }
        }

        return FrameLayout(a).apply {
            addView(column, FrameLayout.LayoutParams(MATCH, MATCH))
            addView(fab, FrameLayout.LayoutParams(a.dp(58), a.dp(58), Gravity.BOTTOM or Gravity.END).apply {
                setMargins(0, 0, a.dp(18), a.dp(18))
            })
        }
    }
}
