@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.calendarmods

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale

private const val DAY_MILLIS = 86_400_000L

@Composable
internal fun MonthIndex(book: PaperBook, day: Leaf, go: (Int) -> Unit) {
    var shown by rememberSaveable { mutableLongStateOf(day.date.withDayOfMonth(1).toEpochDay() * DAY_MILLIS) }
    val select by rememberUpdatedState(go)
    val picker = remember(day) {
        val calendar = DatePickerState(
            locale = Locale.SIMPLIFIED_CHINESE,
            initialDisplayedMonthMillis = shown,
            initialSelectedDateMillis = day.date.toEpochDay() * DAY_MILLIS,
            yearRange = EDITION..EDITION,
        )
        // Keep the open leaf highlighted. Choosing it again also returns to the reader.
        object : DatePickerState by calendar {
            override var selectedDateMillis: Long?
                get() = calendar.selectedDateMillis
                set(value) {
                    calendar.selectedDateMillis = value
                    if (value != null) select(LocalDate.ofEpochDay(value / DAY_MILLIS).pageIndex())
                }
        }
    }
    val month = LocalDate.ofEpochDay(picker.displayedMonthMillis / DAY_MILLIS).monthValue
    val chips = rememberLazyListState((month - 3).coerceAtLeast(0))
    LaunchedEffect(month) {
        shown = picker.displayedMonthMillis
        if (chips.layoutInfo.visibleItemsInfo.none { it.index == month - 1 }) {
            chips.animateScrollToItem((month - 3).coerceAtLeast(0))
        }
    }
    val calendar: @Composable () -> Unit = {
        LazyRow(
            state = chips,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
        ) {
            items(12) {
                val m = it + 1
                FilterChip(
                    selected = month == m,
                    onClick = { picker.displayedMonthMillis = LocalDate.of(EDITION, m, 1).toEpochDay() * DAY_MILLIS },
                    label = { Text("${m}月") },
                    modifier = Modifier.testTag("month-$m"),
                )
            }
        }
        DatePicker(
            state = picker,
            showModeToggle = false,
            title = null,
            headline = null,
            modifier = Modifier.clip(DatePickerDefaults.shape).testTag("date-picker"),
        )
    }
    val highlights: @Composable () -> Unit = {
        SectionTitle("${month}月插图")
        book.days.filter { it.date.monthValue == month && it.plate }.forEach { item ->
            ResultRow(item, item.caption.ifEmpty { item.lunar }, go)
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        if (maxWidth >= 720.dp) {
            Row(Modifier.widthIn(max = 960.dp).fillMaxSize()) {
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { calendar() }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { highlights() }
            }
        } else {
            Column(Modifier.widthIn(max = 460.dp).fillMaxSize().verticalScroll(rememberScrollState())) {
                calendar()
                highlights()
            }
        }
    }
}

@Composable
internal fun CalendarSearchBar(book: PaperBook, query: TextFieldState, docked: Boolean, go: (Int) -> Unit) {
    val state = rememberSearchBarState()
    val scope = rememberCoroutineScope()
    fun collapse() { scope.launch { state.animateToCollapsed() } }
    val input: @Composable () -> Unit = {
        SearchBarDefaults.InputField(
            textFieldState = query,
            searchBarState = state,
            onSearch = { collapse() },
            modifier = Modifier.fillMaxWidth().semantics { testTagsAsResourceId = true }.testTag("query"),
            placeholder = {
                Text(
                    if (LocalDensity.current.fontScale > 1.2f) "查找日历" else "节日、神诞、宜忌或日期",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = {
                if (state.currentValue == SearchBarValue.Expanded) {
                    ActionIcon(R.drawable.ic_arrow_back, "收起查找", Modifier.testTag("collapse-query"), ::collapse)
                } else Icon(painterResource(R.drawable.ic_search), null)
            },
            trailingIcon = {
                if (query.text.isNotEmpty()) ActionIcon(R.drawable.ic_close, "清除", Modifier.testTag("clear")) {
                    query.setTextAndPlaceCursorAtEnd("")
                }
            },
        )
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        AppBarWithSearch(state, input, Modifier.widthIn(max = 720.dp).fillMaxWidth())
    }
    val expandedResults: @Composable ColumnScope.() -> Unit = {
        FindPages(book, query, go) { collapse() }
    }
    val expanded = Modifier.semantics { testTagsAsResourceId = true }.testTag("expanded-search")
    if (docked) {
        ExpandedDockedSearchBarWithGap(state, input, modifier = expanded, content = expandedResults)
    } else {
        ExpandedFullScreenSearchBar(state, input, modifier = expanded, content = expandedResults)
    }
}

@Composable
internal fun FindPages(book: PaperBook, query: TextFieldState, go: (Int) -> Unit, onFilter: () -> Unit = {}) {
    val q = query.text.toString().trim()
    val results = remember(q, book) { book.days.filter { if (q.isEmpty()) it.plate else it.matches(q) } }
    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        key(q) {
            LazyColumn(Modifier.widthIn(max = 720.dp).fillMaxSize()) {
                item {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf("春节", "清明", "普庵祖师诞", "嫁娶吉日", "开市吉日", "今日大吉", "祈福", "天赦").forEach { label ->
                            FilterChip(
                                selected = q == label,
                                onClick = {
                                    query.setTextAndPlaceCursorAtEnd(if (q == label) "" else label)
                                    onFilter()
                                },
                                label = { Text(label) },
                            )
                        }
                    }
                    val summary = if (q.isEmpty()) "全年插图" else "匹配结果"
                    SectionTitle("$summary · " + results.size + " 页")
                }
                if (results.isEmpty()) {
                    item { ListItem { Text("没有找到相应日页，请缩短关键词再试。") } }
                }
                items(results, key = { it.ordinal }) { item ->
                    val snippet = if (q.isEmpty()) item.caption.ifEmpty { item.lunar } else {
                        item.contents.split('。').firstOrNull { it.contains(q) || it.contains(q.replace('诞', '旦')) }
                            ?: item.lunar
                    }
                    ResultRow(item, snippet, go)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(label: String) {
    Text(
        label,
        Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun ResultRow(item: Leaf, snippet: String, go: (Int) -> Unit) {
    ListItem(
        onClick = { go(item.ordinal - 1) },
        modifier = Modifier.testTag("result-" + item.ordinal),
        supportingContent = { Text(snippet, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        trailingContent = { Icon(painterResource(R.drawable.ic_chevron_right), null) },
    ) { Text("${item.date.monthValue}月${item.number}日　星期" + "日一二三四五六"[item.week]) }
}

@Composable
internal fun TextReading(day: Leaf, century: Boolean) {
    val text = remember(day, century) {
        if (century) centuryReading() else day.contents.split('。').filter(String::isNotBlank).joinToString("\n\n")
    }
    Box(Modifier.fillMaxSize().testTag("text-reading"), contentAlignment = Alignment.TopCenter) {
        SelectionContainer(
            Modifier.widthIn(max = 680.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        ) { Text(text, style = MaterialTheme.typography.bodyLarge) }
    }
}
