package com.watchdog.app.setup

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.watchdog.app.WatchdogApp
import com.watchdog.app.data.AppRule
import com.watchdog.app.data.Profile
import com.watchdog.app.data.RuleChange
import com.watchdog.app.rules.AppMode
import com.watchdog.app.rules.ChangeKind
import com.watchdog.app.rules.Edit
import com.watchdog.app.rules.Strictness
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Loading : Screen
    data class Setup(val step: Int) : Screen
    /** Today's stats. */
    data object Home : Screen
    data object Settings : Screen
    data object EditPermissions : Screen
    data object EditApps : Screen
    data object EditNotifications : Screen
    data class Pending(val ids: List<Long>) : Screen
}

/** Navigation plus the editable draft shared by the setup and edit screens. */
class RulesViewModel(app: Application) : AndroidViewModel(app) {

    private val watchdog = app as WatchdogApp
    private val repo = watchdog.rules
    private val catalog = AppCatalog(app)

    var screen by mutableStateOf<Screen>(Screen.Loading)
        private set

    /** Where to land once setup is known to be done (stats or settings, from the launcher). */
    private var destination: Screen = Screen.Home

    // Draft
    var goal by mutableStateOf("")
    val apps = mutableStateListOf<AppInfo>()
    val modes = mutableStateMapOf<String, AppMode>()
    val realtime = mutableStateMapOf<String, Boolean>()
    val batchTimes = mutableStateListOf<Int>()
    var showAllApps by mutableStateOf(false)

    val profile: StateFlow<Profile?> = repo.profile.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val appRules: StateFlow<List<AppRule>> = repo.appRules.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val pending: StateFlow<List<RuleChange>> = repo.pending.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    init {
        viewModelScope.launch {
            val p = repo.profile.first()
            if (p?.setupDoneAt == null) {
                loadDefaults()
                screen = Screen.Setup(1)
            } else {
                if (destination == Screen.Settings) ensureAppsLoaded()
                screen = destination
            }
        }
    }

    /** Called by the launcher's two buttons. Ignored during setup. */
    fun show(target: Screen) {
        destination = target
        if (screen !is Screen.Loading && screen !is Screen.Setup) {
            if (target == Screen.Settings) ensureAppsLoaded()
            screen = target
        }
    }

    fun labelOf(pkg: String): String = apps.firstOrNull { it.packageName == pkg }?.label ?: pkg

    /** Apps shown before "Show all apps": Direct ones first, then the most used. */
    fun visibleApps(): List<AppInfo> = if (showAllApps) apps else apps.take(INITIAL_APPS)

    private suspend fun loadApps(): List<AppInfo> = withContext(Dispatchers.Default) {
        val all = catalog.launchable()
        val since = System.currentTimeMillis() - 14L * 24 * 60 * 60 * 1000
        val counts = watchdog.database.rulesDao().resumeCounts(since).associate { it.packageName to it.opens }
        val direct = catalog.defaultDirect()
        all.sortedWith(
            compareByDescending<AppInfo> { it.packageName in direct }
                .thenByDescending { counts[it.packageName] ?: 0 }
                .thenBy { it.label.lowercase() },
        )
    }

    private suspend fun loadDefaults() {
        watchdog.ingestor.ingest() // usage ranking, if access was already granted
        val list = loadApps()
        val direct = catalog.defaultDirect()
        apps.clear(); apps += list
        modes.clear(); realtime.clear()
        list.forEach {
            val d = it.packageName in direct
            modes[it.packageName] = if (d) AppMode.DIRECT else AppMode.NORMAL
            realtime[it.packageName] = d
        }
        batchTimes.clear(); batchTimes += DEFAULT_BATCH_TIMES
    }

    private suspend fun loadCurrent() {
        val list = loadApps()
        val rules = watchdog.database.rulesDao().appRulesNow().associateBy { it.packageName }
        val p = repo.profile.first()!!
        apps.clear(); apps += list.sortedByDescending { rules[it.packageName]?.mode == AppMode.DIRECT.name }
        modes.clear(); realtime.clear()
        list.forEach {
            val r = rules[it.packageName]
            modes[it.packageName] = r?.let { AppMode.valueOf(it.mode) } ?: AppMode.NORMAL
            realtime[it.packageName] = r?.realtime ?: false
        }
        goal = p.goal
        batchTimes.clear(); batchTimes += Strictness.decodeTimes(p.batchTimes)
    }

    // Navigation

    fun next() {
        val s = screen as? Screen.Setup ?: return
        if (s.step < SETUP_STEPS) {
            showAllApps = false
            screen = Screen.Setup(s.step + 1)
        } else {
            viewModelScope.launch {
                repo.completeSetup(
                    goal = goal.trim(),
                    rules = apps.map { AppRule(it.packageName, modes.getValue(it.packageName).name, realtime.getValue(it.packageName)) },
                    batchTimes = batchTimes.toList(),
                )
                screen = Screen.Home
            }
        }
    }

    /** @return false when there is nowhere to go back to. */
    fun back(): Boolean = when (val s = screen) {
        is Screen.Setup -> if (s.step > 1) { screen = Screen.Setup(s.step - 1); true } else false
        Screen.EditApps, Screen.EditNotifications, Screen.EditPermissions, is Screen.Pending -> { screen = Screen.Settings; true }
        else -> false
    }

    fun edit(target: Screen) {
        viewModelScope.launch {
            loadCurrent()
            showAllApps = false
            screen = target
        }
    }

    fun openPending(ids: List<Long>) { screen = Screen.Pending(ids) }

    fun editPermissions() { screen = Screen.EditPermissions }

    /** Saves the edit screens' draft as change requests. */
    fun save() {
        val edits = buildList {
            when (screen) {
                Screen.EditApps -> apps.forEach { add(Edit(ChangeKind.APP_MODE, it.packageName, modes.getValue(it.packageName).name)) }
                Screen.EditNotifications -> {
                    apps.forEach { add(Edit(ChangeKind.REALTIME, it.packageName, realtime.getValue(it.packageName).toString())) }
                    add(Edit(ChangeKind.BATCH_TIMES, newValue = Strictness.encodeTimes(batchTimes)))
                }
                else -> Unit
            }
        }
        viewModelScope.launch {
            val ids = repo.request(edits)
            screen = if (ids.isEmpty()) Screen.Settings else Screen.Pending(ids)
        }
    }

    fun cancelPending(ids: List<Long>) {
        viewModelScope.launch { repo.cancel(ids); screen = Screen.Settings }
    }

    fun applyPending(ids: List<Long>) {
        viewModelScope.launch { ids.forEach { repo.confirm(it) }; screen = Screen.Settings }
    }

    fun toggleBatchTime(minutes: Int) {
        if (minutes in batchTimes) batchTimes.remove(minutes) else { batchTimes += minutes; batchTimes.sort() }
    }

    fun ensureAppsLoaded() {
        if (apps.isEmpty()) viewModelScope.launch { apps += loadApps() }
    }

    companion object {
        const val INITIAL_APPS = 6
        const val SETUP_STEPS = 4
        val DEFAULT_BATCH_TIMES = listOf(12 * 60, 18 * 60, 21 * 60)
        val GOAL_SUGGESTIONS = listOf(
            "Fewer automatic checks",
            "Less scrolling at night",
            "Focus while studying",
            "Be present with people",
        )
    }
}
