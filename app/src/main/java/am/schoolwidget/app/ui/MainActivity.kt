@file:OptIn(ExperimentalMaterial3Api::class)

package am.schoolwidget.app.ui

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.core.view.WindowCompat
import am.schoolwidget.app.L
import am.schoolwidget.app.data.AppData
import am.schoolwidget.app.data.Store
import am.schoolwidget.app.notify.Notifications
import am.schoolwidget.app.widget.Widgets
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { Root() }
    }

    override fun onStart() {
        super.onStart()
        val app = applicationContext
        kotlinx.coroutines.MainScope().launch {
            Widgets.refresh(app)
            Notifications.reschedule(app)
        }
    }

    @Composable
    private fun Root() {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val data by remember { Store.flow(context) }.collectAsState<AppData, AppData?>(initial = null)
        val current = data ?: return
        val change: Change = { f -> scope.launch { Store.update(context, f) } }
        val l = L(current.settings)

        var now by remember { mutableStateOf(LocalDateTime.now()) }
        LaunchedEffect(Unit) {
            while (true) {
                now = LocalDateTime.now()
                delay(1000)
            }
        }

        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            scope.launch { Notifications.reschedule(context) }
        }
        LaunchedEffect(Unit) {
            if (Build.VERSION.SDK_INT >= 33 && current.settings.notifications) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        var tab by rememberSaveable { mutableIntStateOf(0) }
        BackHandler(tab != 0) { tab = if (tab == 5) 4 else 0 }

        val tabs = listOf(
            l.t("Сегодня", "Today") to Icons.Default.Home,
            l.t("Уроки", "Lessons") to Icons.Default.Schedule,
            l.t("Календарь", "Calendar") to Icons.Default.CalendarMonth,
            l.t("Домашка", "Tasks") to Icons.Default.Book,
            l.t("Ещё", "More") to Icons.Default.Settings
        )

        AppTheme(current.settings) {
            val light = MaterialTheme.colorScheme.background.red > 0.5f
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = light
                WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = light
            }
            Backdrop(current.settings) {
                Scaffold(
                    containerColor = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                    topBar = {
                        TopAppBar(
                            title = { Text(if (tab == 5) l.t("Статистика", "Statistics") else if (tab == 0) "SchoolWidget" else tabs[tab].first) },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                        )
                    },
                    bottomBar = {
                        NavigationBar {
                            tabs.forEachIndexed { i, (name, icon) ->
                                NavigationBarItem(
                                    selected = tab == i || (i == 4 && tab == 5),
                                    onClick = { tab = i },
                                    icon = { Icon(icon, name) },
                                    label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                ) { padding ->
                    Box(Modifier.padding(padding)) {
                        AnimatedContent(
                            targetState = tab,
                            transitionSpec = { (fadeIn() + slideInVertically { it / 16 }) togetherWith fadeOut() },
                            label = "tabs"
                        ) { page ->
                            when (page) {
                                0 -> TodayScreen(current, now, change) { tab = it }
                                1 -> ScheduleScreen(current, now.toLocalDate(), change)
                                2 -> CalendarScreen(current, now.toLocalDate(), change)
                                3 -> HomeworkScreen(current, now.toLocalDate(), change)
                                4 -> SettingsScreen(current, change) { tab = 5 }
                                else -> StatsScreen(current, now.toLocalDate())
                            }
                        }
                    }
                }
            }
        }
    }
}
