package io.github.khaledbahaaeldin.emberbyte

import android.content.Context
import android.content.res.Configuration
import android.text.format.DateFormat
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.khaledbahaaeldin.emberbyte.data.AndroidPermissionRepository
import io.github.khaledbahaaeldin.emberbyte.data.AppPreferences
import io.github.khaledbahaaeldin.emberbyte.data.BudgetRepository
import io.github.khaledbahaaeldin.emberbyte.data.OnboardingRepository
import io.github.khaledbahaaeldin.emberbyte.data.PermissionRepository
import io.github.khaledbahaaeldin.emberbyte.data.PlanRepository
import io.github.khaledbahaaeldin.emberbyte.data.RoomUsageRepository
import io.github.khaledbahaaeldin.emberbyte.data.Settings
import io.github.khaledbahaaeldin.emberbyte.data.SettingsRepository
import io.github.khaledbahaaeldin.emberbyte.data.SpikeRepository
import io.github.khaledbahaaeldin.emberbyte.data.UsageRepository
import io.github.khaledbahaaeldin.emberbyte.data.alert.AlertEvaluator
import io.github.khaledbahaaeldin.emberbyte.data.alert.AlertRepository
import io.github.khaledbahaaeldin.emberbyte.data.alert.RoomAlertRepository
import io.github.khaledbahaaeldin.emberbyte.data.budget.BudgetEvaluator
import io.github.khaledbahaaeldin.emberbyte.data.budget.BudgetStores
import io.github.khaledbahaaeldin.emberbyte.data.budget.RoomBudgetRepository
import io.github.khaledbahaaeldin.emberbyte.data.plan.PlanStores
import io.github.khaledbahaaeldin.emberbyte.data.plan.RoomPlanRepository
import io.github.khaledbahaaeldin.emberbyte.data.backup.BackupService
import io.github.khaledbahaaeldin.emberbyte.data.backup.DefaultBackupService
import io.github.khaledbahaaeldin.emberbyte.data.backup.PackageResolver
import io.github.khaledbahaaeldin.emberbyte.data.backup.RestoreStore
import io.github.khaledbahaaeldin.emberbyte.data.backup.RoomRestoreStore
import io.github.khaledbahaaeldin.emberbyte.data.db.EmberbyteDatabases
import io.github.khaledbahaaeldin.emberbyte.data.export.ExportService
import io.github.khaledbahaaeldin.emberbyte.data.export.StreamingExportService
import io.github.khaledbahaaeldin.emberbyte.data.spike.RoomSpikeRepository
import io.github.khaledbahaaeldin.emberbyte.data.spike.SpikeEvaluator
import io.github.khaledbahaaeldin.emberbyte.data.spike.SpikeStores
import io.github.khaledbahaaeldin.emberbyte.data.android.PackageManagerPackageResolver
import io.github.khaledbahaaeldin.emberbyte.data.android.AndroidSimInfoSource
import io.github.khaledbahaaeldin.emberbyte.data.android.AppOpsUsageAccess
import io.github.khaledbahaaeldin.emberbyte.data.source.SimInfoSource
import io.github.khaledbahaaeldin.emberbyte.data.android.ConnectivityNetworkKindSource
import io.github.khaledbahaaeldin.emberbyte.data.android.NetworkStatsManagerSource
import io.github.khaledbahaaeldin.emberbyte.data.android.PackageManagerAppInfoSource
import io.github.khaledbahaaeldin.emberbyte.data.android.TelephonySubscriptionSource
import io.github.khaledbahaaeldin.emberbyte.data.android.TrafficStatsCounterSource
import io.github.khaledbahaaeldin.emberbyte.data.sampler.HourlyCatchUp
import io.github.khaledbahaaeldin.emberbyte.data.sampler.SamplerEngine
import io.github.khaledbahaaeldin.emberbyte.data.store.UsageStore
import io.github.khaledbahaaeldin.emberbyte.data.store.UsageStores
import io.github.khaledbahaaeldin.emberbyte.data.util.DayClock
import io.github.khaledbahaaeldin.emberbyte.data.util.SystemZoneClock
import io.github.khaledbahaaeldin.emberbyte.ui.design.theme.EmberbyteThemeSpec
import io.github.khaledbahaaeldin.emberbyte.appicons.AppIconProvider
import io.github.khaledbahaaeldin.emberbyte.apps.AppDetailViewModel
import io.github.khaledbahaaeldin.emberbyte.apps.AppsViewModel
import io.github.khaledbahaaeldin.emberbyte.history.HistoryViewModel
import io.github.khaledbahaaeldin.emberbyte.home.HomeViewModel
import io.github.khaledbahaaeldin.emberbyte.onboarding.OnboardingViewModel
import io.github.khaledbahaaeldin.emberbyte.plans.PlanEditorViewModel
import io.github.khaledbahaaeldin.emberbyte.plans.PlansViewModel
import io.github.khaledbahaaeldin.emberbyte.settings.AppearanceViewModel
import io.github.khaledbahaaeldin.emberbyte.settings.DataViewModel
import io.github.khaledbahaaeldin.emberbyte.settings.SettingsViewModel
import io.github.khaledbahaaeldin.emberbyte.settings.StreamOpener
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Hand-written dependency graph (no DI framework). One instance per process, owned by [EmberbyteApplication].
 * Production wiring only: the `Fake*` classes in `:core:data` are for tests and previews.
 */
class AppGraph(context: Context, val clock: Clock = AppClock) {
    private val appContext = context.applicationContext
    private val preferences = AppPreferences.create(appContext)
    private val store: UsageStore = UsageStores.create(appContext)

    val settings: SettingsRepository = preferences.settings
    val onboarding: OnboardingRepository = preferences.onboarding
    val whatsNewPrefs: io.github.khaledbahaaeldin.emberbyte.data.WhatsNewPrefsRepository = preferences.whatsNew
    val archivedPlansRestore = preferences.archivedPlansRestore
    val plansSession = io.github.khaledbahaaeldin.emberbyte.plans.PlansSessionCoordinator()
    val permissions: PermissionRepository = AndroidPermissionRepository(appContext)
    val simInfo: SimInfoSource = AndroidSimInfoSource(appContext)
    internal val planStore = PlanStores.create(appContext)
    val plans: PlanRepository = RoomPlanRepository(planStore, store, clock)
    val alerts: AlertRepository = RoomAlertRepository(planStore)
    val alertEvaluator = AlertEvaluator(plans, planStore)

    val budgetStore = BudgetStores.create(appContext)
    val spikeStore = SpikeStores.create(appContext)
    private val budgetsImpl = RoomBudgetRepository(budgetStore, planStore, store, clock)
    val budgets: BudgetRepository = budgetsImpl
    val spikes: SpikeRepository = RoomSpikeRepository(spikeStore)
    val budgetEvaluator = BudgetEvaluator({ budgetsImpl.currentPeriodStatuses() }, budgetStore)
    val spikeEvaluator = SpikeEvaluator(store, spikeStore, clock)

    val exportService: ExportService = StreamingExportService(store, planStore, budgetStore, clock)
    val restoreStore: RestoreStore = RoomRestoreStore(EmberbyteDatabases.get(appContext))
    val packageResolver: PackageResolver = PackageManagerPackageResolver(appContext)
    val backupService: BackupService = DefaultBackupService(exportService, restoreStore, packageResolver)
    val appIcons: AppIconProvider = AppIconProvider(appContext)

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        appScope.launch {
            io.github.khaledbahaaeldin.emberbyte.plans.runArchivedPlansRestoreOnce(
                plans = plans,
                restoreRepo = archivedPlansRestore,
                coordinator = plansSession,
            )
        }
    }

    /** Hot cache of the onboarding flag. `null` only until the first read; collecting it never restarts the underlying flow. */
    val onboardingCompleted: StateFlow<Boolean?> =
        onboarding.observeCompleted().stateIn(appScope, SharingStarted.Eagerly, null)

    /** Hot cache of the settings. `null` only until the first read; collecting it never restarts the underlying flow. */
    val settingsState: StateFlow<Settings?> =
        settings.observe().map<Settings, Settings?> { it }.stateIn(appScope, SharingStarted.Eagerly, null)

    /** Hot cache of the theme spec derived from settings. `null` only until the first settings read. */
    val themeSpec: StateFlow<EmberbyteThemeSpec?> =
        settingsState.map { s ->
            s?.let {
                val systemDark = (appContext.resources.configuration.uiMode and
                    Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                themeSpecOf(it, systemDark)
            }
        }.stateIn(appScope, SharingStarted.Eagerly, null)

    val sampler = SamplerEngine(
        counters = TrafficStatsCounterSource(appContext, clock),
        network = ConnectivityNetworkKindSource(appContext),
        subscription = TelephonySubscriptionSource(),
        store = store,
    )
    val catchUp = HourlyCatchUp(
        source = NetworkStatsManagerSource(appContext),
        store = store,
        appInfo = PackageManagerAppInfoSource(appContext),
        access = AppOpsUsageAccess(appContext),
        clock = clock,
    )
    val usage: UsageRepository = RoomUsageRepository(store, sampler.liveSpeed, DayClock(clock), clock) { catchUp.run() }

    /** Deletes rows older than the retention windows (cheap; called from the service loop). */
    suspend fun prune() = store.prune(clock.instant())

    fun appLabel(packageName: String): String {
        if (packageName.startsWith("uid:")) return packageName
        return try {
            val pm = appContext.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    fun homeViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            HomeViewModel(
                usage = usage,
                plans = plans,
                settings = settings,
                permissions = permissions,
                clock = clock,
                is24Hour = { DateFormat.is24HourFormat(appContext) },
            )
        }
    }

    fun appsViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer { AppsViewModel(usage, settings, permissions, spikes = spikes, labelOf = ::appLabel, budgets = budgets) }
    }

    fun appDetailViewModelFactory(packageName: String): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            AppDetailViewModel(
                packageName = packageName,
                usage = usage,
                settings = settings,
                budgets = budgets,
                spikes = spikes,
                plans = plans,
                is24Hour = { DateFormat.is24HourFormat(appContext) },
                clock = clock,
            )
        }
    }

    fun historyViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer { HistoryViewModel(usage, settings, permissions, plans = plans) }
    }

    fun settingsViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val db = io.github.khaledbahaaeldin.emberbyte.data.db.EmberbyteDatabases.get(appContext)
            SettingsViewModel(
                settings = settings,
                usage = usage,
                batteryUnrestricted = {
                    val pm = appContext.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager
                    pm?.isIgnoringBatteryOptimizations(appContext.packageName) ?: true
                },
                usageAccess = {
                    val appOps = appContext.getSystemService(Context.APP_OPS_SERVICE) as? android.app.AppOpsManager
                    val mode = if (appOps != null) {
                        @Suppress("DEPRECATION")
                        appOps.checkOpNoThrow(
                            android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                            android.os.Process.myUid(),
                            appContext.packageName,
                        )
                    } else {
                        android.app.AppOpsManager.MODE_ALLOWED
                    }
                    mode == android.app.AppOpsManager.MODE_ALLOWED
                },
                storageStats = io.github.khaledbahaaeldin.emberbyte.data.StorageStats.create(appContext, db),
                clock = clock,
            )
        }
    }

    fun appearanceViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            AppearanceViewModel(
                settings = settings,
                isSystemDark = {
                    val mode = appContext.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
                    mode == android.content.res.Configuration.UI_MODE_NIGHT_YES
                },
            )
        }
    }

    fun dataViewModelFactory(opener: StreamOpener): ViewModelProvider.Factory = viewModelFactory {
        initializer { DataViewModel(exportService, backupService, opener, clock, settings = settings) }
    }

    fun onboardingViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer { OnboardingViewModel(onboarding, permissions, plans) }
    }

    fun plansViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer { PlansViewModel(plans, settings, simInfo, clock, session = plansSession, labelOf = ::appLabel) }
    }

    fun planEditorViewModelFactory(planId: Long): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            PlanEditorViewModel(
                planId = planId,
                plans = plans,
                alerts = alerts,
                settings = settings,
                permissions = permissions,
                sims = simInfo,
                clock = clock,
                savedStateHandle = createSavedStateHandle(),
                usage = usage,
                labelOf = ::appLabel,
                session = plansSession,
            )
        }
    }

    fun planFlowViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            io.github.khaledbahaaeldin.emberbyte.plans.flow.PlanFlowViewModel(
                plans = plans,
                settings = settings,
                sims = simInfo,
                clock = clock,
            )
        }
    }

    fun whatsNewViewModelFactory(): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val code = runCatching {
                appContext.packageManager.getPackageInfo(appContext.packageName, 0).longVersionCode.toInt()
            }.getOrDefault(0)
            io.github.khaledbahaaeldin.emberbyte.whatsnew.WhatsNewViewModel(
                repository = io.github.khaledbahaaeldin.emberbyte.whatsnew.AssetWhatsNewRepository(
                    context = appContext,
                    prefs = whatsNewPrefs,
                ),
                currentVersionCode = code,
            )
        }
    }
}
