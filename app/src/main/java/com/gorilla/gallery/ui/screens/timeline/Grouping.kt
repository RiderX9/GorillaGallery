package com.gorilla.gallery.ui.screens.timeline

import android.content.Context
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.data.settings.DateGranularity
import com.gorilla.gallery.ui.components.MediaSection
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Group a date-sorted item list into header sections per the chosen granularity. */
fun groupByDate(
    items: List<MediaItem>,
    granularity: DateGranularity,
    ascending: Boolean = false,
    context: Context? = null,
    todayLabel: String = context?.getString(R.string.date_today) ?: "Today",
    yesterdayLabel: String = context?.getString(R.string.date_yesterday) ?: "Yesterday",
    useDateModified: Boolean = false,
): List<MediaSection> {
    if (items.isEmpty()) return emptyList()
    if (granularity == DateGranularity.ALL) {
        return listOf(MediaSection(key = "all", label = "", items = items))
    }
    val locale = Locale.getDefault()
    val dayFmt = DateTimeFormatter.ofPattern("d MMMM", locale)
    val dayFmtYear = DateTimeFormatter.ofPattern("d MMMM yyyy", locale)
    val monthFmt = DateTimeFormatter.ofPattern("MMMM yyyy", locale)
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now(zone)
    fun timestampOf(item: MediaItem): Long =
        if (useDateModified && item.dateModifiedSec > 0L) item.dateModifiedSec * 1000L else item.dateTakenMs

    return items
        .groupBy { item ->
            val date = Instant.ofEpochMilli(timestampOf(item)).atZone(zone).toLocalDate()
            when (granularity) {
                DateGranularity.DAY -> date.toString()           // yyyy-MM-dd key
                DateGranularity.MONTH -> "${date.year}-${date.monthValue}"
                DateGranularity.YEAR -> date.year.toString()
                DateGranularity.ALL -> "all"
            }
        }
        .map { (key, groupItems) ->
            val date = Instant.ofEpochMilli(timestampOf(groupItems.first())).atZone(zone).toLocalDate()
            val label = when (granularity) {
                DateGranularity.DAY -> when {
                    date == today -> todayLabel
                    date == today.minusDays(1) -> yesterdayLabel
                    date.year == today.year -> date.format(dayFmt)
                    else -> date.format(dayFmtYear)
                }
                DateGranularity.MONTH -> date.format(monthFmt)
                DateGranularity.YEAR -> date.year.toString()
                DateGranularity.ALL -> ""
            }
            MediaSection(key = key, label = label, items = groupItems)
        }
        .let { groups ->
            if (ascending) {
                groups.sortedBy { timestampOf(it.items.first()) }
            } else {
                groups.sortedByDescending { timestampOf(it.items.first()) }
            }
        }
}
