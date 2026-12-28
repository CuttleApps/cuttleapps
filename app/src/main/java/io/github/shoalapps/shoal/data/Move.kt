package io.github.shoalapps.shoal.data

import android.content.Context
import io.github.shoalapps.shoal.DataMover
import java.time.Instant

/**
 * Moving from the old names to the Cuttle ones. To Android the renamed apps are still the same
 * apps, so an update turns Angelfish into CuttleTube with everything it keeps in place. Only the
 * Tintloom versions before those were apps of their own.
 */
object Move {
    enum class Stage { WAITING, MOVING, MOVED }

    /** An app's first build under its Cuttle name, and when that came out. */
    private class First(val build: Int, published: String) { val published: Long = Instant.parse(published).toEpochMilli() }

    private val first = mapOf(
        Catalog.video to First(103, "2026-12-24T23:49:00Z"),
        Catalog.social to First(97, "2026-12-24T23:50:00Z"),
        Catalog.reminders to First(42, "2026-12-25T00:02:00Z"),
        Catalog.manager to First(47, "2026-12-24T23:40:00Z"),
    )

    /** Whether the [installed] build still has the old name. */
    fun isOld(app: ShoalApp, installed: Int?): Boolean = installed != null && installed < (first[app]?.build ?: 0)

    /**
     * Where an app is on the way to its new name, or null if it never had the old one here. It only
     * counts as moved while [installedAt] shows it's still the copy that had the old name: one
     * installed afresh, which has nothing in it yet, has a later time than the [oldCopy].
     */
    fun stage(app: ShoalApp, installed: Int?, installedAt: Long?, oldCopy: Long?, busy: Boolean): Stage? = when {
        installed == null -> null
        isOld(app, installed) -> if (busy) Stage.MOVING else Stage.WAITING
        installedAt == null -> null
        installedAt < (first[app]?.published ?: 0) || installedAt == oldCopy -> Stage.MOVED
        else -> null
    }

    /** When Android first installed this copy of an app. Updates leave it as it is. */
    fun installedAt(context: Context, app: ShoalApp): Long? =
        runCatching { context.packageManager.getPackageInfo(app.packageName, 0).firstInstallTime }.getOrNull()

    /** The Tintloom versions, which are separate apps, by the Cuttle app that takes over their data when it's first opened. */
    private val tintloom = mapOf(Catalog.video to "com.aaronateataco.materialtube", Catalog.social to "io.github.tintloom.social")

    /** The apps whose Tintloom version is still installed. */
    fun leftovers(context: Context): List<ShoalApp> = tintloom.filterValues { old ->
        runCatching { context.packageManager.getPackageInfo(old, 0) }.isSuccess
    }.keys.toList()

    /** Whether Cuttle Apps has everything from its own Tintloom version, and that's still installed. */
    fun canRemoveOwn(context: Context) = DataMover.broughtOver(context) && DataMover.oldInstalled(context)
}
