/*
 * SPDX-License-Identifier: LGPL-2.1-or-later
 * SPDX-FileCopyrightText: Copyright 2021-2026 Fcitx5 for Android Contributors
 */
package org.fcitx.fcitx5.android.data.table

import android.content.Context
import org.fcitx.fcitx5.android.R
import org.fcitx.fcitx5.android.data.prefs.AppPrefs
import timber.log.Timber
import java.io.File

/**
 * 负责将主包内置的五笔画码表（stroke.conf 与 stroke_dict.txt）
 * 编译并安装到 fcitx5 码表目录，供 libtable 引擎直接加载。
 */
object BuiltinStrokeTableInstaller {

    const val INPUT_METHOD_UNIQUE_NAME = "stroke"
    private const val CONF_FILE_NAME = "stroke.conf"
    private const val DICT_FILE_NAME = "stroke.main.dict"

    /**
     * 内置码表资源版本号：
     * v1: 初始全字库版本
     * v2: 开启 UseSystemLanguageModel 与关闭 SortByCodeLength，切换为 8105 现代简体高频字库
     */
    private const val CURRENT_VERSION = 2

    /**
     * 确保内置五笔画码表已安装或升级至最新版本。
     * 若用户此前安装过并手动删除了 stroke.conf，则尊重用户选择不强制恢复。
     */
    fun ensureInstalled(context: Context) {
        val prefs = AppPrefs.getInstance().internal
        val installedVersion = prefs.builtinStrokeVersion.getValue()
        if (installedVersion >= CURRENT_VERSION) {
            return
        }

        val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
        val inputMethodDir = File(baseDir, "data/inputmethod").apply { mkdirs() }
        val tableDir = File(baseDir, "data/table").apply { mkdirs() }
        val confFile = File(inputMethodDir, CONF_FILE_NAME)
        val dictFile = File(tableDir, DICT_FILE_NAME)

        val wasInstalledBefore = prefs.builtinStrokeInstalled.getValue() || installedVersion > 0
        if (wasInstalledBefore && !confFile.exists()) {
            // 用户曾手动删除内置笔画输入法，跳过升级并记录版本号
            prefs.builtinStrokeVersion.setValue(CURRENT_VERSION)
            return
        }

        val hadExistingFiles = confFile.exists() && dictFile.exists()

        runCatching {
            // 先编译到临时二进制文件，成功后再原子替换，避免覆盖中途失败导致旧码表损坏
            val tempTxt = File(context.cacheDir, "builtin_stroke_dict.txt")
            val tempDict = File(context.cacheDir, "builtin_stroke_dict.main.dict")
            try {
                context.resources.openRawResource(R.raw.stroke_dict).use { input ->
                    tempTxt.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                TableManager.tableDictConv(
                    tempTxt.absolutePath,
                    tempDict.absolutePath,
                    TableManager.MODE_TXT_TO_BIN
                )
                tempDict.copyTo(dictFile, overwrite = true)
            } finally {
                tempTxt.delete()
                tempDict.delete()
            }

            context.resources.openRawResource(R.raw.stroke_conf).use { input ->
                confFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            }

            prefs.builtinStrokeInstalled.setValue(true)
            prefs.builtinStrokeVersion.setValue(CURRENT_VERSION)
            Timber.i("Builtin stroke table installed/upgraded to v$CURRENT_VERSION")
        }.onFailure { e ->
            if (!hadExistingFiles && !dictFile.exists()) {
                confFile.delete()
            }
            Timber.e(e, "Failed to install/upgrade builtin stroke table to v$CURRENT_VERSION")
        }
    }
}
