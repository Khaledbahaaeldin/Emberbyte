package io.github.khaledbahaaeldin.emberbyte.data.plan

import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScope
import io.github.khaledbahaaeldin.emberbyte.engine.model.AppScopeMode
import io.github.khaledbahaaeldin.emberbyte.engine.model.CountedHours
import io.github.khaledbahaaeldin.emberbyte.engine.model.Cycle
import io.github.khaledbahaaeldin.emberbyte.engine.model.Rollover
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import org.json.JSONArray
import org.json.JSONObject

/** JSON shapes of contract section 7; also what the M4 export will write. Throws on anything unreadable. */
internal object PlanJson {
    private val TIME = DateTimeFormatter.ofPattern("HH:mm")

    fun cycleToJson(cycle: Cycle): String {
        val o = JSONObject()
        when (cycle) {
            is Cycle.MonthlyOnDay -> o.put("type", "monthlyOnDay").put("dayOfMonth", cycle.dayOfMonth)
                .put("time", cycle.time.format(TIME)).put("zone", cycle.zone.id)
            is Cycle.EveryNDays -> o.put("type", "everyNDays").put("days", cycle.days).put("anchor", cycle.anchor.toString())
                .put("time", cycle.time.format(TIME)).put("zone", cycle.zone.id)
        }
        return o.toString()
    }

    fun cycleFromJson(json: String): Cycle {
        val o = JSONObject(json)
        val time = LocalTime.parse(o.getString("time"))
        val zone = ZoneId.of(o.getString("zone"))
        return when (val type = o.getString("type")) {
            "monthlyOnDay" -> Cycle.MonthlyOnDay(o.getInt("dayOfMonth"), time, zone)
            "everyNDays" -> Cycle.EveryNDays(o.getInt("days"), LocalDate.parse(o.getString("anchor")), time, zone)
            else -> throw IllegalArgumentException("Unknown cycle type $type")
        }
    }

    /** `{"mode":"ONLY","packages":[...]}`; a plan that counts every app has no scope object at all. */
    fun scopeToJson(scope: AppScope): JSONObject =
        JSONObject().put("mode", scope.mode.name).put("packages", JSONArray(scope.packages.sorted()))

    fun scopeFromJson(o: JSONObject): AppScope {
        val mode = AppScopeMode.valueOf(o.getString("mode"))
        val array = o.optJSONArray("packages") ?: JSONArray()
        // Strict: JSONArray.getString would turn a number into text, which would restore a package nobody chose.
        return AppScope(mode, (0 until array.length()).map { array.get(it) as? String ?: throw IllegalArgumentException("Package names must be strings") }.toSet())
    }

    /** The two stored columns of a scope: the mode and the package list (null when there are none). */
    fun packagesToJson(packages: Set<String>): String? = if (packages.isEmpty()) null else JSONArray(packages.sorted()).toString()

    fun packagesFromJson(json: String?): Set<String> {
        if (json == null) return emptySet()
        val array = JSONArray(json)
        return (0 until array.length()).map { array.getString(it) }.toSet()
    }

    /** `{"days":["MONDAY",...],"start":"05:00","end":"00:00"}`. */
    fun hoursToJson(hours: CountedHours): JSONObject =
        JSONObject().put("days", JSONArray(hours.days.sorted().map { it.name }))
            .put("start", hours.start.format(TIME)).put("end", hours.end.format(TIME))

    fun hoursFromJson(o: JSONObject): CountedHours {
        val days = o.getJSONArray("days")
        return CountedHours(
            (0 until days.length()).map { DayOfWeek.valueOf(days.getString(it)) }.toSet(),
            LocalTime.parse(o.getString("start")),
            LocalTime.parse(o.getString("end")),
        )
    }

    fun rolloverToJson(rollover: Rollover): String = when (rollover) {
        Rollover.None -> JSONObject().put("type", "none")
        Rollover.Full -> JSONObject().put("type", "full")
        is Rollover.Capped -> JSONObject().put("type", "capped").put("maxBytes", rollover.maxBytes)
    }.toString()

    fun rolloverFromJson(json: String): Rollover {
        val o = JSONObject(json)
        return when (val type = o.getString("type")) {
            "none" -> Rollover.None
            "full" -> Rollover.Full
            "capped" -> Rollover.Capped(o.getLong("maxBytes"))
            else -> throw IllegalArgumentException("Unknown rollover type $type")
        }
    }
}
