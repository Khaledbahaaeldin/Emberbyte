package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.R
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.khaledbahaaeldin.emberbyte.data.PermissionRepository
import io.github.khaledbahaaeldin.emberbyte.data.PlanRepository
import io.github.khaledbahaaeldin.emberbyte.data.SettingsRepository
import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.data.UsageRepository
import io.github.khaledbahaaeldin.emberbyte.data.alert.AlertRepository
import io.github.khaledbahaaeldin.emberbyte.data.source.SimInfoSource
import io.github.khaledbahaaeldin.emberbyte.data.util.SystemZoneClock
import io.github.khaledbahaaeldin.emberbyte.engine.plan.CycleCalculator
import io.github.khaledbahaaeldin.emberbyte.engine.model.AddOn
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.engine.model.AlertRule
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.DateRange
import io.github.khaledbahaaeldin.emberbyte.engine.model.EmberbyteError
import io.github.khaledbahaaeldin.emberbyte.engine.model.FirstCycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.FreeRule
import io.github.khaledbahaaeldin.emberbyte.engine.model.Outcome
import io.github.khaledbahaaeldin.emberbyte.engine.model.Plan
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import io.github.khaledbahaaeldin.emberbyte.home.toByteUnits
import io.github.khaledbahaaeldin.emberbyte.plans.flow.FirstCycleChoice
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class PlanEditorViewModel(
    private val planId: Long,
    private val plans: PlanRepository,
    private val alerts: AlertRepository,
    private val settings: SettingsRepository,
    private val permissions: PermissionRepository,
    private val sims: SimInfoSource,
    private val clock: Clock = SystemZoneClock(),
    private val locale: Locale = Locale.getDefault(),
    private val previewDebounceMillis: Long = 300L,
    private val savedStateHandle: SavedStateHandle,
    private val widgetRefresh: suspend () -> Unit = {},
    private val usage: UsageRepository? = null,
    private val labelOf: (String) -> String = { it },
    private val session: PlansSessionCoordinator = PlansSessionCoordinator(),
) : ViewModel() {
    private val hasRestored = savedStateHandle.get<String>(KEY_FORM)?.let { PlanEditorFormJson.decode(it) } != null
    private var isRestoredDirty = hasRestored
    private var loadedForm: PlanEditorForm? = null

    private val _state = MutableStateFlow(
        PlanEditorUiState(
            planId = planId,
            isNew = planId == 0L,
            form = savedStateHandle.get<String>(KEY_FORM)?.let { PlanEditorFormJson.decode(it) }
                ?: PlanEditorForm(anchor = LocalDate.now(clock)),
            isDirty = hasRestored,
        ),
    )
    val uiState: StateFlow<PlanEditorUiState> = _state.asStateFlow()

    private var zone: ZoneId = clock.zone

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch { permissions.observe().collect { refreshSims(it.phoneState) } }
        if (usage != null) {
            viewModelScope.launch {
                val now = clock.instant()
                val range = DateRange(now.minus(Duration.ofDays(30)), now)
                usage.observeApps(range).collect { appList ->
                    val choices = appList
                        .filter { !it.packageName.startsWith("uid:") }
                        .map { app ->
                            val resolved = labelOf(app.packageName).ifBlank { app.label }.ifBlank { app.packageName }
                            AppChoiceUi(app.packageName, resolved)
                        }
                        .distinctBy { it.packageName }
                        .sortedBy { it.label.lowercase(locale) }
                    _state.update { it.copy(availableApps = choices) }
                }
            }
        }
        viewModelScope.launch {
            _state.map { it.form to it.unitSystem }.distinctUntilChanged().debounce(previewDebounceMillis)
                .collectLatest { (form, system) -> _state.update { it.copy(preview = preview(form, system)) } }
        }
        if (planId != 0L) {
            viewModelScope.launch {
                _state.map { Triple(it.whatIf?.amountText, it.whatIf?.unit, it.unitSystem) }
                    .distinctUntilChanged()
                    .debounce(previewDebounceMillis)
                    .collectLatest { (amountText, unit, unitSystem) ->
                        if (amountText == null || unit == null) return@collectLatest
                        recomputeWhatIf(amountText, unit, unitSystem)
                    }
            }
        }
    }

    private suspend fun load() {
        val system = settings.observe().first().unitSystem
        _state.update { it.copy(unitSystem = system) }
        if (planId == 0L) {
            if (!hasRestored) {
                loadedForm = _state.value.form
                _state.update { it.copy(loading = false, isDirty = false) }
            } else {
                _state.update { it.copy(loading = false, isDirty = true) }
            }
            return
        }
        val allPlans = plans.observePlans().first()
        val plan = allPlans.firstOrNull { it.id == planId }
        if (plan == null) {
            _state.update { it.copy(loading = false, notFound = true) }
            return
        }
        val (capText, capUnit) = textAndUnitOf(plan.capBytes, system)
        val cycleFields = when (val c = plan.cycle) {
            is Cycle.MonthlyOnDay -> {
                zone = c.zone
                CycleFields(CycleKind.Monthly, c.dayOfMonth, 30, LocalDate.now(clock), c.time)
            }
            is Cycle.EveryNDays -> {
                zone = c.zone
                CycleFields(CycleKind.EveryNDays, 1, c.days, c.anchor, c.time)
            }
        }
        val (rolloverKind, rCapText, rCapUnit) = when (val r = plan.rollover) {
            Rollover.None -> Triple(RolloverKind.None, "", CapUnit.GB)
            Rollover.Full -> Triple(RolloverKind.Full, "", CapUnit.GB)
            is Rollover.Capped -> {
                val (t, u) = textAndUnitOf(r.maxBytes, system)
                Triple(RolloverKind.Capped, t, u)
            }
        }
        val addOns = plans.observeAddOns(planId).first()
        val addOnDrafts = addOns.map { a ->
            val (aText, aUnit) = textAndUnitOf(a.bytes, system)
            val fromDate = a.validFrom.atZone(zone).toLocalDate()
            val untilDate = a.validUntil.minusMillis(1).atZone(zone).toLocalDate()
            AddOnDraft(id = a.id, label = a.label, amountText = aText, unit = aUnit, validFrom = fromDate, validUntil = untilDate)
        }
        val freeRules = plans.observeFreeRules(planId).first()
        val freeRuleDrafts = freeRules.map { f ->
            FreeRuleDraft(id = f.id, label = f.label, days = f.days, start = f.start, end = f.end, packageName = f.packageName)
        }
        val alertRules = alerts.observeRules(planId).first()
        val thresholds = alertRules.map { it.thresholdPercent }.toSet()

        val currentForecast = plans.observeForecast(planId).first()
        val remainingBytes = plans.observePlanState(planId).first()?.remainingBytes ?: 0L
        val currentText = if (currentForecast != null) {
            whatIfSentence(currentForecast, remainingBytes, clock.instant(), zone, locale)
        } else {
            UiText.res(R.string.plans_whatif_not_enough_data)
        }
        val initialWhatIf = WhatIfUi(
            amountText = "",
            unit = CapUnit.MB,
            currentText = currentText,
            whatIfText = null,
            error = null,
        )

        val hasRestored = savedStateHandle.get<String>(KEY_FORM)?.let { PlanEditorFormJson.decode(it) } != null
        if (!hasRestored) {
            val (fcChoice, enteredAmt, enteredU) = when (val fc = plan.firstCycle) {
                is FirstCycle.PhoneRecord -> Triple(FirstCycleChoice.PhoneRecord, "", CapUnit.GB)
                is FirstCycle.Entered -> {
                    val (t, u) = textAndUnitOf(fc.usedBytes, system)
                    Triple(FirstCycleChoice.Entered, t, u)
                }
                is FirstCycle.StartsNextCycle -> Triple(FirstCycleChoice.StartNextCycle, "", CapUnit.GB)
            }
            val form = PlanEditorForm(
                name = plan.name,
                subscriptionId = plan.subscriptionId,
                capText = capText,
                capUnit = capUnit,
                cycleKind = cycleFields.kind,
                dayOfMonth = cycleFields.dayOfMonth,
                everyDays = cycleFields.everyDays,
                anchor = cycleFields.anchor,
                renewalTime = cycleFields.renewalTime,
                rolloverKind = rolloverKind,
                rolloverCapText = rCapText,
                rolloverCapUnit = rCapUnit,
                addOns = addOnDrafts,
                freeRules = freeRuleDrafts,
                alertThresholds = thresholds,
                firstCycle = plan.firstCycle,
                firstCycleChoice = fcChoice,
                enteredAmount = enteredAmt,
                enteredUnit = enteredU,
                pinned = plan.pinned,
                scope = plan.scope,
                countedHours = plan.countedHours,
            )
            loadedForm = form
            _state.update { it.copy(form = form, loading = false, whatIf = initialWhatIf, isDirty = false) }
        } else {
            _state.update { it.copy(loading = false, whatIf = initialWhatIf, isDirty = true) }
        }
    }

    private fun refreshSims(phoneState: Boolean) {
        val active = sims.activeSims().sortedBy { it.slotIndex }
        val defaultId = sims.defaultDataSubscriptionId()
        val options = mutableListOf(SimOptionUi(null, UiText.res(R.string.plans_sim_none)))
        if (defaultId >= 0 && active.none { it.subscriptionId == defaultId }) {
            options.add(SimOptionUi(defaultId, UiText.res(R.string.plans_sim_default)))
        }
        active.forEach { sim ->
            options.add(SimOptionUi(sim.subscriptionId, UiText.res(R.string.plans_sim_numbered, sim.slotIndex + 1, sim.displayName)))
        }
        val needsPermission = !phoneState && active.isEmpty()
        _state.update { it.copy(sims = options, needsPhonePermission = needsPermission) }
    }

    private suspend fun preview(form: PlanEditorForm, system: UnitSystem): PlanCardUi? {
        val result = form.toDomain(_state.value.planId, zone, system, archived = false)
        if (result !is FormResult.Ok) return null
        val previewOutcome = plans.previewState(result.plan, result.addOns, result.freeRules)
        if (previewOutcome !is Outcome.Success) return null
        val preview = previewOutcome.value
        val units = system.toByteUnits()
        return planCardUi(
            state = preview.state,
            forecast = preview.forecast,
            addOns = result.addOns,
            simLabel = null,
            units = units,
            now = clock.instant(),
            zone = zone,
            locale = locale,
        )
    }

    private fun updateForm(transform: (PlanEditorForm) -> PlanEditorForm) {
        _state.update { current ->
            val nextForm = transform(current.form)
            savedStateHandle[KEY_FORM] = PlanEditorFormJson.encode(nextForm)
            val dirty = if (isRestoredDirty) true else (loadedForm == null || nextForm != loadedForm)
            current.copy(form = nextForm, errors = emptyMap(), isDirty = dirty)
        }
    }

    fun onEvent(event: PlanEditorEvent) {
        when (event) {
            is PlanEditorEvent.SetScopeMode -> updateForm {
                // "All apps" forgets the list so a stale choice can never narrow the plan later.
                it.copy(scope = AppScope(event.mode, if (event.mode == AppScopeMode.ALL) emptySet() else it.scope.packages))
            }
            is PlanEditorEvent.ToggleScopePackage -> updateForm {
                val packages = it.scope.packages
                it.copy(scope = it.scope.copy(packages = if (event.packageName in packages) packages - event.packageName else packages + event.packageName))
            }
            is PlanEditorEvent.SetCountedHoursEnabled -> updateForm {
                it.copy(countedHours = if (event.enabled) it.countedHours ?: DEFAULT_COUNTED_HOURS else null)
            }
            is PlanEditorEvent.ToggleCountedDay -> updateForm { form ->
                form.copy(countedHours = form.countedHours?.let { h ->
                    h.copy(days = if (event.day in h.days) h.days - event.day else h.days + event.day)
                })
            }
            is PlanEditorEvent.SetCountedStart -> updateForm { form -> form.copy(countedHours = form.countedHours?.copy(start = event.time)) }
            is PlanEditorEvent.SetCountedEnd -> updateForm { form -> form.copy(countedHours = form.countedHours?.copy(end = event.time)) }
            is PlanEditorEvent.SetName -> updateForm { it.copy(name = event.value) }
            is PlanEditorEvent.SetSim -> updateForm { it.copy(subscriptionId = event.subscriptionId) }
            is PlanEditorEvent.SetCap -> updateForm { it.copy(capText = event.text) }
            is PlanEditorEvent.SetCapUnit -> updateForm { it.copy(capUnit = event.unit) }
            is PlanEditorEvent.SetWhatIfAmount -> {
                _state.update { s ->
                    s.copy(whatIf = s.whatIf?.copy(amountText = event.text))
                }
            }
            is PlanEditorEvent.SetWhatIfUnit -> {
                _state.update { s ->
                    s.copy(whatIf = s.whatIf?.copy(unit = event.unit))
                }
            }
            is PlanEditorEvent.SetCycleKind -> updateForm { it.copy(cycleKind = event.kind) }
            is PlanEditorEvent.SetDayOfMonth -> updateForm { it.copy(dayOfMonth = event.day) }
            is PlanEditorEvent.SetEveryDays -> updateForm { it.copy(everyDays = event.days) }
            is PlanEditorEvent.SetAnchor -> updateForm { it.copy(anchor = event.date) }
            is PlanEditorEvent.SetRenewalTime -> updateForm { it.copy(renewalTime = event.time) }
            is PlanEditorEvent.SetRolloverKind -> updateForm { it.copy(rolloverKind = event.kind) }
            is PlanEditorEvent.SetRolloverCap -> updateForm { it.copy(rolloverCapText = event.text) }
            is PlanEditorEvent.SetRolloverUnit -> updateForm { it.copy(rolloverCapUnit = event.unit) }
            PlanEditorEvent.AddAddOn -> {
                val today = LocalDate.now(clock)
                updateForm { it.copy(addOns = it.addOns + AddOnDraft(validFrom = today, validUntil = today.plusDays(30))) }
            }
            is PlanEditorEvent.UpdateAddOn -> {
                updateForm {
                    val list = it.addOns.toMutableList()
                    if (event.index in list.indices) {
                        list[event.index] = event.draft
                    }
                    it.copy(addOns = list)
                }
            }
            is PlanEditorEvent.RemoveAddOn -> {
                updateForm {
                    val list = it.addOns.toMutableList()
                    if (event.index in list.indices) {
                        list.removeAt(event.index)
                    }
                    it.copy(addOns = list)
                }
            }
            PlanEditorEvent.AddFreeRule -> {
                updateForm { it.copy(freeRules = it.freeRules + FreeRuleDraft()) }
            }
            is PlanEditorEvent.UpdateFreeRule -> {
                updateForm {
                    val list = it.freeRules.toMutableList()
                    if (event.index in list.indices) {
                        list[event.index] = event.draft
                    }
                    it.copy(freeRules = list)
                }
            }
            is PlanEditorEvent.RemoveFreeRule -> {
                updateForm {
                    val list = it.freeRules.toMutableList()
                    if (event.index in list.indices) {
                        list.removeAt(event.index)
                    }
                    it.copy(freeRules = list)
                }
            }
            is PlanEditorEvent.ToggleThreshold -> {
                updateForm {
                    val current = it.alertThresholds
                    val next = if (event.percent in current) current - event.percent else current + event.percent
                    it.copy(alertThresholds = next)
                }
            }
            is PlanEditorEvent.SetFirstCycleChoice -> {
                val cycle = when (_state.value.form.cycleKind) {
                    CycleKind.Monthly -> Cycle.MonthlyOnDay(_state.value.form.dayOfMonth, _state.value.form.renewalTime, zone)
                    CycleKind.EveryNDays -> Cycle.EveryNDays(_state.value.form.everyDays, _state.value.form.anchor, _state.value.form.renewalTime, zone)
                }
                val now = clock.instant()
                val window = CycleCalculator.windowAt(cycle, now)
                val newFirstCycle = when (event.choice) {
                    FirstCycleChoice.PhoneRecord -> FirstCycle.PhoneRecord
                    FirstCycleChoice.Entered -> {
                        val bytes = bytesOf(_state.value.form.enteredAmount, _state.value.form.enteredUnit, _state.value.unitSystem) ?: 0L
                        FirstCycle.Entered(usedBytes = bytes, enteredAt = now, cycleStart = window.start)
                    }
                    FirstCycleChoice.StartNextCycle -> FirstCycle.StartsNextCycle(startsAt = window.end)
                }
                updateForm {
                    val newEnteredAmount = if (event.choice == FirstCycleChoice.PhoneRecord) "" else it.enteredAmount
                    it.copy(
                        firstCycleChoice = event.choice,
                        firstCycle = newFirstCycle,
                        enteredAmount = newEnteredAmount,
                    )
                }
            }
            is PlanEditorEvent.SetEnteredAmount -> {
                val cycle = when (_state.value.form.cycleKind) {
                    CycleKind.Monthly -> Cycle.MonthlyOnDay(_state.value.form.dayOfMonth, _state.value.form.renewalTime, zone)
                    CycleKind.EveryNDays -> Cycle.EveryNDays(_state.value.form.everyDays, _state.value.form.anchor, _state.value.form.renewalTime, zone)
                }
                val now = clock.instant()
                val window = CycleCalculator.windowAt(cycle, now)
                val bytes = bytesOf(event.amount, _state.value.form.enteredUnit, _state.value.unitSystem) ?: 0L
                val fc = if (_state.value.form.firstCycleChoice == FirstCycleChoice.Entered) {
                    FirstCycle.Entered(usedBytes = bytes, enteredAt = now, cycleStart = window.start)
                } else {
                    _state.value.form.firstCycle
                }
                updateForm {
                    it.copy(
                        enteredAmount = event.amount,
                        firstCycle = fc,
                    )
                }
            }
            is PlanEditorEvent.SetEnteredUnit -> {
                val cycle = when (_state.value.form.cycleKind) {
                    CycleKind.Monthly -> Cycle.MonthlyOnDay(_state.value.form.dayOfMonth, _state.value.form.renewalTime, zone)
                    CycleKind.EveryNDays -> Cycle.EveryNDays(_state.value.form.everyDays, _state.value.form.anchor, _state.value.form.renewalTime, zone)
                }
                val now = clock.instant()
                val window = CycleCalculator.windowAt(cycle, now)
                val bytes = bytesOf(_state.value.form.enteredAmount, event.unit, _state.value.unitSystem) ?: 0L
                val fc = if (_state.value.form.firstCycleChoice == FirstCycleChoice.Entered) {
                    FirstCycle.Entered(usedBytes = bytes, enteredAt = now, cycleStart = window.start)
                } else {
                    _state.value.form.firstCycle
                }
                updateForm {
                    it.copy(
                        enteredUnit = event.unit,
                        firstCycle = fc,
                    )
                }
            }
            is PlanEditorEvent.SetPinned -> {
                if (!event.pinned) {
                    _state.update { it.copy(pendingPinReplacement = null) }
                    updateForm { it.copy(pinned = false) }
                } else {
                    viewModelScope.launch {
                        val otherPinned = plans.observePlans().first()
                            .firstOrNull { it.pinned && it.id != _state.value.planId }
                        if (otherPinned != null) {
                            _state.update { it.copy(pendingPinReplacement = otherPinned.name) }
                        } else {
                            _state.update { it.copy(pendingPinReplacement = null) }
                            updateForm { it.copy(pinned = true) }
                        }
                    }
                }
            }
            PlanEditorEvent.ConfirmPinReplacement -> {
                _state.update { it.copy(pendingPinReplacement = null) }
                updateForm { it.copy(pinned = true) }
            }
            PlanEditorEvent.DismissPinReplacement -> {
                _state.update { it.copy(pendingPinReplacement = null) }
            }
            PlanEditorEvent.Save -> {
                viewModelScope.launch { save() }
            }
            PlanEditorEvent.Delete -> {
                viewModelScope.launch { delete() }
            }
        }
    }

    private suspend fun save() {
        if (_state.value.saving) return
        val currentPlanId = _state.value.planId
        val domainResult = _state.value.form.toDomain(currentPlanId, zone, _state.value.unitSystem, archived = false)
        if (domainResult is FormResult.Errors) {
            val form = _state.value.form
            val system = _state.value.unitSystem
            val lenientCap = bytesOf(form.capText, form.capUnit, system) ?: 1L
            val lenientCycle = when (form.cycleKind) {
                CycleKind.Monthly -> Cycle.MonthlyOnDay(form.dayOfMonth, form.renewalTime, zone)
                CycleKind.EveryNDays -> Cycle.EveryNDays(form.everyDays, form.anchor, form.renewalTime, zone)
            }
            val lenientRollover: Rollover = when (form.rolloverKind) {
                RolloverKind.None -> Rollover.None
                RolloverKind.Full -> Rollover.Full
                RolloverKind.Capped -> bytesOf(form.rolloverCapText, form.rolloverCapUnit, system)?.let { Rollover.Capped(it) } ?: Rollover.None
            }
            val lenientPlan = Plan(currentPlanId, form.name, form.subscriptionId, lenientCap, lenientCycle, lenientRollover, archived = false, scope = form.scope, countedHours = form.countedHours)
            val lenientAddOns = form.addOns.map { d ->
                val bytes = bytesOf(d.amountText, d.unit, system) ?: 1L
                AddOn(d.id, currentPlanId, d.label, bytes, d.validFrom.atStartOfDay(zone).toInstant(), d.validUntil.plusDays(1).atStartOfDay(zone).toInstant())
            }
            val lenientFreeRules = form.freeRules.map {
                FreeRule(it.id, currentPlanId, it.label, it.days, it.start, it.end, it.packageName?.trim()?.ifEmpty { null })
            }
            val draftErrors = plans.validateDraft(lenientPlan, lenientAddOns, lenientFreeRules)
            val mergedErrors = LinkedHashMap(draftErrors.mapValues { validationMessage(it.value) })
            mergedErrors.putAll(domainResult.errors)
            _state.update { it.copy(errors = mergedErrors) }
            return
        }
        val ok = domainResult as FormResult.Ok

        // Validate the entire draft first before writing anything.
        val draftErrors = plans.validateDraft(ok.plan, ok.addOns, ok.freeRules)
        if (draftErrors.isNotEmpty()) {
            _state.update { it.copy(errors = draftErrors.mapValues { validationMessage(it.value) }) }
            return
        }

        _state.update { it.copy(saving = true) }

        when (val res = plans.savePlan(ok.plan, ok.addOns, ok.freeRules, _state.value.form.alertThresholds)) {
            is Outcome.Success -> {
                if (ok.plan.pinned) {
                    plans.setPinned(res.value, true)
                }
                savedStateHandle.remove<String>(KEY_FORM)
                isRestoredDirty = false
                loadedForm = _state.value.form
                _state.update { it.copy(planId = res.value, isNew = false, saved = true, saving = false, isDirty = false) }
                widgetRefresh()
            }
            is Outcome.Failure -> {
                val err = when (val e = res.error) {
                    is EmberbyteError.Invalid -> mapOf(e.field to validationMessage(e.reason))
                    else -> mapOf("form" to UiText.res(R.string.plans_editor_save_failed))
                }
                _state.update { it.copy(errors = err, saving = false) }
            }
        }
    }

    private suspend fun delete() {
        val currentPlanId = _state.value.planId
        if (currentPlanId == 0L) return
        when (val res = plans.deletePlan(currentPlanId)) {
            is Outcome.Success -> {
                session.setPendingDelete(res.value)
                savedStateHandle.remove<String>(KEY_FORM)
                isRestoredDirty = false
                loadedForm = _state.value.form
                _state.update { it.copy(saved = true, isDirty = false) }
                widgetRefresh()
            }
            is Outcome.Failure -> _state.update { it.copy(errors = mapOf("form" to UiText.res(R.string.plans_editor_delete_failed))) }
        }
    }

    private suspend fun recomputeWhatIf(amountText: String, unit: CapUnit, system: UnitSystem) {
        val currentForecast = plans.observeForecast(planId).first()
        val remainingBytes = plans.observePlanState(planId).first()?.remainingBytes ?: 0L
        val currentText = if (currentForecast != null) {
            whatIfSentence(currentForecast, remainingBytes, clock.instant(), zone, locale)
        } else {
            UiText.res(R.string.plans_whatif_not_enough_data)
        }

        if (amountText.isBlank()) {
            _state.update { s ->
                s.copy(
                    whatIf = s.whatIf?.copy(
                        currentText = currentText,
                        whatIfText = null,
                        error = null,
                    ),
                )
            }
            return
        }

        val bytes = bytesOf(amountText, unit, system)
        if (bytes == null) {
            _state.update { s ->
                s.copy(
                    whatIf = s.whatIf?.copy(
                        currentText = currentText,
                        whatIfText = null,
                        error = UiText.res(R.string.plans_editor_error_number),
                    ),
                )
            }
            return
        }

        val outcome = plans.whatIf(planId, bytes, clock.instant())
        val sentence = if (outcome is Outcome.Success) {
            whatIfSentence(outcome.value, remainingBytes, clock.instant(), zone, locale)
        } else {
            null
        }

        _state.update { s ->
            s.copy(
                whatIf = s.whatIf?.copy(
                    currentText = currentText,
                    whatIfText = sentence,
                    error = null,
                ),
            )
        }
    }

    private data class CycleFields(
        val kind: CycleKind,
        val dayOfMonth: Int,
        val everyDays: Int,
        val anchor: LocalDate,
        val renewalTime: LocalTime,
    )

    private companion object {
        /** What switching counted hours on starts with: every day, 05:00 to midnight. */
        val DEFAULT_COUNTED_HOURS = CountedHours(java.time.DayOfWeek.entries.toSet(), java.time.LocalTime.of(5, 0), java.time.LocalTime.MIDNIGHT)

        const val KEY_FORM = "form"
    }
}
