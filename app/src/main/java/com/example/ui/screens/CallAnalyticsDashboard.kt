package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.CryptoManager
import com.example.data.CallDirection
import com.example.data.CallLogItem
import com.example.ui.components.ContactMonogramAvatar
import com.example.ui.components.MengiEmptyState
import com.example.ui.components.NextGenGlassCard
import com.example.ui.components.NextGenIconOrb
import com.example.ui.components.formatCallDuration
import com.example.ui.components.nextGenAuroraBackdrop
import com.example.ui.components.nextGenPressScale
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalMengiColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class AnalyticsTimeRange(val label: String, val days: Int?) {
    LAST_7_DAYS("7 Days", 7),
    LAST_30_DAYS("30 Days", 30),
    ALL_TIME("All Time", null)
}

data class ContactDurationStat(
    val normalizedPhone: String,
    val displayName: String,
    val phoneNumber: String,
    val totalDurationSec: Long,
    val totalCalls: Int,
    val incomingCalls: Int,
    val outgoingCalls: Int,
    val missedCalls: Int
) {
    val averageDurationSec: Long
        get() {
            val connected = (incomingCalls + outgoingCalls).coerceAtLeast(1)
            return totalDurationSec / connected
        }
}

data class DailyCallStat(
    val dayLabel: String,
    val callCount: Int,
    val totalDurationSec: Long
)

data class TimeOfDayStat(
    val label: String,
    val rangeHint: String,
    val callCount: Int,
    val durationSec: Long
)

data class CallAnalyticsSummary(
    val totalCalls: Int = 0,
    val totalDurationSec: Long = 0L,
    val averageDurationSec: Long = 0L,
    val incomingCount: Int = 0,
    val outgoingCount: Int = 0,
    val missedCount: Int = 0,
    val blockedCount: Int = 0,
    val topContactsByDuration: List<ContactDurationStat> = emptyList(),
    val last7Days: List<DailyCallStat> = emptyList(),
    val timeOfDayStats: List<TimeOfDayStat> = emptyList(),
    val peakTimeOfDayLabel: String = "—"
)

/**
 * Pure analytics computation aggregating real MengiCall & Device call history into chart datasets.
 */
fun computeCallAnalytics(
    allCalls: List<CallLogItem>,
    range: AnalyticsTimeRange,
    nowMs: Long = System.currentTimeMillis()
): CallAnalyticsSummary {
    val cutoffMs = range.days?.let { days -> nowMs - days * 86_400_000L }
    val filtered = if (cutoffMs == null) allCalls else allCalls.filter { it.timestamp >= cutoffMs }

    val totalCalls = filtered.size
    val totalDurationSec = filtered.sumOf { it.durationSec.coerceAtLeast(0L) }
    val incomingCount = filtered.count { it.direction == CallDirection.INCOMING }
    val outgoingCount = filtered.count { it.direction == CallDirection.OUTGOING }
    val missedCount = filtered.count { it.direction == CallDirection.MISSED }
    val blockedCount = filtered.count { it.direction == CallDirection.BLOCKED }
    val connectedWithDuration = filtered.count { it.durationSec > 0L }.coerceAtLeast(1)
    val avgDurationSec = if (totalDurationSec > 0L) totalDurationSec / connectedWithDuration else 0L

    // Aggregate total call duration & call counts per contact
    val groupedByPhone = filtered.groupBy { CryptoManager.normalizePhone(it.phoneNumber).ifBlank { it.phoneNumber } }
    val topContacts = groupedByPhone.map { (normKey, logs) ->
        val preferredName = logs.firstOrNull { it.callerName.isNotBlank() && it.callerName != it.phoneNumber }?.callerName
            ?: logs.first().callerName.ifBlank { logs.first().phoneNumber }
        ContactDurationStat(
            normalizedPhone = normKey,
            displayName = preferredName,
            phoneNumber = logs.first().phoneNumber,
            totalDurationSec = logs.sumOf { it.durationSec.coerceAtLeast(0L) },
            totalCalls = logs.size,
            incomingCalls = logs.count { it.direction == CallDirection.INCOMING },
            outgoingCalls = logs.count { it.direction == CallDirection.OUTGOING },
            missedCalls = logs.count { it.direction == CallDirection.MISSED }
        )
    }.sortedWith(
        compareByDescending<ContactDurationStat> { it.totalDurationSec }
            .thenByDescending { it.totalCalls }
    ).take(8)

    // 7-day rolling daily call volume & duration chart
    val dayFormat = SimpleDateFormat("EEE", Locale.US)
    val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)
    val startOfToday = cal.timeInMillis

    val last7Days = (6 downTo 0).map { offset ->
        val dayStart = startOfToday - offset * 86_400_000L
        val dayEnd = dayStart + 86_400_000L
        val dayLogs = filtered.filter { it.timestamp in dayStart until dayEnd }
        DailyCallStat(
            dayLabel = if (offset == 0) "Today" else dayFormat.format(Date(dayStart)),
            callCount = dayLogs.size,
            totalDurationSec = dayLogs.sumOf { it.durationSec.coerceAtLeast(0L) }
        )
    }

    // Time-of-day calling habits (Morning, Afternoon, Evening, Night)
    var morningCalls = 0
    var morningDur = 0L
    var afternoonCalls = 0
    var afternoonDur = 0L
    var eveningCalls = 0
    var eveningDur = 0L
    var nightCalls = 0
    var nightDur = 0L

    val tempCal = Calendar.getInstance()
    filtered.forEach { call ->
        tempCal.timeInMillis = call.timestamp
        val hour = tempCal.get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 6..11 -> {
                morningCalls++
                morningDur += call.durationSec.coerceAtLeast(0L)
            }
            in 12..17 -> {
                afternoonCalls++
                afternoonDur += call.durationSec.coerceAtLeast(0L)
            }
            in 18..21 -> {
                eveningCalls++
                eveningDur += call.durationSec.coerceAtLeast(0L)
            }
            else -> {
                nightCalls++
                nightDur += call.durationSec.coerceAtLeast(0L)
            }
        }
    }

    val timeSlots = listOf(
        TimeOfDayStat("Morning", "06:00 – 12:00", morningCalls, morningDur),
        TimeOfDayStat("Afternoon", "12:00 – 18:00", afternoonCalls, afternoonDur),
        TimeOfDayStat("Evening", "18:00 – 22:00", eveningCalls, eveningDur),
        TimeOfDayStat("Night", "22:00 – 06:00", nightCalls, nightDur)
    )
    val peakSlot = timeSlots.maxByOrNull { it.callCount * 60L + it.durationSec }
    val peakLabel = if (peakSlot != null && peakSlot.callCount > 0) {
        "${peakSlot.label} (${peakSlot.rangeHint})"
    } else {
        "—"
    }

    return CallAnalyticsSummary(
        totalCalls = totalCalls,
        totalDurationSec = totalDurationSec,
        averageDurationSec = avgDurationSec,
        incomingCount = incomingCount,
        outgoingCount = outgoingCount,
        missedCount = missedCount,
        blockedCount = blockedCount,
        topContactsByDuration = topContacts,
        last7Days = last7Days,
        timeOfDayStats = timeSlots,
        peakTimeOfDayLabel = peakLabel
    )
}

/**
 * Full-screen Luxury Call History Analytics Dashboard with native interactive Jetpack Compose Canvas charts.
 */
@Composable
fun CallAnalyticsDashboardScreen(
    analytics: CallAnalyticsSummary,
    selectedRange: AnalyticsTimeRange,
    hasCallLogPermission: Boolean,
    onSelectRange: (AnalyticsTimeRange) -> Unit,
    onCallContact: (phone: String, name: String) -> Unit,
    onRequestCallLogSync: () -> Unit,
    onOpenDialpad: () -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)

    val extendedColors = LocalMengiColors.current
    val chartProgress = remember { Animatable(0f) }
    var selectedContactIndex by remember(selectedRange, analytics.topContactsByDuration.size) {
        mutableStateOf<Int?>(if (analytics.topContactsByDuration.isNotEmpty()) 0 else null)
    }
    var selectedDayIndex by remember(selectedRange) { mutableIntStateOf(6) }

    LaunchedEffect(selectedRange, analytics.totalCalls, analytics.totalDurationSec) {
        chartProgress.snapTo(0f)
        chartProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .nextGenAuroraBackdrop(intensity = 1f)
            .testTag("call_analytics_dashboard")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Next-Gen Spatial Glass Dashboard Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .nextGenPressScale(0.94f, onClick = onClose)
                        .testTag("analytics_back_btn"),
                    shape = RoundedCornerShape(15.dp),
                    color = extendedColors.glassSurface,
                    border = BorderStroke(1.dp, extendedColors.glassSpecular)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.analytics_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                NextGenIconOrb(
                    icon = Icons.Filled.Insights,
                    tint = MaterialTheme.colorScheme.primary,
                    size = 42.dp,
                    iconSize = 21.dp,
                    cornerRadius = 14.dp
                )
            }

            // Floating Spatial Capsule Timeframe Selector
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                shape = RoundedCornerShape(20.dp),
                color = extendedColors.glassSurface,
                border = BorderStroke(1.dp, extendedColors.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    AnalyticsTimeRange.entries.forEach { range ->
                        val selected = range == selectedRange
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .nextGenPressScale(0.95f) { onSelectRange(range) }
                                .testTag("analytics_range_${range.name.lowercase()}"),
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else extendedColors.cardBorder
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = range.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            if (analytics.totalCalls == 0) {
                MengiEmptyState(
                    icon = Icons.Filled.BarChart,
                    title = "No Call Stats",
                    subtitle = "",
                    actionLabel = if (!hasCallLogPermission) "Sync Call Log" else "Keypad",
                    onAction = if (!hasCallLogPermission) onRequestCallLogSync else onOpenDialpad
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 1. KPI Summary Grid (2x2)
                    item(key = "kpi_grid") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnalyticsKpiCard(
                                    icon = Icons.Filled.AccessTime,
                                    label = "Total Talk Time",
                                    value = formatHumanTalkTime(analytics.totalDurationSec),
                                    accent = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                AnalyticsKpiCard(
                                    icon = Icons.Filled.Call,
                                    label = "Total Calls",
                                    value = analytics.totalCalls.toString(),
                                    accent = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AnalyticsKpiCard(
                                    icon = Icons.Filled.Schedule,
                                    label = "Avg Duration",
                                    value = formatCallDuration(analytics.averageDurationSec),
                                    accent = extendedColors.goldAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                AnalyticsKpiCard(
                                    icon = Icons.Filled.Shield,
                                    label = "Blocked / Missed",
                                    value = "${analytics.blockedCount} / ${analytics.missedCount}",
                                    accent = extendedColors.emergency,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    // 2. Total Call Duration per Contact — Interactive Horizontal Bar Chart
                    item(key = "duration_per_contact_chart") {
                        DurationPerContactChartCard(
                            contacts = analytics.topContactsByDuration,
                            selectedIndex = selectedContactIndex,
                            progress = chartProgress.value,
                            onSelectIndex = { idx -> selectedContactIndex = idx },
                            onCallContact = onCallContact
                        )
                    }

                    // 3. Call Direction Breakdown — Interactive Donut Chart
                    item(key = "direction_donut_chart") {
                        CallDirectionDonutCard(
                            analytics = analytics,
                            progress = chartProgress.value
                        )
                    }

                    // 4. 7-Day Daily Calling Activity — Interactive Vertical Column Chart
                    item(key = "daily_column_chart") {
                        DailyActivityBarChartCard(
                            days = analytics.last7Days,
                            selectedIndex = selectedDayIndex.coerceIn(0, (analytics.last7Days.size - 1).coerceAtLeast(0)),
                            progress = chartProgress.value,
                            onSelectDay = { selectedDayIndex = it }
                        )
                    }

                    // 5. Time-of-Day Calling Habits
                    item(key = "time_of_day_habits") {
                        TimeOfDayHabitsCard(
                            slots = analytics.timeOfDayStats,
                            peakLabel = analytics.peakTimeOfDayLabel,
                            progress = chartProgress.value
                        )
                    }

                    item(key = "bottom_spacer") {
                        Spacer(modifier = Modifier.height(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    NextGenGlassCard(
        modifier = modifier,
        cornerRadius = 24.dp,
        accentColor = accent
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                NextGenIconOrb(
                    icon = icon,
                    tint = accent,
                    size = 32.dp,
                    iconSize = 17.dp,
                    cornerRadius = 11.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DurationPerContactChartCard(
    contacts: List<ContactDurationStat>,
    selectedIndex: Int?,
    progress: Float,
    onSelectIndex: (Int) -> Unit,
    onCallContact: (phone: String, name: String) -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val maxDuration = (contacts.maxOfOrNull { it.totalDurationSec } ?: 1L).coerceAtLeast(1L)
    val maxCallsFallback = (contacts.maxOfOrNull { it.totalCalls } ?: 1).coerceAtLeast(1)
    val useDurationScale = contacts.any { it.totalDurationSec > 0L }

    NextGenGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_duration_per_contact"),
        cornerRadius = 26.dp,
        accentColor = MaterialTheme.colorScheme.primary
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Call Duration per Contact",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Filled.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }

            contacts.forEachIndexed { index, stat ->
                val isSelected = selectedIndex == index
                val fraction = if (useDurationScale) {
                    (stat.totalDurationSec.toFloat() / maxDuration.toFloat()).coerceIn(0.06f, 1f)
                } else {
                    (stat.totalCalls.toFloat() / maxCallsFallback.toFloat()).coerceIn(0.1f, 1f)
                }
                val primaryColor = MaterialTheme.colorScheme.primary
                val secondaryColor = MaterialTheme.colorScheme.secondary
                val goldColor = extendedColors.goldAccent
                val trackColor = MaterialTheme.colorScheme.surfaceVariant

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .clickable { onSelectIndex(index) }
                        .padding(horizontal = 8.dp, vertical = 7.dp)
                        .testTag("contact_duration_bar_$index"),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            ContactMonogramAvatar(
                                name = stat.displayName,
                                colorIndex = stat.displayName.hashCode(),
                                size = 30.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stat.displayName,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${formatHumanTalkTime(stat.totalDurationSec)} • ${stat.totalCalls}x",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Native Compose Canvas Horizontal Animated Bar
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                    ) {
                        val radius = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            color = trackColor,
                            size = size,
                            cornerRadius = radius
                        )
                        val barWidth = (size.width * fraction * progress).coerceAtLeast(size.height)
                        val barColors = if (index == 0) {
                            listOf(primaryColor, goldColor)
                        } else {
                            listOf(primaryColor, secondaryColor)
                        }
                        drawRoundRect(
                            brush = Brush.horizontalGradient(barColors),
                            size = Size(barWidth, size.height),
                            cornerRadius = radius
                        )
                    }
                }
            }

            // Selected Contact Habit Inspector Pill
            val activeStat = selectedIndex?.let { contacts.getOrNull(it) }
            if (activeStat != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${activeStat.displayName} • Habits",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "In: ${activeStat.incomingCalls} • Out: ${activeStat.outgoingCalls} • Missed: ${activeStat.missedCalls} • Avg ${formatCallDuration(activeStat.averageDurationSec)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(extendedColors.incomingAccent)
                                .clickable { onCallContact(activeStat.phoneNumber, activeStat.displayName) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Call,
                                contentDescription = stringResource(R.string.cd_call_contact),
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallDirectionDonutCard(
    analytics: CallAnalyticsSummary,
    progress: Float
) {
    val extendedColors = LocalMengiColors.current
    val incomingColor = extendedColors.incomingAccent
    val outgoingColor = MaterialTheme.colorScheme.secondary
    val missedColor = extendedColors.goldAccent
    val blockedColor = extendedColors.emergency
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    val total = analytics.totalCalls.coerceAtLeast(1).toFloat()
    val segments = listOf(
        Triple("Incoming", analytics.incomingCount, incomingColor),
        Triple("Outgoing", analytics.outgoingCount, outgoingColor),
        Triple("Missed", analytics.missedCount, missedColor),
        Triple("Blocked", analytics.blockedCount, blockedColor)
    )

    NextGenGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_direction_donut"),
        cornerRadius = 26.dp,
        accentColor = MaterialTheme.colorScheme.secondary
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                text = "Call Direction Breakdown",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Native Compose Canvas Donut Chart
                Box(
                    modifier = Modifier.size(136.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 18.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                        val arcSize = Size(diameter, diameter)

                        drawArc(
                            color = trackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth)
                        )

                        var startAngle = -90f
                        segments.forEach { (_, count, color) ->
                            if (count > 0) {
                                val sweep = (count / total) * 360f * progress
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 3f).coerceAtLeast(2f),
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                                )
                                startAngle += sweep
                            }
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = analytics.totalCalls.toString(),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Calls",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Legend Column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    segments.forEach { (label, count, color) ->
                        val pct = ((count / total) * 100f).toInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "$count ($pct%)",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = color
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyActivityBarChartCard(
    days: List<DailyCallStat>,
    selectedIndex: Int,
    progress: Float,
    onSelectDay: (Int) -> Unit
) {
    val extendedColors = LocalMengiColors.current
    val maxCount = (days.maxOfOrNull { it.callCount } ?: 1).coerceAtLeast(1)
    val selectedDay = days.getOrNull(selectedIndex)
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    NextGenGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_daily_activity"),
        cornerRadius = 26.dp
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "7-Day Calling Rhythm",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (selectedDay != null) {
                        Text(
                            text = "${selectedDay.dayLabel}: ${selectedDay.callCount} calls • ${formatHumanTalkTime(selectedDay.totalDurationSec)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Interactive 7-column Vertical Bar Chart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { index, day ->
                    val isSelected = index == selectedIndex
                    val ratio = (day.callCount.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectDay(index) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = if (day.callCount > 0) day.callCount.toString() else "",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth(0.68f)
                                .height(94.dp)
                        ) {
                            val corner = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                            drawRoundRect(
                                color = trackColor,
                                size = size,
                                cornerRadius = corner
                            )
                            if (day.callCount > 0) {
                                val h = (size.height * ratio * progress).coerceAtLeast(10.dp.toPx())
                                drawRoundRect(
                                    brush = Brush.verticalGradient(
                                        if (isSelected) listOf(primaryColor, secondaryColor)
                                        else listOf(secondaryColor, primaryColor)
                                    ),
                                    topLeft = Offset(0f, size.height - h),
                                    size = Size(size.width, h),
                                    cornerRadius = corner
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = day.dayLabel.take(3),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            ),
                            color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TimeOfDayHabitsCard(
    slots: List<TimeOfDayStat>,
    peakLabel: String,
    progress: Float
) {
    val extendedColors = LocalMengiColors.current
    val maxCalls = (slots.maxOfOrNull { it.callCount } ?: 1).coerceAtLeast(1)
    val gold = extendedColors.goldAccent
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant

    NextGenGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chart_time_of_day_habits"),
        cornerRadius = 26.dp,
        accentColor = extendedColors.goldAccent
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Time-of-Day Calling Habits",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Peak Window: $peakLabel",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = gold
            )

            slots.forEach { slot ->
                val frac = (slot.callCount.toFloat() / maxCalls.toFloat()).coerceIn(0f, 1f)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${slot.label} (${slot.rangeHint})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${slot.callCount} calls • ${formatHumanTalkTime(slot.durationSec)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(9.dp)
                    ) {
                        val cr = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(color = track, size = size, cornerRadius = cr)
                        if (slot.callCount > 0) {
                            val w = (size.width * frac * progress).coerceAtLeast(size.height)
                            drawRoundRect(
                                brush = Brush.horizontalGradient(listOf(gold, primary)),
                                size = Size(w, size.height),
                                cornerRadius = cr
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatHumanTalkTime(seconds: Long): String {
    if (seconds <= 0L) return "0s"
    val hrs = seconds / 3600L
    val mins = (seconds % 3600L) / 60L
    val secs = seconds % 60L
    return when {
        hrs > 0L -> "${hrs}h ${mins}m"
        mins > 0L -> "${mins}m ${secs}s"
        else -> "${secs}s"
    }
}
