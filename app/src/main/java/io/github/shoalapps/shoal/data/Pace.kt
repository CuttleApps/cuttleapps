package io.github.shoalapps.shoal.data

/** How often an app may be updated without being asked. Some have a new build every hour. */
enum class Pace(val key: String, val label: String, private val rest: Long) {
    NOW("now", "Right away", 0),
    DAILY("daily", "Daily", 24 * HOUR),
    WEEKLY("weekly", "Weekly", 7 * 24 * HOUR);

    /**
     * Whether an app that last changed at [last] should be left as it is for now. The hourly check isn't on the dot,
     * so it may come an hour early; otherwise a daily update would slip later every day. A clock that was set back
     * doesn't hold anything up.
     */
    fun resting(last: Long?, now: Long): Boolean = this != NOW && last != null && now - last in 0 until rest - HOUR

    /** Around when an app that last changed at [last] goes on to its next update. */
    fun next(last: Long): Long = last + rest

    companion object {
        fun of(key: String) = entries.firstOrNull { it.key == key } ?: NOW

        /** When an app last went in, whether by itself or because you asked. */
        fun lastChange(history: List<HistoryEntry>, packageName: String): Long? =
            history.firstOrNull { it.packageName == packageName && it.kind != HistoryEntry.Kind.FAILED }?.time
    }
}

private const val HOUR = 60 * 60 * 1000L
