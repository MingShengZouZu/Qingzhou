package com.smbbrowser.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smbbrowser.app.ui.common.QingzhouChip
import com.smbbrowser.app.ui.theme.DayNightSchedule
import com.smbbrowser.app.ui.theme.DayPhase
import com.smbbrowser.app.ui.theme.LocalQingzhouGlass
import com.smbbrowser.app.ui.theme.ThemeSeason
import com.smbbrowser.app.ui.theme.formatMinuteOfDay
import com.smbbrowser.app.ui.theme.qingzhouGlassSurface
import com.smbbrowser.app.ui.theme.stepMinuteOfDay

private const val STEP_MINUTES = 30

@Composable
internal fun ThemeFlowSettingsPanel(
    dayStartMinute: Int,
    nightStartMinute: Int,
    onScheduleChange: (dayStartMinute: Int, nightStartMinute: Int) -> Unit,
) {
    val g = LocalQingzhouGlass.current
    val activePhase = if (g.isDark) DayPhase.NIGHT else DayPhase.DAY
    val phaseTint = if (g.isDark) Color(0xFF9ACFFF) else Color(0xFF1E4266)
    val phaseBg = if (g.isDark) Color(0x2482C0FF) else Color(0x141E4266)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "昼夜流转时段",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = activePhase.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = phaseTint,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(phaseBg)
                        .padding(horizontal = 8.dp, vertical = 2.5.dp),
                )
            }
            Text(
                text = ThemeSeason.WINTER_PLUM.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TimeStepperTile(
                title = "入昼时间",
                minuteOfDay = dayStartMinute,
                onStep = { delta ->
                    onScheduleChange(stepMinuteOfDay(dayStartMinute, delta), nightStartMinute)
                },
                modifier = Modifier.weight(1f),
            )
            TimeStepperTile(
                title = "入夜时间",
                minuteOfDay = nightStartMinute,
                onStep = { delta ->
                    onScheduleChange(dayStartMinute, stepMinuteOfDay(nightStartMinute, delta))
                },
                modifier = Modifier.weight(1f),
            )
        }

        val presets = DayNightSchedule.PRESETS
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.chunked(2).forEach { rowPresets ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    rowPresets.forEach { preset ->
                        val isMatch = dayStartMinute == preset.dayStartMinute &&
                            nightStartMinute == preset.nightStartMinute
                        val dayStr = formatMinuteOfDay(preset.dayStartMinute)
                        val nightStr = formatMinuteOfDay(preset.nightStartMinute)
                        QingzhouChip(
                            selected = isMatch,
                            onClick = { onScheduleChange(preset.dayStartMinute, preset.nightStartMinute) },
                            label = "${preset.label} $dayStr/$nightStr",
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Text(
            text = "按本地时间自动流转，到点同步切换界面与品牌徽标。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun TimeStepperTile(
    title: String,
    minuteOfDay: Int,
    onStep: (deltaMinutes: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileShape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .qingzhouGlassSurface(shape = tileShape, borderWidth = 0.75.dp)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepCircleButton(symbol = "−", onClick = { onStep(-STEP_MINUTES) })
            Text(
                text = formatMinuteOfDay(minuteOfDay),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            StepCircleButton(symbol = "+", onClick = { onStep(STEP_MINUTES) })
        }
    }
}

@Composable
private fun StepCircleButton(
    symbol: String,
    onClick: () -> Unit,
) {
    val g = LocalQingzhouGlass.current
    val bg = if (g.isDark) Color.White.copy(alpha = 0.08f) else Color(0xFF142842).copy(alpha = 0.06f)
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = symbol,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
