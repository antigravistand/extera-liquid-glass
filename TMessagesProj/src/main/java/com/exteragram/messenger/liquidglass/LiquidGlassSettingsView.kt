package com.exteragram.messenger.liquidglass

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*

class LiquidGlassSettingsView(ctx: Context) : LinearLayout(ctx) {
    private val dp = resources.displayMetrics.density
    private val previewBg = FrameLayout(ctx)
    private val previewTab = LiquidGlassTabBar(ctx)
    private val contentBox = LinearLayout(ctx).apply { orientation = VERTICAL }
    private val catBar = LinearLayout(ctx).apply { orientation = HORIZONTAL }
    private var activeCat = 0
    private val cats = listOf("Оптика", "Зоны", "Физика", "iPhone", "Фон", "Пресеты")
    private val listener: () -> Unit = { previewTab.refreshStyle(); previewBg.invalidate() }

    init {
        orientation = VERTICAL; setBackgroundColor(0xFF04060A.toInt())
        buildPreview(); buildCategories()
        val scroll = ScrollView(ctx).apply { isFillViewport = true }
        val inner = LinearLayout(ctx).apply {
            orientation = VERTICAL
            setPadding((14 * dp).toInt(), (8 * dp).toInt(), (14 * dp).toInt(), (28 * dp).toInt())
        }
        inner.addView(contentBox); scroll.addView(inner)
        addView(scroll, LayoutParams(LayoutParams.MATCH_PARENT, 0, 1f))
        renderAll()
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); LiquidGlassConfig.addListener(listener) }
    override fun onDetachedFromWindow() { super.onDetachedFromWindow(); LiquidGlassConfig.removeListener(listener) }

    private fun buildPreview() {
        val wrap = FrameLayout(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, (148 * dp).toInt()).apply {
                setMargins((14 * dp).toInt(), (10 * dp).toInt(), (14 * dp).toInt(), (8 * dp).toInt())
            }
        }
        previewBg.background = LiquidGlassBackgroundDrawable()
        val demoText = TextView(context).apply {
            text = "iOS 26 LIQUID GLASS • 120 Гц\nЖивое преломление • Матовый эффект"
            textSize = 15f; gravity = Gravity.CENTER; setTextColor(0xDDFFFFFF.toInt())
        }
        previewBg.addView(demoText, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        wrap.addView(previewBg, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        previewTab.setTabs(listOf(
            LiquidGlassTabBar.TabItem(0, "Чаты"), LiquidGlassTabBar.TabItem(1, "Личные"),
            LiquidGlassTabBar.TabItem(2, "Каналы"), LiquidGlassTabBar.TabItem(3, "Боты")
        ), 0)
        previewTab.bindContentView(previewBg)
        val lp = FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
            setMargins((10 * dp).toInt(), 0, (10 * dp).toInt(), (10 * dp).toInt())
        }
        wrap.addView(previewTab, lp); addView(wrap)
    }

    private fun buildCategories() {
        val hsv = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }
        catBar.setPadding((14 * dp).toInt(), (4 * dp).toInt(), (14 * dp).toInt(), (6 * dp).toInt())
        hsv.addView(catBar); addView(hsv)
    }

    private fun renderCategories() {
        catBar.removeAllViews()
        cats.forEachIndexed { i, title ->
            val on = (i == activeCat)
            val chip = TextView(context).apply {
                text = title; textSize = 13.5f; setTextColor(if (on) Color.BLACK else 0xCCFFFFFF.toInt())
                setPadding((14 * dp).toInt(), (7 * dp).toInt(), (14 * dp).toInt(), (7 * dp).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 18f * dp
                    setColor(if (on) LiquidGlassConfig.controlAccentColor else 0xFF141923.toInt())
                }
                setOnClickListener { activeCat = i; renderAll() }
            }
            catBar.addView(chip, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { marginEnd = (8 * dp).toInt() })
        }
    }

    private fun renderAll() {
        renderCategories(); contentBox.removeAllViews()
        val ui = LiquidGlassSettingsUi; val c = context; val cfg = LiquidGlassConfig

        val master = ui.card(c)
        master.addView(ui.toggleRow(c, "Жидкое стекло", "Отключение возвращает чистый плоский UI", { cfg.enabled }, { cfg.enabled = it; renderAll() }))
        master.addView(ui.sliderRow(c, "Жидкое стекло %", 0, 100, "%", { cfg.glassIntensity }, { cfg.glassIntensity = it }))
        master.addView(ui.toggleRow(c, "Матовый эффект", "Настоящее матовое размытие под стеклом", { cfg.tabFrostEnabled }, { cfg.tabFrostEnabled = it }))
        master.addView(ui.sliderRow(c, "Матовый эффект %", 0, 100, "%", { cfg.tabFrost }, { cfg.tabFrost = it }))
        contentBox.addView(master)

        when (activeCat) {
            0 -> ui.card(c).apply {
                addView(ui.sliderRow(c, "Глубина преломления (IOR 1.5)", 0, 100, "%", { cfg.refractionDepth }, { cfg.refractionDepth = it }))
                addView(ui.sliderRow(c, "Дисперсия R/G/B по фаске", 0, 100, "%", { cfg.dispersionStrength }, { cfg.dispersionStrength = it }))
                addView(ui.sliderRow(c, "Световая кромка Френеля", 0, 100, "%", { cfg.specularIntensity }, { cfg.specularIntensity = it }))
                addView(ui.sliderRow(c, "Глубина тёмной тонировки", 0, 100, "%", { cfg.darkTintAlpha }, { cfg.darkTintAlpha = it }))
                addView(ui.sliderRow(c, "Зум оптической лупы", 0, 100, "%", { cfg.lensZoom }, { cfg.lensZoom = it }))
                contentBox.addView(this)
            }
            1 -> ui.card(c).apply {
                addView(ui.toggleRow(c, "Вкладки и папки", "Полная замена на Liquid Glass", { cfg.zoneTabs }, { cfg.zoneTabs = it }))
                addView(ui.toggleRow(c, "Верхняя панель (ActionBar)", "", { cfg.zoneActionBar }, { cfg.zoneActionBar = it }))
                addView(ui.toggleRow(c, "Панель поиска", "", { cfg.zoneSearch }, { cfg.zoneSearch = it }))
                addView(ui.toggleRow(c, "Кнопки и FAB", "Увеличение и тяга при нажатии", { cfg.zoneButtons }, { cfg.zoneButtons = it }))
                addView(ui.toggleRow(c, "Поле ввода в чатах", "", { cfg.zoneChatInput }, { cfg.zoneChatInput = it }))
                addView(ui.toggleRow(c, "Пузыри сообщений", "", { cfg.zoneChatBubbles }, { cfg.zoneChatBubbles = it }))
                addView(ui.toggleRow(c, "Контекстные меню и реакции", "", { cfg.zoneContextMenus }, { cfg.zoneContextMenus = it }))
                addView(ui.toggleRow(c, "Тумблеры и ползунки", "Капля с преломлением", { cfg.zoneControls }, { cfg.zoneControls = it }))
                addView(ui.toggleRow(c, "Модалки и BottomSheet", "Пружинное открытие", { cfg.zoneSheets }, { cfg.zoneSheets = it }))
                contentBox.addView(this)
            }
            2 -> ui.card(c).apply {
                addView(ui.sliderRow(c, "Масштаб обычных кнопок", 100, 114, "%", { cfg.pressScale }, { cfg.pressScale = it }))
                addView(ui.sliderRow(c, "Масштаб круглых кнопок", 100, 118, "%", { cfg.circlePressScale }, { cfg.circlePressScale = it }))
                addView(ui.sliderRow(c, "Тяга за пальцем (tanh)", 0, 100, "%", { cfg.dragPull }, { cfg.dragPull = it }))
                addView(ui.sliderRow(c, "Растяжение при свайпе", 0, 100, "%", { cfg.swipeStretch }, { cfg.swipeStretch = it }))
                addView(ui.sliderRow(c, "Жёсткость пружины", 20, 100, "", { cfg.springStiffness }, { cfg.springStiffness = it }))
                addView(ui.sliderRow(c, "Демпфирование пружины", 20, 100, "", { cfg.springDamping }, { cfg.springDamping = it }))
                addView(ui.toggleRow(c, "Блик под точкой касания", "", { cfg.touchGlow }, { cfg.touchGlow = it }))
                addView(ui.toggleRow(c, "Хаптик на тап", "", { cfg.hapticTap }, { cfg.hapticTap = it }))
                addView(ui.toggleRow(c, "Хаптик на удержание", "", { cfg.hapticHold }, { cfg.hapticHold = it }))
                addView(ui.toggleRow(c, "Хаптик на свайп вкладок", "", { cfg.hapticSwipe }, { cfg.hapticSwipe = it }))
                addView(ui.toggleRow(c, "Хаптик на тумблеры", "", { cfg.hapticSwitch }, { cfg.hapticSwitch = it }))
                contentBox.addView(this)
            }
            3 -> contentBox.addView(LiquidGlassIosUi.buildIosSection(c) { renderAll() })
            4 -> contentBox.addView(ui.bgAndAccentCard(c) { renderAll() })
            5 -> contentBox.addView(ui.presetsCard(c) { renderAll() })
        }
    }
}
