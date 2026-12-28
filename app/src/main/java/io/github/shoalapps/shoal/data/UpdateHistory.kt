package io.github.shoalapps.shoal.data

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One install, update or failure, kept on the phone for the update history. */
@Serializable
data class HistoryEntry(
    val time: Long,
    val packageName: String,
    val name: String,
    val kind: Kind,
    /** The build installed before, if there was one. */
    val fromBuild: Int? = null,
    /** The build installed afterwards, or the one that failed to go in. */
    val toBuild: Int? = null,
    /** Why it failed. */
    val message: String? = null,
    /** Started by the daily check rather than by you. */
    val background: Boolean = false,
    /** How much was downloaded for it, if that's known. */
    val bytes: Long? = null,
    /** How the download compared with the one on GitHub. */
    val checksum: Checksum.Result? = null,
) {
    enum class Kind { INSTALLED, UPDATED, FAILED }
}

/** An install that has started but not yet finished, kept so its result can still be recorded if Cuttle Apps restarts. */
@Serializable
data class Attempt(val fromBuild: Int?, val toBuild: Int?, val started: Long, val background: Boolean = false, val bytes: Long? = null, val checksum: Checksum.Result? = null)

/** How many installs and updates went in on a day, and what they were to download. */
data class UpdateDay(val day: LocalDate, val count: Int, val bytes: Long)

object UpdateHistory {
    /** The history keeps this many entries, newest first. */
    const val LIMIT = 200

    /** How long an unfinished install is remembered before it's recorded as not finishing. */
    const val ATTEMPT_EXPIRY_MILLIS = 24 * 60 * 60 * 1000L

    /** Later than this, the same build going in again is an app that was uninstalled and put back. */
    const val REPEAT_MILLIS = 10 * 60 * 1000L

    fun add(entries: List<HistoryEntry>, entry: HistoryEntry, limit: Int = LIMIT): List<HistoryEntry> =
        if (isRepeat(entries, entry)) entries else (listOf(entry) + entries).take(limit)

    /**
     * Whether this success was already recorded: Cuttle Apps can notice a finished install when it
     * starts again, and Android can then report the same install a moment later.
     */
    fun isRepeat(entries: List<HistoryEntry>, entry: HistoryEntry): Boolean {
        if (entry.kind == HistoryEntry.Kind.FAILED) return false
        val last = entries.firstOrNull { it.packageName == entry.packageName } ?: return false
        return last.kind != HistoryEntry.Kind.FAILED && last.toBuild == entry.toBuild && entry.time - last.time < REPEAT_MILLIS
    }

    /** The entry for an install that went in. Installing over an existing build counts as an update. */
    fun success(app: ShoalApp, attempt: Attempt?, installedBuild: Int?, now: Long) = HistoryEntry(
        time = now,
        packageName = app.packageName,
        name = app.name,
        kind = if (attempt?.fromBuild != null) HistoryEntry.Kind.UPDATED else HistoryEntry.Kind.INSTALLED,
        fromBuild = attempt?.fromBuild,
        toBuild = installedBuild ?: attempt?.toBuild,
        background = attempt?.background ?: false,
        bytes = attempt?.bytes,
        checksum = attempt?.checksum,
    )

    fun failure(app: ShoalApp, attempt: Attempt?, message: String, now: Long) = HistoryEntry(
        time = now,
        packageName = app.packageName,
        name = app.name,
        kind = HistoryEntry.Kind.FAILED,
        fromBuild = attempt?.fromBuild,
        toBuild = attempt?.toBuild,
        message = message,
        background = attempt?.background ?: false,
    )

    /** The seven days up to [now], oldest first, with what went in on each. */
    fun week(entries: List<HistoryEntry>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<UpdateDay> {
        fun dayOf(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalDate()
        val went = entries.filter { it.kind != HistoryEntry.Kind.FAILED }.groupBy { dayOf(it.time) }
        return (6L downTo 0L).map { ago ->
            val day = dayOf(now).minusDays(ago)
            UpdateDay(day, went[day].orEmpty().size, went[day].orEmpty().sumOf { it.bytes ?: 0 })
        }
    }

    /**
     * What was updated by itself after [since], newest first: one entry for each app, from the build it
     * had then to the one it has now.
     */
    fun away(entries: List<HistoryEntry>, since: Long): List<HistoryEntry> = entries
        .filter { it.time > since && it.background && it.kind == HistoryEntry.Kind.UPDATED }
        .groupBy { it.packageName }.values
        .map { updates -> updates.maxBy { it.time }.copy(fromBuild = updates.minBy { it.time }.fromBuild) }
        .sortedByDescending { it.time }

    /**
     * What to do with an unfinished install when Cuttle Apps starts again, for example after Cuttle Apps
     * updated itself and Android restarted it: record it as installed once the new build is on
     * the phone, give up on it after a day, and otherwise keep waiting.
     */
    fun settle(app: ShoalApp, attempt: Attempt, installedBuild: Int?, now: Long): HistoryEntry? = when {
        installedBuild != null && attempt.toBuild != null && installedBuild >= attempt.toBuild -> success(app, attempt, installedBuild, now)
        now - attempt.started > ATTEMPT_EXPIRY_MILLIS -> failure(app, attempt, "The install didn't finish", now)
        else -> null
    }
}
