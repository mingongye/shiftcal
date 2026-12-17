package com.shiftcal.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 通用自定义颜色弹窗：
 * - 红 / 绿 / 蓝三个滑杆
 * - 直接输入 #RRGGBB
 * - 实时预览，确认后返回不透明 ARGB
 */
@Composable
fun ColorPickerDialog(
    initialColor: Long,
    title: String = "自定义颜色",
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val initialRgb = (initialColor and 0xFFFFFFL).toInt()
    var red by remember(initialColor) { mutableStateOf((initialRgb shr 16) and 0xFF) }
    var green by remember(initialColor) { mutableStateOf((initialRgb shr 8) and 0xFF) }
    var blue by remember(initialColor) { mutableStateOf(initialRgb and 0xFF) }
    var hexInput by remember(initialColor) { mutableStateOf(rgbToHex(red, green, blue)) }

    fun syncHex() {
        hexInput = rgbToHex(red, green, blue)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF000000L or rgbToLong(red, green, blue))),
                )
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { value ->
                        val cleaned = value.trim().uppercase(Locale.US)
                            .removePrefix("#")
                            .filter { it in "0123456789ABCDEF" }
                            .take(6)
                        hexInput = "#$cleaned"
                        if (cleaned.length == 6) {
                            val parsed = cleaned.toIntOrNull(16)
                            if (parsed != null) {
                                red = (parsed shr 16) and 0xFF
                                green = (parsed shr 8) and 0xFF
                                blue = parsed and 0xFF
                            }
                        }
                    },
                    label = { Text("十六进制颜色（#RRGGBB）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                ColorChannelRow(
                    label = "红",
                    value = red,
                    onChange = {
                        red = it
                        syncHex()
                    },
                )
                ColorChannelRow(
                    label = "绿",
                    value = green,
                    onChange = {
                        green = it
                        syncHex()
                    },
                )
                ColorChannelRow(
                    label = "蓝",
                    value = blue,
                    onChange = {
                        blue = it
                        syncHex()
                    },
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(0xFF000000L or rgbToLong(red, green, blue))
                },
            ) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun ColorChannelRow(
    label: String,
    value: Int,
    onChange: (Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(
                    when (label) {
                        "红" -> Color(0xFFE53935)
                        "绿" -> Color(0xFF43A047)
                        else -> Color(0xFF1E88E5)
                    }
                ),
        )
        Text(
            text = label,
            modifier = Modifier
                .padding(start = 8.dp)
                .width(18.dp),
            style = MaterialTheme.typography.bodySmall,
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = 0f..255f,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value.toString(),
            modifier = Modifier.width(34.dp),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

private fun rgbToHex(red: Int, green: Int, blue: Int): String =
    String.format(Locale.US, "#%02X%02X%02X", red, green, blue)

private fun rgbToLong(red: Int, green: Int, blue: Int): Long =
    ((red shl 16) or (green shl 8) or blue).toLong()
