package io.github.khaledbahaaeldin.emberbyte.engine.usage

import io.github.khaledbahaaeldin.emberbyte.engine.model.AppSort
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppUsage
import io.github.khaledbahaaeldin.emberbyte.engine.model.NetworkKind
import io.github.khaledbahaaeldin.emberbyte.engine.model.UsageFilter

private class Totals(var mobile: Long = 0L, var wifi: Long = 0L)

object AppAggregator {
    fun aggregate(
        hourlyRows: List<HourlyUsage>,
        meta: Map<Int, AppMeta>,
        filter: UsageFilter = UsageFilter(),
        sort: AppSort = AppSort.BYTES_DESC,
    ): List<AppUsage> {
        val byUid = LinkedHashMap<Int, Totals>()
        for (row in hourlyRows) {
            if (filter.network != null && row.network != filter.network) continue
            if (filter.subscriptionId != null && row.subscriptionId != filter.subscriptionId) continue
            val totals = byUid.getOrPut(row.uid) { Totals() }
            if (row.network == NetworkKind.MOBILE) totals.mobile += row.totalBytes else totals.wifi += row.totalBytes
        }
        // One entry per app: a reinstall or a retired uid leaves the same package under several ids.
        val apps = byUid.entries
            .filter { it.value.mobile + it.value.wifi > 0L }
            .groupBy { meta[it.key]?.packageName ?: "uid:${it.key}" }
            .map { (packageName, entries) ->
                val uid = entries.maxOf { it.key }
                AppUsage(
                    packageName = packageName,
                    label = meta[uid]?.label ?: "UID $uid",
                    uid = uid,
                    mobileBytes = entries.sumOf { it.value.mobile },
                    wifiBytes = entries.sumOf { it.value.wifi },
                    screenTimeMs = null,
                )
            }
        return when (sort) {
            AppSort.BYTES_DESC, AppSort.SCREEN_TIME_DESC -> apps.sortedByDescending { it.totalBytes }
            AppSort.BYTES_ASC -> apps.sortedBy { it.totalBytes }
            AppSort.NAME -> apps.sortedBy { it.label.lowercase() }
        }
    }
}
