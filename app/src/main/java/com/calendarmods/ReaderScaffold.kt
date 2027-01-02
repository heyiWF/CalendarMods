@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.calendarmods

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.window.core.layout.WindowSizeClass
import kotlinx.coroutines.launch
import java.time.LocalDate

internal enum class Destination(
    val title: String,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int = icon,
) {
    Day("日历", R.drawable.ic_calendar_today, R.drawable.ic_calendar_today_fill1),
    Year("年历", R.drawable.ic_calendar_month, R.drawable.ic_calendar_month_fill1),
    Find("查找", R.drawable.ic_search),
    Century("百岁图", R.drawable.ic_table_chart, R.drawable.ic_table_chart_fill1);

    val paper get() = this == Day || this == Century

    @Composable
    fun Symbol(selected: Boolean) {
        Icon(painterResource(if (selected) selectedIcon else icon), contentDescription = null)
    }
}

@Composable
internal fun ReaderScaffold(
    destination: Destination,
    day: Leaf,
    today: LocalDate,
    immersive: Boolean,
    reading: Boolean,
    navigate: (Destination) -> Unit,
    back: () -> Unit,
    read: () -> Unit,
    jumpToday: () -> Unit,
    expand: () -> Unit,
    search: @Composable (Boolean) -> Unit,
    content: @Composable () -> Unit,
) {
    val info = currentWindowAdaptiveInfoV2()
    val rail = info.windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND) &&
        info.windowSizeClass.isHeightAtLeastBreakpoint(WindowSizeClass.HEIGHT_DP_MEDIUM_LOWER_BOUND) &&
        !info.windowPosture.isTabletop
    val showNavigation = !immersive && !reading
    Row(Modifier.fillMaxSize()) {
        if (showNavigation && rail) ReaderRail(destination, navigate)
        Scaffold(
            modifier = Modifier.weight(1f),
            contentWindowInsets = if (immersive) WindowInsets.displayCutout else ScaffoldDefaults.contentWindowInsets,
            topBar = {
                if (destination == Destination.Find) search(rail)
                else if (!immersive) ReaderTopBar(destination, day, today, reading, back, read, jumpToday, expand)
            },
            bottomBar = {
                if (showNavigation && !rail) {
                    ShortNavigationBar(modifier = Modifier.testTag("bottom-bar")) {
                        Destination.entries.forEach { item ->
                            val selected = item == destination
                            ShortNavigationBarItem(
                                selected = selected,
                                onClick = { navigate(item) },
                                icon = { item.Symbol(selected) },
                                label = { Text(item.title) },
                                iconPosition = if (info.windowSizeClass.isWidthAtLeastBreakpoint(
                                    WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND,
                                )) NavigationItemIconPosition.Start else NavigationItemIconPosition.Top,
                                modifier = Modifier.testTag("nav-" + item.name),
                            )
                        }
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) { content() }
        }
    }
}

@Composable
private fun ReaderRail(destination: Destination, navigate: (Destination) -> Unit) {
    val state = rememberWideNavigationRailState()
    val scope = rememberCoroutineScope()
    val expanded = state.targetValue == WideNavigationRailValue.Expanded
    WideNavigationRail(
        state = state,
        modifier = Modifier.testTag("nav-rail"),
        header = {
            ActionIcon(
                if (expanded) R.drawable.ic_menu_open else R.drawable.ic_menu,
                if (expanded) "收起导航" else "展开导航",
                Modifier.padding(start = 24.dp).testTag("toggle-rail").semantics {
                    stateDescription = if (expanded) "已展开" else "已收起"
                },
            ) { scope.launch { if (expanded) state.collapse() else state.expand() } }
        },
    ) {
        Destination.entries.forEach { item ->
            val selected = item == destination
            WideNavigationRailItem(
                selected = selected,
                onClick = { navigate(item) },
                icon = { item.Symbol(selected) },
                label = { Text(item.title) },
                railExpanded = expanded,
                modifier = Modifier.testTag("nav-" + item.name),
            )
        }
    }
}

@Composable
private fun ReaderTopBar(
    destination: Destination, day: Leaf, today: LocalDate, reading: Boolean,
    back: () -> Unit, read: () -> Unit, jumpToday: () -> Unit, expand: () -> Unit,
) {
    val titles = when (destination) {
        Destination.Day -> {
            val short = "${day.date.monthValue}月${day.number}日"
            val weekday = "日一二三四五六"[day.week]
            listOf("$short　星期$weekday", "$short 周$weekday", short, "${day.date.monthValue}/${day.number}")
        }
        Destination.Year -> listOf("2027 年历", "年历")
        Destination.Find -> listOf("查找")
        Destination.Century -> listOf("丁未年百岁图", "百岁图")
    }
    val actions: @Composable RowScope.() -> Unit = {
        if (!reading) {
            if (destination == Destination.Day || destination == Destination.Year) {
                ActionIcon(R.drawable.ic_today, when {
                    today < firstDate -> "回到年初"
                    today > lastDate -> "回到年末"
                    else -> "今天"
                }, Modifier.testTag("today"), jumpToday)
            }
            if (destination.paper) {
                ActionIcon(R.drawable.ic_text_snippet, "文字阅读", Modifier.testTag("read"), read)
                ActionIcon(R.drawable.ic_fullscreen, "全屏阅读", Modifier.testTag("fullscreen"), expand)
            }
        }
    }
    val heading: @Composable () -> Unit = {
        AppBarLabel(titles, "app-title")
    }
    val up: @Composable () -> Unit = {
        if (reading) ActionIcon(R.drawable.ic_arrow_back, "返回", Modifier.testTag("return"), back)
    }
    if (destination == Destination.Day) {
        TopAppBar(
            title = heading,
            subtitle = {
                val lunar = day.lunar.substringAfter('年')
                AppBarLabel(
                    if (today.year != EDITION) listOf("仅收录 2027 年", "2027 年") else listOf(
                        "2027 年 · " + day.lunar, day.lunar, "农历$lunar", lunar,
                    ),
                    "app-subtitle",
                )
            },
            navigationIcon = up,
            actions = actions,
        )
    } else {
        TopAppBar(title = heading, navigationIcon = up, actions = actions)
    }
}

/** Keep the theme's font size and adapt the wording after the app bar has measured its actions. */
@Composable
private fun AppBarLabel(options: List<String>, tag: String) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current
    BoxWithConstraints {
        val visible = options.firstOrNull {
            measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= constraints.maxWidth
        } ?: options.last()
        Text(
            visible,
            modifier = Modifier.testTag(tag).semantics { contentDescription = options.first() },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun ActionIcon(
    @DrawableRes icon: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        modifier = modifier,
    ) {
        IconButton(onClick) { Icon(painterResource(icon), label) }
    }
}
