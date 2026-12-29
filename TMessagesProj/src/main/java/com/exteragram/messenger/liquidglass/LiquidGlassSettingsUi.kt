package com.exteragram.messenger.liquidglass

import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

object LiquidGlassSettingsUi {
    private fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density).toInt()

    fun card(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(c, 14), dp(c, 10), dp(c, 14), dp(c, 10))
        background = GradientDrawable().apply {
            cornerRadius = dp(c, if (LiquidGlassConfig.iosGroupedSettings) 20 else 12).toFloat()
            setColor(0xFF10141C.toInt()); setStroke(dp(c, 1), 0x26FFFFFF)
        }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(c, 12)
        }
    }

    fun toggleRow(c: Context, title: String, sub: String, get: () -> Boolean, set: (Boolean) -> Unit): View {
        val row = LinearLayout(c).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(c, 7), 0, dp(c, 7))
        }
        val col = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(c).apply { text = title; textSize = 15f; setTextColor(Color.WHITE) })
        if (sub.isNotEmpty()) col.addView(TextView(c).apply { text = sub; textSize = 12f; setTextColor(0x99FFFFFF.toInt()) })
        val sw = LiquidGlassSwitch(c).apply {
            isChecked = get()
            onCheckedChange = { set(it); LiquidGlassConfig.notifyChanged() }
        }
        row.addView(col, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(sw)
        return row
    }

    fun sliderRow(c: Context, title: String, min: Int, max: Int, suffix: String, get: () -> Int, set: (Int) -> Unit): View {
        val box = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(c, 6), 0, dp(c, 6)) }
        val top = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        val valTv = TextView(c).apply { text = "${get()}$suffix"; textSize = 13.5f; setTextColor(LiquidGlassConfig.controlAccentColor) }
        top.addView(TextView(c).apply { text = title; textSize = 14.5f; setTextColor(Color.WHITE) },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        top.addView(valTv)
        val sl = LiquidGlassSlider(c).apply {
            minVal = min; maxVal = max; value = get()
            onValueChange = { v -> valTv.text = "$v$suffix"; set(v); LiquidGlassConfig.notifyChanged() }
        }
        box.addView(top); box.addView(sl)
        return box
    }

    fun bgAndAccentCard(c: Context, onRefresh: () -> Unit): View {
        val box = card(c)
        box.addView(TextView(c).apply { text = "Задний фон"; textSize = 15f; setTextColor(Color.WHITE) })
        val names = listOf("Переливающийся свет", "Северное сияние", "Мягкие сферы", "Глубокий градиент", "Чистый матовый")
        names.forEachIndexed { idx, name ->
            val btn = TextView(c).apply {
                text = (if (LiquidGlassConfig.backgroundMode == idx) "● " else "○ ") + name
                textSize = 14f; setTextColor(if (LiquidGlassConfig.backgroundMode == idx) LiquidGlassConfig.controlAccentColor else 0xCCFFFFFF.toInt())
                setPadding(dp(c, 8), dp(c, 8), dp(c, 8), dp(c, 8))
                setOnClickListener { LiquidGlassConfig.backgroundMode = idx; LiquidGlassConfig.notifyChanged(); onRefresh() }
            }
            box.addView(btn)
        }
        box.addView(TextView(c).apply { text = "Цвет тумблеров и ползунков"; textSize = 15f; setTextColor(Color.WHITE); setPadding(0, dp(c, 10), 0, dp(c, 6)) })
        val palette = intArrayOf(0xFF34C759.toInt(), 0xFF0A84FF.toInt(), 0xFFBF5AF2.toInt(), 0xFFFF375F.toInt(), 0xFFFF9F0A.toInt(), 0xFF30D5C8.toInt())
        val row = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL }
        palette.forEach { col ->
            val dot = View(c).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL; setColor(col)
                    if (LiquidGlassConfig.controlAccentColor == col) setStroke(dp(c, 2), Color.WHITE)
                }
                setOnClickListener { LiquidGlassConfig.controlAccentColor = col; LiquidGlassConfig.notifyChanged(); onRefresh() }
            }
            row.addView(dot, LinearLayout.LayoutParams(dp(c, 34), dp(c, 34)).apply { marginEnd = dp(c, 10) })
        }
        box.addView(row); return box
    }

    fun presetsCard(c: Context, onRefresh: () -> Unit): View {
        val box = card(c)
        val selected = LinkedHashSet<String>()
        var multiMode = false

        val header = LinearLayout(c).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val title = TextView(c).apply { text = "Пресеты (удержание — удалить свои)"; textSize = 14.5f; setTextColor(Color.WHITE) }
        val trashBtn = TextView(c).apply {
            text = "🗑"; textSize = 18f; visibility = View.GONE; setPadding(dp(c, 10), dp(c, 4), dp(c, 4), dp(c, 4))
            setOnClickListener {
                if (selected.isNotEmpty()) { LiquidGlassPresets.deleteByIds(c, selected); onRefresh() }
            }
        }
        header.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        header.addView(trashBtn); box.addView(header)

        val itemsBox = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        fun renderItems() {
            itemsBox.removeAllViews()
            trashBtn.visibility = if (multiMode && selected.isNotEmpty()) View.VISIBLE else View.GONE
            trashBtn.text = "🗑 (${selected.size})"
            LiquidGlassPresets.all(c).forEach { p ->
                val isSel = p.id in selected
                val row = TextView(c).apply {
                    val mark = if (p.builtIn) "🔒 " else if (multiMode) (if (isSel) "☑ " else "☐ ") else "✦ "
                    text = "$mark${p.name}  (${if (p.enabled) "${p.intensity}%" else "Плоский"})"
                    textSize = 14f; setTextColor(if (isSel) 0xFFFFD60A.toInt() else Color.WHITE)
                    setPadding(dp(c, 10), dp(c, 9), dp(c, 10), dp(c, 9))
                    setOnClickListener {
                        if (multiMode && !p.builtIn) {
                            if (isSel) selected.remove(p.id) else selected.add(p.id)
                            if (selected.isEmpty()) multiMode = false
                            renderItems()
                        } else {
                            LiquidGlassPresets.apply(p); onRefresh()
                        }
                    }
                    setOnLongClickListener {
                        if (!p.builtIn) { multiMode = true; selected.add(p.id); renderItems(); true } else false
                    }
                }
                itemsBox.addView(row)
            }
        }
        renderItems(); box.addView(itemsBox)

        val addBtn = TextView(c).apply {
            text = "+ Сохранить текущие настройки как пресет"; textSize = 14f; gravity = Gravity.CENTER
            setTextColor(LiquidGlassConfig.controlAccentColor); setPadding(0, dp(c, 10), 0, dp(c, 4))
            setOnClickListener {
                val input = EditText(c).apply { hint = "Название пресета" }
                AlertDialog.Builder(c).setTitle("Новый пресет").setView(input)
                    .setPositiveButton("Сохранить") { _, _ -> LiquidGlassPresets.saveCurrentAs(c, input.text.toString()); onRefresh() }
                    .setNegativeButton("Отмена", null).show()
            }
        }
        box.addView(addBtn); return box
    }
}
