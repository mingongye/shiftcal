package com.shiftcal.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shiftcal.app.domain.model.Shift
import com.shiftcal.app.domain.model.ShiftStatus
import com.shiftcal.app.data.ThemeStyle
import com.shiftcal.app.ui.theme.LocalThemeStyle
import com.shiftcal.app.ui.theme.ShiftEmptyTint
import com.shiftcal.app.ui.theme.appCorner

/** 统一卡片容器。 */
@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val style = LocalThemeStyle.current
    val corner = when (style) {
        ThemeStyle.PLAYFUL -> 24.dp
        ThemeStyle.MINIMAL -> 12.dp
        ThemeStyle.SKEUOMORPHIC -> 14.dp
        ThemeStyle.DEFAULT -> 20.dp
    }
    val elevation = when (style) {
        ThemeStyle.PLAYFUL -> 2.dp
        ThemeStyle.MINIMAL -> 0.dp
        ThemeStyle.SKEUOMORPHIC -> 6.dp
        ThemeStyle.DEFAULT -> 1.dp
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(corner.appCorner),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        border = BorderStroke(
            width = 1.dp,
            color = if (style == ThemeStyle.SKEUOMORPHIC) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            },
        ),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/** 卡片小标题。 */
@Composable
fun CardTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        modifier = modifier.padding(bottom = 8.dp),
    )
}

/** 统计数字块。 */
@Composable
fun StatBlock(
    label: String,
    value: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .background(tint.copy(alpha = 0.12f), RoundedCornerShape(12.dp.appCorner))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = tint,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** 状态色；无安排时用中性灰。 */
fun statusTint(status: ShiftStatus?): Color =
    status?.let { Color(it.colorArgb) } ?: ShiftEmptyTint

/** 安排显示文本：状态名 + 时间段（若有）。 */
fun shiftText(shift: Shift?, status: ShiftStatus?): String = when {
    shift == null -> "—"
    status == null -> "—"
    else -> shift.displayText(status)
}

/** 顶部提示条，可带跳转动作。 */
@Composable
fun NoticeBar(
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    tint: Color = MaterialTheme.colorScheme.errorContainer,
    contentColor: Color = MaterialTheme.colorScheme.onErrorContainer,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(tint, RoundedCornerShape(12.dp.appCorner))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        if (secondaryActionLabel != null && onSecondaryAction != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = contentColor,
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (actionLabel != null && onAction != null) {
                        TextButton(onClick = onAction) {
                            Text(actionLabel, color = contentColor)
                        }
                    }
                    TextButton(onClick = onSecondaryAction) {
                        Text(secondaryActionLabel, color = contentColor)
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = contentColor,
                )
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = contentColor,
                    modifier = Modifier.weight(1f),
                )
                if (actionLabel != null && onAction != null) {
                    TextButton(onClick = onAction) {
                        Text(actionLabel, color = contentColor)
                    }
                }
            }
        }
    }
}

/** 空状态。 */
@Composable
fun EmptyState(
    text: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) { Text(actionLabel) }
        }
    }
}
