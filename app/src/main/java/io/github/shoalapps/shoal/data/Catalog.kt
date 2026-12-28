package io.github.shoalapps.shoal.data

/** A Cuttle app this one looks after. Every push to its repo publishes a `build-<n>` release. */
data class ShoalApp(
    val name: String,
    val packageName: String,
    val repo: String,
    /** The APK's file name on each release. */
    val asset: String,
    val description: String,
    /** The APK's name before the rename, for releases from then: the slower channels may still offer one. */
    val oldAsset: String? = null,
    /** What the app was called before, so people recognise it. */
    val formerly: String? = null,
    /** Added on this phone with a code: see [PrivateApps]. It has no public repository or page. */
    val isPrivate: Boolean = false,
)

object Catalog {
    val video = ShoalApp("CuttleTube", "io.github.shoalapps.swordfish", "ShoalApps/cuttletube", "CuttleTube.apk", "Watch YouTube videos with SponsorBlock, DeArrow and a TV mode", "Angelfish.apk", "Angelfish")
    val social = ShoalApp("CuttleFeed", "io.github.shoalapps.blobfish", "ShoalApps/cuttlefeed", "CuttleFeed.apk", "Bluesky, X, Lemmy and RSS feeds, laid out like Bluesky", "Butterflyfish.apk", "Butterflyfish")
    val clips = ShoalApp("Clownfish", "io.github.shoalapps.clownfish", "ShoalApps/clownfish", "Clownfish.apk", "Shorts, TikTok and Reels")
    val music = ShoalApp("Pufferfish", "io.github.shoalapps.pufferfish", "ShoalApps/pufferfish", "Pufferfish.apk", "YouTube Music laid out like Spotify, with offline downloads and lyrics")
    val reddit = ShoalApp("Anglerfish", "io.github.shoalapps.anglerfish", "ShoalApps/anglerfish", "Anglerfish.apk", "Reddit as an app: Material tabs, without the get-the-app nags")
    val reminders = ShoalApp("CuttleNotes", "io.github.shoalapps.squill", "ShoalApps/cuttlenotes", "CuttleNotes.apk", "Notes, drawing, painting, documents, slides and reminders", "Squill.apk", "Squill")
    val manager = ShoalApp("Cuttle Apps", "io.github.shoalapps.shoal", "ShoalApps/cuttleapps", "CuttleApps.apk", "Installs and updates the Cuttle apps", "Shoal.apk", "Shoal")

    // Clownfish, Pufferfish and Anglerfish are archived for now, so they aren't listed.
    val public = listOf(reminders, video, social, manager)

    /** Those, and any added on this phone. */
    val apps: List<ShoalApp> get() = PrivateApps.apps.let { added -> if (added.isEmpty()) public else public - manager + added + manager }

    fun of(packageName: String) = apps.firstOrNull { it.packageName == packageName }

    /**
     * SHA-256 of the certificate every release is signed with. Cuttle Apps installs
     * nothing else, so a tampered download can't be installed even with root.
     */
    const val RELEASE_CERT_SHA256 = "2BA3700D9C8733489CF865E962E0DAD438C00C62DA9B4A89B44ACB4E6325ACF4"
}
