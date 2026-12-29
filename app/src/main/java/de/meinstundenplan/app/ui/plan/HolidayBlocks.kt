package de.meinstundenplan.app.ui.plan

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.meinstundenplan.app.data.holidays.SchoolHoliday
import java.time.LocalDate

internal data class HolidaySpan(val names: List<String>, val dayCount: Int)

/** Group adjacent days with the same holiday labels, keeping gaps as empty spans. */
internal fun holidaySpans(dates: List<LocalDate>, holidays: List<SchoolHoliday>): List<HolidaySpan> {
    val result = mutableListOf<HolidaySpan>()
    dates.forEach { date ->
        val names = holidays.filter { it.contains(date) }.map { it.name }.distinct().sorted()
        if (result.isNotEmpty() && result.last().names == names) {
            result[result.lastIndex] = result.last().copy(dayCount = result.last().dayCount + 1)
        } else result += HolidaySpan(names, 1)
    }
    return result
}

@Composable
internal fun HolidayBlocks(days: List<WeekDayResult>, holidays: List<SchoolHoliday>, timeWidth: Dp, dayWidth: Dp) {
    val spans = holidaySpans(days.map { it.date }, holidays)
    if (spans.none { it.names.isNotEmpty() }) return
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(timeWidth))
        spans.forEach { span ->
            val width = dayWidth * span.dayCount
            if (span.names.isEmpty()) {
                Spacer(Modifier.width(width))
            } else {
                Card(
                    modifier = Modifier.width(width).heightIn(min = 100.dp).padding(2.dp).fillMaxHeight(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Box(Modifier.fillMaxSize().heightIn(min = 96.dp).padding(6.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = span.names.joinToString("\n"), textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            maxLines = 4, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
