package io.github.shoalapps.shoal.data

/** Some time without updates that go in by themselves, or news of them: [days] long, and over at [until]. */
data class Break(val until: Long, val days: Int) {
    /** A clock that was set back doesn't make it any longer than was chosen. */
    fun isOn(now: Long): Boolean = until - now in 1..days * DAY

    companion object {
        val NONE = Break(0, 0)

        /** The lengths to choose from, in days. */
        val LENGTHS = listOf(3, 7, 14)

        fun of(days: Int, now: Long) = if (days > 0) Break(now + days * DAY, days) else NONE
    }
}

private const val DAY = 24 * 60 * 60 * 1000L
