package io.github.khaledbahaaeldin.emberbyte.settings

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.localDigits
import io.github.khaledbahaaeldin.emberbyte.plans.validationMessage
import io.github.khaledbahaaeldin.emberbyte.ui.design.text.UiText
import io.github.khaledbahaaeldin.emberbyte.R
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.khaledbahaaeldin.emberbyte.data.SettingsRepository
import io.github.khaledbahaaeldin.emberbyte.data.backup.BackupService
import io.github.khaledbahaaeldin.emberbyte.data.backup.RestoreSummary
import io.github.khaledbahaaeldin.emberbyte.data.export.ExportService
import io.github.khaledbahaaeldin.emberbyte.data.store.UsageRetention
import io.github.khaledbahaaeldin.emberbyte.data.util.SystemZoneClock
import io.github.khaledbahaaeldin.emberbyte.engine.model.DateRange
import io.github.khaledbahaaeldin.emberbyte.engine.model.EmberbyteError
import io.github.khaledbahaaeldin.emberbyte.engine.model.Outcome
import java.text.NumberFormat
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ExportRange { LAST_7_DAYS, LAST_30_DAYS, LAST_90_DAYS, ALL }

data class DataUiState(
    val busy: Boolean = false,
    val message: UiText? = null,
    val isError: Boolean = false,
)

class DataViewModel(
    val export: ExportService,
    val backup: BackupService,
    val opener: StreamOpener,
    val clock: Clock = SystemZoneClock(),
    private val workContext: CoroutineContext = Dispatchers.Default,
    private val settings: SettingsRepository? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DataUiState())
    val uiState: StateFlow<DataUiState> = _uiState.asStateFlow()

    private var heldPassphrase: CharArray? = null

    private fun tryStart(): Boolean {
        var started = false
        _uiState.update { current ->
            if (current.busy) {
                started = false
                current
            } else {
                started = true
                current.copy(busy = true, message = null, isError = false)
            }
        }
        return started
    }

    fun holdPassphrase(passphrase: CharArray) {
        heldPassphrase?.fill('\u0000')
        heldPassphrase = passphrase
    }

    fun takeHeldPassphrase(): CharArray? {
        val held = heldPassphrase
        heldPassphrase = null
        return held
    }

    fun discardHeldPassphrase() {
        heldPassphrase?.fill('\u0000')
        heldPassphrase = null
    }

    public override fun onCleared() {
        heldPassphrase?.fill('\u0000')
        heldPassphrase = null
    }

    fun exportCsv(range: ExportRange, uri: Uri) {
        if (!tryStart()) return
        viewModelScope.launch(workContext) {
            val zone = clock.zone
            val now = clock.instant()
            val today = now.atZone(zone).toLocalDate()
            val dateRange = when (range) {
                ExportRange.LAST_7_DAYS -> DateRange(
                    from = today.minusDays(7).atStartOfDay(zone).toInstant(),
                    to = now.plusSeconds(3600),
                )
                ExportRange.LAST_30_DAYS -> DateRange(
                    from = today.minusDays(30).atStartOfDay(zone).toInstant(),
                    to = now.plusSeconds(3600),
                )
                ExportRange.LAST_90_DAYS -> DateRange(
                    from = today.minusDays(90).atStartOfDay(zone).toInstant(),
                    to = now.plusSeconds(3600),
                )
                ExportRange.ALL -> DateRange(
                    from = clock.instant().minus(UsageRetention.HOURLY).truncatedTo(ChronoUnit.DAYS),
                    to = now.plusSeconds(7200),
                )
            }

            try {
                val stream = opener.output(uri)
                stream.use { out ->
                    when (val outcome = export.exportCsv(dateRange, out)) {
                        is Outcome.Success -> {
                            _uiState.update { it.copy(busy = false, message = UiText.res(R.string.data_msg_exported), isError = false) }
                        }
                        is Outcome.Failure -> {
                            _uiState.update { it.copy(busy = false, message = mapExportError(outcome.error), isError = true) }
                        }
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(busy = false) }
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(busy = false, message = UiText.res(R.string.data_msg_open_failed), isError = true) }
            }
        }
    }

    fun exportJson(uri: Uri) {
        if (!tryStart()) return
        viewModelScope.launch(workContext) {
            try {
                val stream = opener.output(uri)
                stream.use { out ->
                    when (val outcome = export.exportJson(out)) {
                        is Outcome.Success -> {
                            _uiState.update { it.copy(busy = false, message = UiText.res(R.string.data_msg_exported_json), isError = false) }
                        }
                        is Outcome.Failure -> {
                            _uiState.update { it.copy(busy = false, message = mapExportError(outcome.error), isError = true) }
                        }
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(busy = false) }
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(busy = false, message = UiText.res(R.string.data_msg_open_failed), isError = true) }
            }
        }
    }

    fun createBackup(uri: Uri, passphrase: CharArray) {
        if (!tryStart()) {
            passphrase.fill('\u0000')
            return
        }
        viewModelScope.launch(workContext) {
            try {
                val stream = opener.output(uri)
                stream.use { out ->
                    when (val outcome = backup.createBackup(out, passphrase)) {
                        is Outcome.Success -> {
                            settings?.update { it.copy(lastBackupAt = clock.instant()) }
                            _uiState.update { it.copy(busy = false, message = UiText.res(R.string.data_msg_backup_saved), isError = false) }
                        }
                        is Outcome.Failure -> {
                            val msg = when (val err = outcome.error) {
                                is EmberbyteError.Invalid -> validationMessage(err.reason)
                                is EmberbyteError.Storage ->
                                    storageMessage(err.cause, R.string.data_msg_backup_failed, R.string.data_msg_backup_failed_cause)
                                is EmberbyteError.Unexpected -> UiText.res(R.string.data_msg_backup_failed_cause, err.cause)
                                else -> UiText.res(R.string.data_msg_backup_failed)
                            }
                            _uiState.update { it.copy(busy = false, message = msg, isError = true) }
                        }
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(busy = false) }
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(busy = false, message = UiText.res(R.string.data_msg_open_failed), isError = true) }
            } finally {
                passphrase.fill('\u0000')
            }
        }
    }

    fun restoreBackup(uri: Uri, passphrase: CharArray) {
        if (!tryStart()) {
            passphrase.fill('\u0000')
            return
        }
        viewModelScope.launch(workContext) {
            try {
                val stream = opener.input(uri)
                stream.use { input ->
                    when (val outcome = backup.restoreBackup(input, passphrase)) {
                        is Outcome.Success -> {
                            val summary = outcome.value
                            _uiState.update {
                                it.copy(
                                    busy = false,
                                    message = formatRestoreSummary(summary),
                                    isError = false,
                                )
                            }
                        }
                        is Outcome.Failure -> {
                            val msg = when (val err = outcome.error) {
                                is EmberbyteError.Invalid -> when (err.field) {
                                    "passphrase" -> UiText.res(R.string.data_msg_wrong_passphrase)
                                    else -> validationMessage(err.reason)
                                }
                                is EmberbyteError.Storage ->
                                    storageMessage(err.cause, R.string.data_msg_restore_failed, R.string.data_msg_restore_failed_cause)
                                is EmberbyteError.Unexpected -> UiText.res(R.string.data_msg_restore_failed_cause, err.cause)
                                else -> UiText.res(R.string.data_msg_restore_failed)
                            }
                            _uiState.update { it.copy(busy = false, message = msg, isError = true) }
                        }
                    }
                }
            } catch (e: CancellationException) {
                _uiState.update { it.copy(busy = false) }
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(busy = false, message = UiText.res(R.string.data_msg_open_failed), isError = true) }
            } finally {
                passphrase.fill('\u0000')
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(message = null, isError = false) }
    }

    fun showMessage(message: UiText, isError: Boolean = false) {
        _uiState.update { it.copy(message = message, isError = isError) }
    }

    private fun mapExportError(error: EmberbyteError): UiText = when (error) {
        is EmberbyteError.Storage -> storageMessage(error.cause, R.string.data_msg_export_failed, R.string.data_msg_export_failed_cause)
        is EmberbyteError.Unexpected -> UiText.res(R.string.data_msg_export_failed_cause, error.cause)
        is EmberbyteError.Invalid -> validationMessage(error.reason)
        else -> UiText.res(R.string.data_msg_export_failed)
    }

    private fun formatRestoreSummary(summary: RestoreSummary): UiText {
        val nf = NumberFormat.getIntegerInstance(Locale.ENGLISH)
        val plansPart = UiText.plural(R.plurals.data_restored_plans, summary.plans, localDigits(nf.format(summary.plans)))
        val budgetsPart = UiText.plural(R.plurals.data_restored_budgets, summary.budgets, localDigits(nf.format(summary.budgets)))
        val usagePart = UiText.plural(R.plurals.data_restored_usage_rows, summary.usageRows, localDigits(nf.format(summary.usageRows)))
        return if (summary.skippedUsageRows > 0) {
            UiText.res(R.string.data_restored_summary_skipped, plansPart, budgetsPart, usagePart, localDigits(nf.format(summary.skippedUsageRows)))
        } else {
            UiText.res(R.string.data_restored_summary, plansPart, budgetsPart, usagePart)
        }
    }
}

// Backup and restore errors that already start with these words arrive fully worded from the data layer.
/** A storage failure with no detail of its own gets the plain message. */
private fun storageMessage(cause: String, plain: Int, withCause: Int): UiText =
    if (cause.isBlank()) UiText.res(plain) else UiText.res(withCause, cause)
