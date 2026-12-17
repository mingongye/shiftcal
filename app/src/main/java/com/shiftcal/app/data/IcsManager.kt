package com.shiftcal.app.data

import android.content.Context
import android.net.Uri
import com.shiftcal.app.widget.WidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter

/** ICS 导入导出到用户选择的位置。 */
class IcsManager(
    private val context: Context,
    private val shiftRepository: ShiftRepository,
    private val statusRepository: StatusRepository,
    private val widgetUpdater: WidgetUpdater,
) {
    suspend fun exportTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val text = IcsCodec.buildIcs(
                shifts = shiftRepository.getAll(),
                statuses = statusRepository.getAll(),
            )
            context.contentResolver.openOutputStream(uri)?.use { out ->
                OutputStreamWriter(out, Charsets.UTF_8).use { it.write(text) }
            } ?: return@withContext false
            true
        } catch (e: Exception) {
            false
        }
    }

    suspend fun importFrom(uri: Uri): IcsImportResult? = withContext(Dispatchers.IO) {
        try {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val text = input.use { readTextLimited(it, 2_000_000) } ?: return@withContext null
            val events = IcsCodec.parseIcs(text)
            val result = IcsCodec.toShifts(events, statusRepository.getAll())
            if (result.shifts.isNotEmpty()) {
                shiftRepository.upsertAll(result.shifts)
                widgetUpdater.refresh()
            }
            result
        } catch (e: Exception) {
            null
        }
    }

    private fun readTextLimited(input: InputStream, maxChars: Int): String? {
        val reader = InputStreamReader(input, Charsets.UTF_8)
        val sb = StringBuilder()
        val buf = CharArray(8192)
        while (true) {
            val n = reader.read(buf)
            if (n < 0) break
            if (sb.length + n > maxChars) return null
            sb.append(buf, 0, n)
        }
        return sb.toString()
    }
}
