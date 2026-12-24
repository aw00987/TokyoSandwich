package com.github.aw00987.tokyosandwich.calendar.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.github.aw00987.tokyosandwich.R
import com.github.aw00987.tokyosandwich.calendar.data.JapaneseHolidays
import com.github.aw00987.tokyosandwich.calendar.data.UpcomingHoliday
import com.github.aw00987.tokyosandwich.ui.theme.TokyoSandwichTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle

private const val FIRST_HOLIDAYS = 4
private const val ALL_HOLIDAYS = 18

/**
 * The page the widget's time side opens: the time, a month to leaf through with Japan's holidays marked, and the
 * coming holidays with the days left. Tapping one turns the month to it.
 */
@Composable
fun CalendarScreen(onBack: () -> Unit) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1_000)
        }
    }
    BackHandler(onBack = onBack)
    CalendarContent(now.withSecond(0).withNano(0), onBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CalendarContent(now: LocalDateTime, onBack: () -> Unit) {
    val today = now.toLocalDate()
    val locale = LocalConfiguration.current.locales[0]
    // Months from the current one.
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val holidays = remember(today, showAll) {
        JapaneseHolidays.upcoming(today, if (showAll) ALL_HOLIDAYS else FIRST_HOLIDAYS)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.calendar_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            painterResource(R.drawable.ic_arrow_back),
                            stringResource(R.string.back)
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(scroll)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    now.format(DateTimeFormatter.ofPattern("H:mm")),
                    style = MaterialTheme.typography.displayLarge,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    "${today.monthValue}/${today.dayOfMonth} " +
                            today.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.alignByBaseline(),
                )
            }
            Month(
                YearMonth.from(today).plusMonths(offset.toLong()),
                today,
                onPrevious = { offset-- },
                onNext = { offset++ },
            )
            Text(
                stringResource(R.string.calendar_upcoming),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
            )
            holidays.forEach { upcoming ->
                HolidayRow(upcoming) {
                    val date = upcoming.holiday.date
                    offset = (date.year - today.year) * 12 + date.monthValue - today.monthValue
                    scope.launch { scroll.animateScrollTo(0) }
                }
                HorizontalDivider()
            }
            if (!showAll) {
                TextButton(onClick = { showAll = true }) {
                    Text(stringResource(R.string.calendar_show_all))
                }
            }
        }
    }
}

/** One month, weeks from Sunday as in Japan. Holidays are red on a tint, Sundays red, today is filled. */
@Composable
private fun Month(
    month: YearMonth,
    today: LocalDate,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val holidays = remember(month) { JapaneseHolidays.of(month.year).associateBy { it.date } }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.year_month, month.year, month.monthValue),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onPrevious) {
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                stringResource(R.string.home_previous_month),
                Modifier.rotate(180f),
            )
        }
        IconButton(onClick = onNext) {
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                stringResource(R.string.home_next_month)
            )
        }
    }
    val sundayFirst = List(7) { DayOfWeek.SUNDAY.plus(it.toLong()) }
    Row(Modifier.fillMaxWidth()) {
        sundayFirst.forEach { day ->
            Text(
                day.getDisplayName(TextStyle.NARROW, locale),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
        }
    }
    val blanks = month.atDay(1).dayOfWeek.value % 7
    val days = List(blanks) { null } + List(month.lengthOfMonth()) { month.atDay(it + 1) }
    days.chunked(7).forEach { week ->
        Row(Modifier.fillMaxWidth()) {
            repeat(7) { index ->
                Box(
                    Modifier
                        .weight(1f)
                        .height(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    week.getOrNull(index)?.let { Day(it, it == today, it in holidays) }
                }
            }
        }
    }
}

@Composable
private fun Day(date: LocalDate, isToday: Boolean, isHoliday: Boolean) {
    val colors = MaterialTheme.colorScheme
    val red = colorResource(R.color.holiday_red)
    val fill = when {
        isToday && isHoliday -> red
        isToday -> colors.primary
        isHoliday -> red.copy(alpha = 0.15f)
        else -> Color.Transparent
    }
    val text = when {
        isToday && isHoliday -> colors.surface
        isToday -> colors.onPrimary
        isHoliday || date.dayOfWeek == DayOfWeek.SUNDAY -> red
        else -> colors.onSurface
    }
    Box(
        Modifier
            .size(36.dp)
            .background(fill, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            date.dayOfMonth.toString(),
            color = text,
            fontWeight = if (isToday || isHoliday) FontWeight.Bold else null,
        )
    }
}

@Composable
private fun HolidayRow(upcoming: UpcomingHoliday, onClick: () -> Unit) {
    val date = upcoming.holiday.date
    val locale = LocalConfiguration.current.locales[0]
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "${date.monthValue}/${date.dayOfMonth}",
            style = MaterialTheme.typography.titleLarge,
            color = colorResource(R.color.holiday_red),
            modifier = Modifier.width(76.dp),
        )
        Column(Modifier.weight(1f)) {
            Text(upcoming.holiday.name, style = MaterialTheme.typography.bodyLarge)
            Text(
                if (upcoming.daysOff > 2) {
                    stringResource(R.string.calendar_days_off, weekday, upcoming.daysOff)
                } else {
                    weekday
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            if (upcoming.daysLeft == 0) stringResource(R.string.weather_today)
            else stringResource(R.string.calendar_days_left, upcoming.daysLeft),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun CalendarScreenPreview() {
    TokyoSandwichTheme(dynamicColor = false) {
        CalendarContent(LocalDateTime.of(2026, 12, 24, 18, 50), onBack = {})
    }
}
