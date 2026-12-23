/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.table

import android.content.Context
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.core.InputMethodEntry
import timber.log.Timber

/**
 * 笔画输入法专属前缀联想引擎：
 * 补齐 libime 分词语言模型无法根据单字首字（如“什”->“么”、“今”->“天”）补全多字词的短板，
 * 支持单字前缀与双字前缀的连续链式联想。
 */
object StrokePredictionEngine {

    @Volatile
    private var prefixMap: Map<String, List<String>>? = null

    private val loadLock = Any()

    /**
     * 判断输入法是否为笔画码表输入法（统一给 KeyboardWindow 与 InputView 复用）
     */
    fun isStrokeInputMethod(ime: InputMethodEntry): Boolean {
        return ime.uniqueName == BuiltinStrokeTableInstaller.INPUT_METHOD_UNIQUE_NAME ||
            (ime.addon == "table" && ime.uniqueName.contains("stroke", ignoreCase = true))
    }

    /**
     * 判断字符是否属于常用 CJK 汉字区
     */
    fun isCjkChar(c: Char): Boolean {
        val code = c.code
        return code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF
    }

    /**
     * 预加载联想词表（可在后台线程调用，重复调用安全）
     */
    fun preload(context: Context) {
        if (prefixMap != null) return
        synchronized(loadLock) {
            if (prefixMap != null) return
            val map = HashMap<String, List<String>>(20000)
            runCatching {
                context.resources.openRawResource(R.raw.stroke_prediction)
                    .bufferedReader(Charsets.UTF_8)
                    .useLines { lines ->
                        lines.forEach { line ->
                            val tabIdx = line.indexOf('\t')
                            if (tabIdx > 0 && tabIdx + 1 < line.length) {
                                val key = line.substring(0, tabIdx)
                                val values = line.substring(tabIdx + 1).split(' ')
                                if (values.isNotEmpty()) {
                                    map[key] = values
                                }
                            }
                        }
                    }
                prefixMap = map
                Timber.i("Loaded stroke prediction table: ${map.size} prefixes")
            }.onFailure { e ->
                Timber.e(e, "Failed to load stroke prediction table")
            }
        }
    }

    /**
     * 根据最近上屏的中文尾缀返回前缀联想候选词（先匹配双字前缀，再补充单字前缀，去重）
     */
    fun predict(context: Context, recentText: String, limit: Int = 16): List<String> {
        if (recentText.isEmpty() || !isCjkChar(recentText.last())) {
            return emptyList()
        }
        val map = prefixMap ?: run {
            preload(context)
            prefixMap ?: return emptyList()
        }
        val result = ArrayList<String>(limit)
        val seen = HashSet<String>(limit * 2)

        // 优先匹配最近 2 字前缀（例如“什么” -> “时候 / 样的 / 意思”）
        if (recentText.length >= 2) {
            val key2 = recentText.substring(recentText.length - 2)
            map[key2]?.forEach { word ->
                if (result.size < limit && seen.add(word)) {
                    result.add(word)
                }
            }
        }
        // 再补充最近 1 字前缀（例如“什” -> “么 / 么时候 / 么样”）
        if (result.size < limit) {
            val key1 = recentText.substring(recentText.length - 1)
            map[key1]?.forEach { word ->
                if (result.size < limit && seen.add(word)) {
                    result.add(word)
                }
            }
        }
        return result
    }
}
