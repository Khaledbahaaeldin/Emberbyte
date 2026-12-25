package io.github.khaledbahaaeldin.emberbyte.plans

import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.data.UnitSystem
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.engine.model.FirstCycle
import io.github.khaledbahaaeldin.emberbyte.plans.flow.FirstCycleChoice
import io.github.khaledbahaaeldin.emberbyte.ui.design.model.PlanCardUi
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

enum class CapUnit(val label: String, val power: Int) { MB("MB", 2), GB("GB", 3), TB("TB", 4) }

enum class CycleKind { Monthly, EveryNDays }

enum class RolloverKind { None, Full, Capped }

data class AddOnDraft(
    val id: Long = 0,
    val label: String = "",
    val amountText: String = "",
    val unit: CapUnit = CapUnit.GB,
    val validFrom: LocalDate,
    val validUntil: LocalDate,
)

data class FreeRuleDraft(
    val id: Long = 0,
    val label: String = "",
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val start: LocalTime = LocalTime.MIDNIGHT,
    val end: LocalTime = LocalTime.of(6, 0),
    val packageName: String? = null,
)

data class PlanEditorForm(
    val name: String = "",
    val subscriptionId: Int? = null,
    val capText: String = "",
    val capUnit: CapUnit = CapUnit.GB,
    val cycleKind: CycleKind = CycleKind.Monthly,
    val dayOfMonth: Int = 1,
    val everyDays: Int = 30,
    val anchor: LocalDate = LocalDate.of(2026, 1, 1),
    val renewalTime: LocalTime = LocalTime.MIDNIGHT,
    val rolloverKind: RolloverKind = RolloverKind.None,
    val rolloverCapText: String = "",
    val rolloverCapUnit: CapUnit = CapUnit.GB,
    val addOns: List<AddOnDraft> = emptyList(),
    val freeRules: List<FreeRuleDraft> = emptyList(),
    val alertThresholds: Set<Int> = setOf(80, 100),
    val firstCycle: FirstCycle = FirstCycle.PhoneRecord,
    val firstCycleChoice: FirstCycleChoice = FirstCycleChoice.PhoneRecord,
    val enteredAmount: String = "",
    val enteredUnit: CapUnit = CapUnit.GB,
    val pinned: Boolean = false,
    /** Edited in the Advanced section; also carried from the stored plan so saving never resets it to ALL. */
    val scope: AppScope = AppScope(),
    val countedHours: CountedHours? = null,
)

data class SimOptionUi(val subscriptionId: Int?, val label: UiText)

/** A SIM option whose name is already final text (tests and previews). */
fun SimOptionUi(subscriptionId: Int?, label: String): SimOptionUi = SimOptionUi(subscriptionId, UiText.raw(label))

data class AppChoiceUi(val packageName: String, val label: String)

data class PlanEditorUiState(
    val form: PlanEditorForm = PlanEditorForm(),
    val planId: Long = 0,
    val isNew: Boolean = true,
    val loading: Boolean = true,
    val notFound: Boolean = false,
    val sims: List<SimOptionUi> = emptyList(),
    val availableApps: List<AppChoiceUi> = emptyList(),
    val needsPhonePermission: Boolean = false,
    val errors: Map<String, UiText> = emptyMap(),
    val preview: PlanCardUi? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val unitSystem: UnitSystem = UnitSystem.DECIMAL,
    val whatIf: WhatIfUi? = null,
    val isDirty: Boolean = false,
    val pendingPinReplacement: String? = null,
)

sealed interface PlanEditorEvent {
    data class SetName(val value: String) : PlanEditorEvent
    data class SetSim(val subscriptionId: Int?) : PlanEditorEvent
    data class SetCap(val text: String) : PlanEditorEvent
    data class SetCapUnit(val unit: CapUnit) : PlanEditorEvent
    data class SetWhatIfAmount(val text: String) : PlanEditorEvent
    data class SetWhatIfUnit(val unit: CapUnit) : PlanEditorEvent
    data class SetCycleKind(val kind: CycleKind) : PlanEditorEvent
    data class SetDayOfMonth(val day: Int) : PlanEditorEvent
    data class SetEveryDays(val days: Int) : PlanEditorEvent
    data class SetAnchor(val date: LocalDate) : PlanEditorEvent
    data class SetRenewalTime(val time: LocalTime) : PlanEditorEvent
    data class SetRolloverKind(val kind: RolloverKind) : PlanEditorEvent
    data class SetRolloverCap(val text: String) : PlanEditorEvent
    data class SetRolloverUnit(val unit: CapUnit) : PlanEditorEvent
    data class SetFirstCycleChoice(val choice: FirstCycleChoice) : PlanEditorEvent
    data class SetEnteredAmount(val amount: String) : PlanEditorEvent
    data class SetEnteredUnit(val unit: CapUnit) : PlanEditorEvent
    data object AddAddOn : PlanEditorEvent
    data class UpdateAddOn(val index: Int, val draft: AddOnDraft) : PlanEditorEvent
    data class RemoveAddOn(val index: Int) : PlanEditorEvent
    data object AddFreeRule : PlanEditorEvent
    data class UpdateFreeRule(val index: Int, val draft: FreeRuleDraft) : PlanEditorEvent
    data class RemoveFreeRule(val index: Int) : PlanEditorEvent
    data class ToggleThreshold(val percent: Int) : PlanEditorEvent
    data class SetPinned(val pinned: Boolean) : PlanEditorEvent
    data class SetScopeMode(val mode: io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode) : PlanEditorEvent
    data class ToggleScopePackage(val packageName: String) : PlanEditorEvent
    data class SetCountedHoursEnabled(val enabled: Boolean) : PlanEditorEvent
    data class ToggleCountedDay(val day: DayOfWeek) : PlanEditorEvent
    data class SetCountedStart(val time: LocalTime) : PlanEditorEvent
    data class SetCountedEnd(val time: LocalTime) : PlanEditorEvent
    data object ConfirmPinReplacement : PlanEditorEvent
    data object DismissPinReplacement : PlanEditorEvent
    data object Save : PlanEditorEvent
    data object Delete : PlanEditorEvent
}
