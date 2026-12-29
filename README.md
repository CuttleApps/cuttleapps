<a href="https://cuttleapps.github.io/"><picture>
  <source media="(prefers-color-scheme: dark)" srcset="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/cuttleapps-dark.svg">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/cuttleapps.svg" alt="Cuttle Apps" width="100%">
</picture></a>

Cuttle Apps installs [CuttleTube](https://github.com/CuttleApps/cuttletube), [CuttleFeed](https://github.com/CuttleApps/cuttlefeed),
[CuttleNotes](https://github.com/CuttleApps/cuttlenotes) and [Cuttle Cinema](https://github.com/CuttleApps/cuttlecinema) from their GitHub releases, then keeps them and itself up to date.
It used to be called Shoal.

<p>
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/shoal-apps.webp" alt="The list of apps, with an update ready" width="32%">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/shoal-blue.webp" alt="The same list in light blue" width="32%">
  <img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/shots/shoal-orange.webp" alt="The same list in orange" width="32%">
</p>

## Install

Download `CuttleApps.apk` from the [latest release](../../releases/latest) and open it on your phone. You need Android 8 or newer.
The [help page](https://cuttleapps.github.io/help.html#install) goes through it step by step.

You can also get it through [Obtainium](https://obtainium.imranr.dev):

<a href="https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22io.github.shoalapps.shoal%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2FCuttleApps%2Fcuttleapps%22%2C%22author%22%3A%22Cuttle%20Apps%22%2C%22name%22%3A%22Cuttle%20Apps%22%2C%22additionalSettings%22%3A%22%7B%5C%22verifyLatestTag%5C%22%3Atrue%2C%5C%22fallbackToOlderReleases%5C%22%3Atrue%2C%5C%22filterReleaseTitlesByRegEx%5C%22%3A%5C%22build%20%5C%5C%5C%5Cd%2B%24%5C%22%2C%5C%22apkFilterRegEx%5C%22%3A%5C%22%5ECuttleApps%5C%5C%5C%5C.apk%24%5C%22%2C%5C%22autoApkFilterByArch%5C%22%3Afalse%2C%5C%22versionExtractionRegEx%5C%22%3A%5C%22build-%28%5C%5C%5C%5Cd%2B%29%5C%22%2C%5C%22matchGroupToUse%5C%22%3A%5C%220.1.%241%5C%22%7D%22%7D"><img src="https://raw.githubusercontent.com/CuttleApps/cuttleapps.github.io/main/assets/readme/obtainium.png" alt="Get Cuttle Apps on Obtainium" height="48"></a>

## What it does

- Checks for new versions every hour and shows what changed in each one
- Updates apps without asking each time if you use Shevery, Shizuku or root. On Android 12 and later it can often do this
  for apps it installed itself, even without them
- Refuses any download that has the wrong package name or isn't signed by us
- Has a notification and a home screen widget that update everything
- Can hold an app on one version, or pause all updates for a few days
- Shows download sizes, waits for Wi-Fi unless you say otherwise, and carries on where it stopped if the connection drops
- Can share your sign-ins with the other apps on the phone

For now everyone gets every build as soon as it's published. The slower channels, Beta and Stable, are switched off in
`Channel.kt` (`Channels.TOGETHER`), and what people chose is kept for when they return.

### Shevery and Shizuku

[Shevery](https://github.com/HmnDev-Tech/shevery) and [Shizuku](https://shizuku.rikka.app) let apps use some system features without
root. We suggest Shevery, which is a fork of Shizuku with the same API. They conflict, so uninstall one before installing the other.
Start it with wireless debugging or adb, then allow it in Cuttle Apps.

## How releases work

Every push to `main` builds a signed release. `ci/smoke.py` first installs that APK over the previous release on an emulator, uses it to
install and update CuttleNotes, and opens every screen. The release is only published if that passes. Pull requests get the same
run, and the latest screenshots are on the `ci-shots` branch.

Put changes people would notice in `app/src/main/assets/whats-new.json` before a release. `ci/release_notes.py` copies them to GitHub, or
lists the commit titles if the file hasn't changed. A GitHub release marked as a pre-release isn't offered to anyone.

A release can also hold smaller APKs for one type of processor, such as `CuttleTube-arm64-v8a.apk`. Cuttle Apps picks the right one,
or the full APK if there isn't one.

## Languages

The app follows Android's language, or you can pick one in Settings. Most translations were done by machine and some
are incomplete, so missing phrases show in British English. Corrections are welcome: see [tools/README.md](tools/README.md).

## AI disclosure

This app was mostly made by AI. Claude, from Anthropic, wrote most of the code, the tests, the release notes and
this README, and drew the icon. By 28 December 2026 it was credited on 83 of the 91 changes in this repository, not
counting automatic updates. Many of the translations are by machine too.

[calamityCocoa](https://github.com/calamityCocoa) decides what the app should do. Each release is tested
automatically on an emulator first, but nobody has read every line of the code, and some features haven't been
tried on a real phone. If something looks wrong, please [open an issue](../../issues).
The app has no AI features and doesn't send anything to an AI company.

## Privacy, licence and support

There are no ads and no tracking. Error reports are off unless you agree to send them. The
[privacy policy](https://cuttleapps.github.io/privacy.html) lists everything the app connects to.

Cuttle Apps is free software under the GNU General Public License, version 3 or later.
Shizuku's API is used under the Apache License 2.0.

If you'd like to give something, there's a [Liberapay page](https://liberapay.com/CuttleApps). It doesn't unlock anything.
