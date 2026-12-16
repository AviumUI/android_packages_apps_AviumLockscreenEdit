/*
 * Copyright (C) 2025-2026 The AviumUI Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.avium.lockscreenedit.utils

import android.content.Context
import android.os.Environment
import android.provider.Settings
import java.io.File
import org.json.JSONObject

object SystemSettingsManager {
    // A single provider write commits the complete appearance; SystemUI never sees
    // a partially written style, and settings remain isolated between users.
    private const val CONFIG = "avium_custom_lockscreen_config"
    private val APPEARANCE_KEYS =
        arrayOf(
            "color",
            "hour_color",
            "minute_color",
            "day_color",
            "weekday_color",
            "month_color",
            "dot_color",
        )

    data class ClockAppearance(
        val hour: Int = android.graphics.Color.WHITE,
        val minute: Int = android.graphics.Color.WHITE,
        val day: Int = android.graphics.Color.WHITE,
        val dot: Int = android.graphics.Color.WHITE,
        val blur: Boolean = false,
    )

    fun supportsBlur(styleId: Int): Boolean =
        styleId in setOf(2, 5, 6, 8, 9, 11, 12, 13, 14, 15, 16, 17)

    private fun readConfig(context: Context): JSONObject {
        val raw = Settings.Secure.getString(context.contentResolver, CONFIG)
        return try {
            if (raw.isNullOrEmpty()) JSONObject() else JSONObject(raw)
        } catch (e: org.json.JSONException) {
            android.util.Log.w("AVIUM_LOCKSCREEN", "Invalid saved appearance; using defaults", e)
            JSONObject()
        }
    }

    private fun writeConfig(context: Context, config: JSONObject) {
        check(Settings.Secure.putString(context.contentResolver, CONFIG, config.toString())) {
            "Unable to save lockscreen settings"
        }
    }

    fun getAppearance(context: Context, styleId: Int): ClockAppearance {
        val config = readConfig(context)
        val appearance =
            config.optJSONObject("styles")?.optJSONObject(styleId.toString())
                ?: if (config.optInt("type", 1) == styleId) config else return ClockAppearance()
        fun color(key: String, fallback: String = "FFFFFF"): Int {
            val raw = appearance.optString(key).ifEmpty { fallback }
            return try {
                android.graphics.Color.parseColor(
                    if (raw.matches(Regex("[0-9a-fA-F]{6}|[0-9a-fA-F]{8}"))) "#$raw" else raw
                )
            } catch (_: IllegalArgumentException) {
                android.graphics.Color.WHITE
            }
        }
        val base = appearance.optString("color", "FFFFFF")
        return ClockAppearance(
            color("hour_color", base),
            color("minute_color", base),
            color("day_color"),
            color("dot_color"),
            supportsBlur(styleId) && base.equals("blur", ignoreCase = true),
        )
    }

    fun applySettings(context: Context, styleId: Int) {
        // Selecting a style must not discard colors just saved in its editor.
        val appearance = getAppearance(context, styleId)
        fun hex(color: Int) = String.format("%08X", color)
        applyCustomColors(
            context,
            styleId,
            hex(appearance.hour),
            hex(appearance.minute),
            hex(appearance.day),
            hex(appearance.dot),
            appearance.blur,
        )
    }

    private fun snapshotAppearance(config: JSONObject): JSONObject {
        val styles = config.optJSONObject("styles") ?: JSONObject()
        val prevType = config.optInt("type", -1)
        if (prevType >= 0) {
            val previous = JSONObject()
            for (key in APPEARANCE_KEYS) {
                if (config.has(key) && !config.isNull(key)) {
                    previous.put(key, config.get(key))
                }
            }
            if (previous.length() > 0) {
                styles.put(prevType.toString(), previous)
            }
        }
        config.put("styles", styles)
        return styles
    }

    fun applyCustomColors(
        context: Context,
        styleId: Int,
        hourColor: String,
        minuteColor: String,
        dayColor: String,
        dotColor: String,
        isBlurEnabled: Boolean,
    ) {
        val config = readConfig(context)
        // Preserve the outgoing style before switching to another one.
        val styles = snapshotAppearance(config)
        val appearance =
            JSONObject().apply {
                put("color", if (isBlurEnabled && supportsBlur(styleId)) "blur" else "FFFFFF")
                put("hour_color", hourColor)
                put("minute_color", minuteColor)
                put("day_color", dayColor)
                put("weekday_color", dayColor)
                put("month_color", dayColor)
                put("dot_color", dotColor)
            }
        styles.put(styleId.toString(), appearance)
        appearance.keys().forEach { config.put(it, appearance.get(it)) }
        config.put("styles", styles)
        config.put("type", styleId)
        config.put("enabled", true)
        writeConfig(context, config)
    }

    fun getCurrentStyleId(context: Context): Int = readConfig(context).optInt("type", 1)

    fun applyCustomZipTheme(context: Context, sourceFile: File, themeName: String) {
        val publicDir =
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        check(publicDir.isDirectory || publicDir.mkdirs()) { "Unable to create theme directory" }
        val destFile = File(publicDir, "lockscreen-theme-${System.currentTimeMillis()}.zip")
        sourceFile.copyTo(destFile)
        val config =
            readConfig(context).apply {
                snapshotAppearance(this)
                put("enabled", true)
                put("type", 19)
                put("theme_zip_path", destFile.absolutePath)
                put("theme_name", themeName)
            }
        try {
            writeConfig(context, config)
        } catch (e: Exception) {
            destFile.delete()
            throw e
        }
        sourceFile.delete()
    }
}
