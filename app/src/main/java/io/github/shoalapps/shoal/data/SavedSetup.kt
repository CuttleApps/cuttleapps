package io.github.shoalapps.shoal.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Your apps and settings as they're kept in a file, for bringing to another phone. Accounts are left out,
 * since anyone with the file could use them, and so is what only suits one phone: how apps get installed,
 * and the versions being kept.
 */
@Serializable
data class SavedSetup(
    /** Tells one of these files from any other JSON. */
    val kind: String = "",
    /** The packages of the apps that were installed. */
    val apps: List<String> = emptyList(),
    /** The name of an IconChoice. */
    val icon: String? = null,
    val settings: Settings = Settings(),
) {
    /** These settings on a phone that has [now], with anything unknown left as it was there. */
    fun onto(now: Settings) = now.copy(
        theme = settings.theme.takeIf { it in 0..2 } ?: now.theme,
        dynamicColor = settings.dynamicColor,
        colours = settings.colours,
        pitchBlack = settings.pitchBlack,
        autoUpdate = settings.autoUpdate,
        wifiOnly = settings.wifiOnly,
        chargingOnly = settings.chargingOnly,
        pace = Pace.of(settings.pace).key,
        fewerNotifications = settings.fewerNotifications,
        channel = Channel.entries.firstOrNull { it.key == settings.channel }?.key ?: now.channel,
    )

    /** The apps in the file that Cuttle Apps knows and [installed] says aren't here. */
    fun missing(installed: (ShoalApp) -> Boolean): List<ShoalApp> = Catalog.apps.filter { it != Catalog.manager && it.packageName in apps && !installed(it) }

    fun write(): String = json.encodeToString(serializer(), this)

    companion object {
        private const val KIND = "cuttle-apps-setup"
        const val FILE_NAME = "Cuttle Apps setup.json"
        /** Far more than one of these ever takes, so a wrongly picked film isn't read into memory. */
        const val MOST_BYTES = 64 * 1024
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

        fun of(settings: Settings, apps: List<ShoalApp>, icon: String) = SavedSetup(KIND, apps.map { it.packageName }, icon, settings)

        /** What's in a file, or null if it isn't one of these. */
        fun read(text: String): SavedSetup? = runCatching { json.decodeFromString(serializer(), text) }.getOrNull()?.takeIf { it.kind == KIND }
    }
}
