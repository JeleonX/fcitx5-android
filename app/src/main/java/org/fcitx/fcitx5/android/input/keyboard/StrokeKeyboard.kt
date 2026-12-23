/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.input.keyboard

import android.annotation.SuppressLint
import android.content.Context
import android.view.View
import androidx.annotation.Keep
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.allViews
import androidx.core.view.updateLayoutParams
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.InputMethodEntry
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import org.fcitx.fcitx5.android.data.prefs.ManagedPreference
import org.fcitx.fcitx5.android.data.theme.Theme
import org.fcitx.fcitx5.android.input.keyboard.KeyDef.Appearance.Variant
import splitties.dimensions.dp
import splitties.views.imageResource

/**
 * 中文五笔画输入法专用键盘
 * 布局参考 Gboard 笔画键盘：九宫格五笔画（一/丨/丿/丶/乛）+ 通配 + 全角中文标点与功能键。
 */
@SuppressLint("ViewConstructor")
class StrokeKeyboard(
    context: Context,
    theme: Theme
) : BaseKeyboard(context, theme, Layout) {

    companion object {
        const val Name = "Stroke"

        val Layout: List<List<KeyDef>> = listOf(
            listOf(
                FullWidthSymbolKey("：", 0.15f, Variant.Alternative),
                StrokeKey("一", "h", percentWidth = 0.2333f),
                StrokeKey("丨", "s", percentWidth = 0.2333f),
                StrokeKey("丿", "p", percentWidth = 0.2334f),
                BackspaceKey(0.15f)
            ),
            listOf(
                FullWidthSymbolKey("；", 0.15f, Variant.Alternative),
                StrokeKey("丶", "n", percentWidth = 0.2333f),
                StrokeKey("乛", "z", percentWidth = 0.2333f),
                StrokeKey("通配", "*", textSize = 20f, percentWidth = 0.2334f),
                StrokeResetKey(percentWidth = 0.15f)
            ),
            listOf(
                FullWidthSymbolKey("……", 0.15f, Variant.Alternative, textSize = 17f),
                FullWidthSymbolKey("？", 0.2333f, Variant.Normal),
                FullWidthSymbolKey("！", 0.2333f, Variant.Normal),
                FullWidthSymbolKey("、", 0.2334f, Variant.Normal),
                StrokeNumberSwitchKey(0.15f)
            ),
            listOf(
                LayoutSwitchKey("?123", "", 0.15f),
                FullWidthCommaKey(0.1f, Variant.Alternative),
                LanguageKey(),
                SpaceKey(),
                FullWidthSymbolKey("。", 0.1f, Variant.Alternative),
                ReturnKey(0.15f)
            )
        )
    }

    val backspace: ImageKeyView by lazy { findViewById(R.id.button_backspace) }
    val lang: ImageKeyView by lazy { findViewById(R.id.button_lang) }
    val space: TextKeyView by lazy { findViewById(R.id.button_space) }
    val `return`: ImageKeyView by lazy { findViewById(R.id.button_return) }

    private val showLangSwitchKey = AppPrefs.getInstance().keyboard.showLangSwitchKey

    @Keep
    private val showLangSwitchKeyListener = ManagedPreference.OnChangeListener<Boolean> { _, v ->
        updateLangSwitchKey(v)
    }

    private val textKeys: List<TextKeyView> by lazy {
        allViews.filterIsInstance(TextKeyView::class.java).toList()
    }

    init {
        updateLangSwitchKey(showLangSwitchKey.getValue())
        showLangSwitchKey.registerOnChangeListener(showLangSwitchKeyListener)
        // 放大「向上箭头 + 123」切换键的箭头图标，贴近 Gboard 视觉比例
        textKeys.filterIsInstance<ImageTextKeyView>()
            .firstOrNull { (it.def as? KeyDef.Appearance.ImageText)?.displayText == "123" }
            ?.img
            ?.updateLayoutParams<ConstraintLayout.LayoutParams> {
                width = dp(20)
                height = dp(20)
                topMargin = (topMargin - dp(3)).coerceAtLeast(0)
            }
    }

    private fun updateLangSwitchKey(visible: Boolean) {
        lang.visibility = if (visible) View.VISIBLE else View.GONE
    }

    override fun onReturnDrawableUpdate(returnDrawable: Int) {
        `return`.img.imageResource = returnDrawable
    }

    override fun onInputMethodUpdate(ime: InputMethodEntry) {
        space.mainText.text = buildString {
            append(ime.displayName)
            ime.subMode.run { label.ifEmpty { name.ifEmpty { null } } }?.let { append(" ($it)") }
        }
    }
}
