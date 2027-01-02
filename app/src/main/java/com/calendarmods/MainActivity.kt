@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.calendarmods

import android.content.Context
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.core.content.edit
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val onReady = LaunchSplash.install(this)
        setContent { CalendarApp(onReady = onReady) }
    }
}

private class Edition(context: Context) {
    val book = PaperBook(context.assets.open("almanac/2027.json").bufferedReader().use { it.readText() })
    val shop = PrintShop(context.assets)
}

@Composable
internal fun CalendarApp(clock: CalendarClock = SystemCalendarClock, onReady: () -> Unit = {}) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colors = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    val edition by produceState<Edition?>(null, context.applicationContext) {
        value = withContext(Dispatchers.IO) { Edition(context.applicationContext) }
    }
    MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive()) {
        Surface(Modifier.fillMaxSize().semantics { testTagsAsResourceId = true }) {
            val pages = edition
            if (pages == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { LoadingIndicator() }
            } else {
                Reader(pages, clock, onReady)
            }
        }
    }
}

@Composable
private fun Reader(edition: Edition, clock: CalendarClock, onReady: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("calendar", Context.MODE_PRIVATE) }
    var full by rememberSaveable { mutableStateOf(preferences.getBoolean("immersive", false)) }
    var destination by rememberSaveable { mutableStateOf(Destination.Day) }
    var reading by rememberSaveable { mutableStateOf(false) }
    val query = rememberTextFieldState()
    var zoomed by remember { mutableStateOf(false) }
    var reset by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val owner = LocalLifecycleOwner.current
    var today by remember { mutableStateOf(clock.now().toLocalDate()) }
    val book = edition.book
    val pager = rememberPagerState(initialPage = today.pageIndex()) { book.days.size }
    val index = pager.currentPage
    val current = book.days[index]
    val century = destination == Destination.Century
    val immersive = full && !reading
    val window = LocalActivity.current?.window

    fun restoreScale() {
        reset++
        zoomed = false
    }
    fun navigate(to: Destination) {
        restoreScale()
        reading = false
        destination = to
    }
    fun go(page: Int) {
        val adjacent = destination == Destination.Day && kotlin.math.abs(page - index) == 1
        navigate(Destination.Day)
        if (adjacent) scope.launch { pager.animateScrollToPage(page) } else pager.requestScrollToPage(page)
    }

    LaunchedEffect(owner, clock, pager) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            calendarDayEvents(context, clock).collect { event ->
                val follow = today != event.date && pager.settledPage == today.pageIndex() && !pager.isScrollInProgress
                today = event.date
                if (follow && today.pageIndex() != pager.settledPage) {
                    if (destination == Destination.Day) restoreScale()
                    if (event.animate && destination == Destination.Day && !reading) {
                        pager.animateScrollToPage(today.pageIndex())
                    } else {
                        pager.requestScrollToPage(today.pageIndex())
                    }
                }
            }
        }
    }
    LaunchedEffect(full) {
        if (preferences.getBoolean("immersive", false) != full) preferences.edit { putBoolean("immersive", full) }
    }
    DisposableEffect(window, immersive) {
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (immersive) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        onDispose {
            if (immersive) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    BackHandler(reading || zoomed || full || destination != Destination.Day) {
        when {
            reading -> reading = false
            zoomed -> restoreScale()
            full -> full = false
            else -> navigate(Destination.Day)
        }
    }
    if (reading || !destination.paper) LaunchedEffect(Unit) { onReady() }
    ReaderScaffold(
        destination, current, today, immersive, reading, ::navigate, { reading = false },
        { restoreScale(); reading = true }, { go(today.pageIndex()) }, { full = true },
        search = { docked -> CalendarSearchBar(book, query, docked, ::go) },
    ) {
        when {
            reading -> TextReading(current, century)
            destination == Destination.Year -> MonthIndex(book, current, ::go)
            destination == Destination.Find -> FindPages(book, query, ::go)
            century -> PaperView(edition.shop, null, full, true, reset, { zoomed = it },
                { full = !full }, { restoreScale(); reading = true }, onReady)
            else -> HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                userScrollEnabled = !zoomed,
            ) { page ->
                PaperView(edition.shop, book.days[page], full, index == page, reset,
                    { if (page == pager.currentPage) zoomed = it },
                    { full = !full }, { restoreScale(); reading = true }, onReady)
            }
        }
    }
}
