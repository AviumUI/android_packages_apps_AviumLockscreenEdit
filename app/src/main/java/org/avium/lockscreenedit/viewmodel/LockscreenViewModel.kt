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

package org.avium.lockscreenedit.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.avium.lockscreenedit.R
import org.avium.lockscreenedit.config.StyleConfig
import org.avium.lockscreenedit.utils.SystemSettingsManager

class LockscreenViewModel : ViewModel() {

    val clockStyles = StyleConfig.availableStyles

    private val _isImporting = MutableStateFlow(false)
    val isImporting: StateFlow<Boolean> = _isImporting.asStateFlow()

    fun onApply(context: Context, styleId: Int): Boolean =
        saveSettings(context) { SystemSettingsManager.applySettings(context, styleId) }

    private fun saveSettings(context: Context, save: () -> Unit): Boolean =
        try {
            save()
            true
        } catch (e: Exception) {
            Toast.makeText(
                    context,
                    e.message ?: "Unable to save lockscreen settings",
                    Toast.LENGTH_LONG,
                )
                .show()
            false
        }

    fun onApplyWithColors(
        context: Context,
        styleId: Int,
        hourColor: Color,
        minuteColor: Color,
        dayColor: Color,
        dotColor: Color,
        isBlurEnabled: Boolean,
    ): Boolean =
        saveSettings(context) {
            val hourColorHex = String.format("%08X", hourColor.toArgb())
            val minuteColorHex = String.format("%08X", minuteColor.toArgb())
            val dayColorHex = String.format("%08X", dayColor.toArgb())
            val dotColorHex = String.format("%08X", dotColor.toArgb())

            SystemSettingsManager.applyCustomColors(
                context,
                styleId,
                hourColorHex,
                minuteColorHex,
                dayColorHex,
                dotColorHex,
                isBlurEnabled,
            )
        }

    /**
     * Imports and applies a custom theme ZIP off the main thread while updating [isImporting].
     * Invokes [onResult] on the main thread when complete.
     */
    fun importAndApplyCustomZipAsync(
        context: Context,
        uri: Uri,
        onResult: (Boolean) -> Unit,
    ) {
        if (_isImporting.value) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            _isImporting.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching { copyAndApplyZip(appContext, uri) }
            }
            _isImporting.value = false
            result.fold(
                onSuccess = {
                    Toast.makeText(
                            appContext,
                            appContext.getString(R.string.custom_zip_apply_success),
                            Toast.LENGTH_SHORT,
                        )
                        .show()
                    onResult(true)
                },
                onFailure = { e ->
                    Toast.makeText(
                            appContext,
                            appContext.getString(R.string.custom_zip_apply_failed) + ": ${e.message}",
                            Toast.LENGTH_LONG,
                        )
                        .show()
                    onResult(false)
                },
            )
        }
    }

    fun importAndApplyCustomZip(context: Context, uri: Uri): Boolean {
        return try {
            copyAndApplyZip(context, uri)
            Toast.makeText(
                    context,
                    context.getString(R.string.custom_zip_apply_success),
                    Toast.LENGTH_SHORT,
                )
                .show()
            true
        } catch (e: Exception) {
            Toast.makeText(
                    context,
                    context.getString(R.string.custom_zip_apply_failed) + ": ${e.message}",
                    Toast.LENGTH_LONG,
                )
                .show()
            false
        }
    }

    private fun copyAndApplyZip(context: Context, uri: Uri) {
        val themeName = sanitizeThemeName(getFileName(context, uri))
        val zipFile = File.createTempFile("lockscreen_theme_", ".zip", context.cacheDir)

        try {
            val inputStream =
                context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException(context.getString(R.string.custom_zip_invalid))
            inputStream.use { input ->
                FileOutputStream(zipFile).use { output -> input.copyTo(output) }
            }
            SystemSettingsManager.applyCustomZipTheme(context, zipFile, themeName)
        } finally {
            zipFile.delete()
        }
    }

    private fun sanitizeThemeName(rawName: String?): String {
        val cleaned =
            rawName
                ?.substringAfterLast('/')
                ?.substringAfterLast('\\')
                ?.filterNot { it.isISOControl() }
                ?.let { name ->
                    if (name.endsWith(".zip", ignoreCase = true)) {
                        name.substring(0, name.length - 4)
                    } else {
                        name
                    }
                }
                ?.replace(Regex("[/\\\\:]"), "")
                ?.replace(Regex("\\.{2,}"), "")
                ?.trim()
                ?.trim('.')
                ?.take(MAX_THEME_NAME_LENGTH)
                ?.trim()
        return if (cleaned.isNullOrBlank()) {
            "custom_theme_${System.currentTimeMillis()}"
        } else {
            cleaned
        }
    }

    private fun getFileName(context: Context, uri: Uri): String? {
        var result: String? = null
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        result = cursor.getString(idx)
                    }
                }
            }
        }
        if (result == null) {
            result = uri.lastPathSegment
        }
        return result
    }

    private companion object {
        private const val MAX_THEME_NAME_LENGTH = 64
    }
}
