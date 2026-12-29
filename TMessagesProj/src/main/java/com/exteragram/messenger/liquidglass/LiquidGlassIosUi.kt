package com.exteragram.messenger.liquidglass

import android.content.Context
import android.view.View
import android.widget.LinearLayout

object LiquidGlassIosUi {
    fun buildIosSection(c: Context, onRefresh: () -> Unit): View {
        val wrap = LinearLayout(c).apply { orientation = LinearLayout.VERTICAL }
        val ui = LiquidGlassSettingsUi; val cfg = LiquidGlassConfig; val ios = LiquidGlassIosConfig

        wrap.addView(ui.card(c).apply {
            addView(ui.toggleRow(c, "Режим iPhone (iOS 26)", "Глобальный стиль, анимации и геометрия", { cfg.iosMode }, { cfg.iosMode = it; onRefresh() }))
            addView(ui.toggleRow(c, "Плавающий TabBar + Поиск", "Замена вкладок на iOS-капсулу", { cfg.iosFloatingTabBar }, { cfg.iosFloatingTabBar = it }))
            addView(ui.toggleRow(c, "iOS-анимации переходов", "Пружинные кривые между экранами", { ios.pageTransitions }, { ios.pageTransitions = it; ios.saveAndNotify() }))
            addView(ui.toggleRow(c, "Резиновый отскок списков", "Эффект UIScrollView на всех экранах", { ios.rubberOverscroll }, { ios.rubberOverscroll = it; ios.saveAndNotify() }))
            addView(ui.toggleRow(c, "Свайп-назад с любой точки", "Жест возврата с параллаксом", { ios.fullScreenSwipeBack }, { ios.fullScreenSwipeBack = it; ios.saveAndNotify() }))
        })

        wrap.addView(ui.card(c).apply {
            addView(ui.toggleRow(c, "Сгруппированные настройки", "Inset Grouped карточки везде", { cfg.iosGroupedSettings }, { cfg.iosGroupedSettings = it; onRefresh() }))
            addView(ui.toggleRow(c, "Квадратные iOS-иконки", "Цветные squircle-подложки в списках", { ios.squircleIcons }, { ios.squircleIcons = it; ios.saveAndNotify() }))
            addView(ui.toggleRow(c, "Крупные заголовки (Large Titles)", "Схлопывание при прокрутке", { cfg.iosLargeTitles }, { cfg.iosLargeTitles = it }))
            addView(ui.toggleRow(c, "Стеклянные шапки во всех экранах", "Профиль, настройки, поиск, чаты", { ios.blurHeadersAll }, { ios.blurHeadersAll = it; ios.saveAndNotify() }))
            addView(ui.toggleRow(c, "Подмена всех тумблеров/ползунков", "Капля Liquid Glass во всём приложении", { ios.globalControlsOverride }, { ios.globalControlsOverride = it; ios.saveAndNotify() }))
            addView(ui.toggleRow(c, "iOS-диалоги, шторки и клавиатура", "Пружинные модалки и плавный IME", { ios.alertsAndSheets }, { ios.alertsAndSheets = it; ios.saveAndNotify() }))
            addView(ui.toggleRow(c, "Чаты iOS (капсула, хвостики, меню)", "Плавающий ввод и размытие контекста", { cfg.iosChatInput }, { cfg.iosChatInput = it; cfg.iosBubbleTails = it; cfg.iosBlurContextMenu = it }))
        })

        wrap.addView(ui.card(c).apply {
            addView(ui.sliderRow(c, "Скорость iOS-анимаций", 50, 150, "%", { ios.transitionSpeed }, { ios.transitionSpeed = it; ios.saveAndNotify() }))
            addView(ui.sliderRow(c, "Сила резинового отскока", 0, 100, "%", { ios.overscrollStrength }, { ios.overscrollStrength = it; ios.saveAndNotify() }))
            addView(ui.sliderRow(c, "Скругление iOS-карточек", 10, 28, " dp", { ios.cardCornerDp }, { ios.cardCornerDp = it; ios.saveAndNotify(); onRefresh() }))
        })
        return wrap
    }
}
