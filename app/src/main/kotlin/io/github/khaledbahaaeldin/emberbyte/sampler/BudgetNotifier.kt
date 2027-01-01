package io.github.khaledbahaaeldin.emberbyte.sampler

import io.github.khaledbahaaeldin.emberbyte.ui.design.format.withArabicDigits
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import io.github.khaledbahaaeldin.emberbyte.R
import io.github.khaledbahaaeldin.emberbyte.data.budget.BudgetNotice
import io.github.khaledbahaaeldin.emberbyte.nav.DeepLinks
import io.github.khaledbahaaeldin.emberbyte.ui.design.format.ByteUnits

object BudgetNotifier {
    const val TAG = "budget-alert"

    fun post(context: Context, notice: BudgetNotice, units: ByteUnits) {
        @Suppress("NAME_SHADOWING") val context = context.withArabicDigits()
        NotificationChannels.ensure(context)
        val text = budgetText(notice, units)
        val id = notice.budget.id.toInt()
        val open = PendingIntent.getActivity(
            context,
            id,
            DeepLinks.intent(context, DeepLinks.app(notice.budget.packageName)),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val dataSettings = DataSettingsIntent.resolve(context, notice.budget.packageName)
        val settings = PendingIntent.getActivity(
            context,
            id xor 0x5E77,
            dataSettings.intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, NotificationChannels.ALERTS)
            .setSmallIcon(R.drawable.ic_stat_ember)
            .setContentTitle(text.title.resolve(context.resources))
            .setContentText(text.text.resolve(context.resources))
            .setTicker(text.contentDescription.resolve(context.resources))
            .setAutoCancel(true)
            .setContentIntent(open)
            .addAction(0, context.getString(R.string.notification_action_data_settings), settings)
            .apply { if (dataSettings.appInfoOnly) setSubText(context.getString(R.string.restrict_hint_mobile_data)) }
            .build()
        context.getSystemService(NotificationManager::class.java).notify(TAG, id, notification)
    }
}
