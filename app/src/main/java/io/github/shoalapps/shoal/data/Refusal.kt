package io.github.shoalapps.shoal.data

/** Why Android turned an install down, in [words] that say what to do about it. The [codes] are what Android calls it. */
enum class Refusal(val words: String, private vararg val codes: String) {
    /** From 2027 Android asks everywhere for developers to be registered, and installs others' apps only once that's allowed. */
    DEVELOPER(
        "Android stopped it because the developer isn't registered with Google. To allow it, turn on Developer options, then \"Allow apps from unverified developers\". Android makes you wait a day first.",
        UNREGISTERED,
    ),
    UNCHECKED("Android couldn't check who made the app. Connect to the internet and try again.", UNCHECKABLE),
    SPACE("There isn't enough space on this phone", "INSTALL_FAILED_INSUFFICIENT_STORAGE", "STATUS_FAILURE_STORAGE", "No space left on device", "ENOSPC"),
    OTHER_SIGNER(
        "An app signed by someone else is in the way. Uninstall that one first, which also removes what it keeps on this phone.",
        "INSTALL_FAILED_UPDATE_INCOMPATIBLE", "INSTALL_FAILED_DUPLICATE_PERMISSION", "INSTALL_FAILED_CONFLICTING_PROVIDER", "STATUS_FAILURE_CONFLICT",
    ),
    OLDER("A newer version is already installed", "INSTALL_FAILED_VERSION_DOWNGRADE"),
    UNSUITED("This version doesn't work on this phone", "INSTALL_FAILED_NO_MATCHING_ABIS", "INSTALL_FAILED_OLDER_SDK", "INSTALL_FAILED_MISSING_FEATURE", "STATUS_FAILURE_INCOMPATIBLE"),
    DAMAGED("The download was damaged. Trying again gets a new one.", "INSTALL_PARSE_FAILED", "INSTALL_FAILED_INVALID_APK", "STATUS_FAILURE_INVALID"),
    BLOCKED(
        "This phone's security settings stopped it. That can be Play Protect, or Auto Blocker on a Samsung phone.",
        "INSTALL_FAILED_VERIFICATION_FAILURE", "INSTALL_FAILED_VERIFICATION_TIMEOUT", "INSTALL_FAILED_USER_RESTRICTED", "STATUS_FAILURE_BLOCKED",
    );

    companion object {
        /** What an install's [failure] comes down to, or null if there's no telling. */
        fun of(failure: String?): Refusal? = failure?.let { entries.firstOrNull { refusal -> refusal.codes.any { code -> it.contains(code, ignoreCase = true) } } }

        /** A failure in words, or as it is if those are ours already or there are none for it. */
        fun words(failure: String): String = of(failure)?.words ?: failure

        /**
         * How a standard install failed, for [of] and for bug reports: Android's own [message], or else its [status] by name.
         * [verification] is set when it was about who made the app, and is then one of Android's DEVELOPER_VERIFICATION_FAILED_REASONs.
         */
        fun failure(status: String?, message: String?, verification: Int?): String {
            val said = message?.takeIf { it.isNotBlank() } ?: status ?: "Install failed"
            return when (verification) {
                null -> said
                DEVELOPER_BLOCKED -> "$UNREGISTERED: $said"
                else -> "$UNCHECKABLE: $said"
            }
        }
    }
}

private const val UNREGISTERED = "DEVELOPER_VERIFICATION_BLOCKED"
private const val UNCHECKABLE = "DEVELOPER_VERIFICATION_INCOMPLETE"
/** PackageInstaller.DEVELOPER_VERIFICATION_FAILED_REASON_DEVELOPER_BLOCKED */
private const val DEVELOPER_BLOCKED = 2
