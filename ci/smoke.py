#!/usr/bin/env python3
"""
Uses a build of Cuttle Apps on an Android emulator the way a person would: opens each screen,
updates an older CuttleNotes with it, then installs CuttleNotes from nothing. Any crash fails it.

apks/CuttleApps.apk is what's tried. If older/CuttleApps.apk is there, that's installed first and
then updated. If apks/debug-tests.apk is there, the instrumented tests run as well.

With a word after it, only a part is tried, for other Android versions: "downloads" leaves and cancels a
download, "waits" updates an app that's in use, and "old" opens every screen and installs an app.
"""
import re
import subprocess
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

PKG = "io.github.shoalapps.shoal"
NOTES = "io.github.shoalapps.squill"
TUBE = "io.github.shoalapps.swordfish"
SHOTS = Path("shots")
SHOTS.mkdir(exist_ok=True)
log = (SHOTS / "log.txt").open("w")
taken = 0


def adb(*args, timeout=120):
    try:
        done = subprocess.run(["adb", *args], capture_output=True, text=True, errors="replace", timeout=timeout)
        return done.stdout + done.stderr
    except subprocess.TimeoutExpired:
        return "TIMEOUT"


def shell(command, timeout=120):
    return adb("shell", command, timeout=timeout)


def note(message):
    print(message, flush=True)
    print(message, file=log, flush=True)


def fail(message):
    shot("failed")
    note(f"FAILED: {message}")
    note(shell("logcat -d -s CuttleApps WM-WorkerWrapper WM-SystemJobScheduler WM-GreedyScheduler"))
    # Why Android hasn't started the hourly check, if it hasn't.
    note("\n".join(shell(f"dumpsys jobscheduler {PKG}").splitlines()[:80]))
    note(shell("logcat -d -t 400"))
    sys.exit(1)


def shot(name):
    global taken
    taken += 1
    with (SHOTS / f"{taken:02d}_{name}.png").open("wb") as out:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=out, timeout=60)


def nodes():
    """(text, x, y, top, bottom) of everything on screen with words, buttons described by an icon included."""
    for _ in range(4):
        if "dumped" in shell("uiautomator dump /sdcard/ui.xml", timeout=40):
            break
        time.sleep(1)
    else:
        return []
    found = []
    try:
        root = ET.fromstring(shell("cat /sdcard/ui.xml").strip())
    except ET.ParseError:
        return []
    for node in root.iter("node"):
        words = node.get("text") or node.get("content-desc")
        edges = [int(n) for n in re.findall(r"\d+", node.get("bounds", ""))]
        if words and len(edges) == 4:
            found.append((words, (edges[0] + edges[2]) // 2, (edges[1] + edges[3]) // 2, edges[1], edges[3]))
    # A slow emulator's own apps can stop answering, which covers the screen. Cuttle Apps doing so still fails the run.
    stuck = next((n for n in found if n[0].endswith("isn't responding")), None)
    if stuck and not stuck[0].startswith("Cuttle Apps"):
        note(f"{stuck[0]}; closing it")
        # Waiting only brings the message back, so it's closed; the launcher starts again by itself.
        if button := next((n for n in found if n[0] == "Close app"), None):
            shell(f"input tap {button[1]} {button[2]}")
        return []
    return found


def find(text, near=None, seen=None):
    """The thing saying exactly this; with [near], the one in the row starting with that text."""
    seen = nodes() if seen is None else seen
    matches = [n for n in seen if n[0] == text]
    if near is not None:
        rows = [n for n in seen if n[0].startswith(near)]
        if not rows:
            return None
        # A card's button sits at its middle, which is well below its title when its words take several lines.
        matches = [n for n in matches if rows[0][3] - 60 <= n[2] <= rows[0][4] + 150]
        matches.sort(key=lambda n: abs(n[2] - rows[0][2]))
    return matches[0] if matches else None


def tap(node):
    shell(f"input tap {node[1]} {node[2]}")
    time.sleep(1.5)


def wait(what, check, seconds=60):
    end = time.time() + seconds
    while time.time() < end:
        result = check()
        if result:
            return result
        time.sleep(1.5)
    note("On screen: " + " | ".join(n[0] for n in nodes()))
    fail(f"timed out waiting for {what}")


def build_of(pkg):
    match = re.search(r"versionCode=(\d+)", shell(f"dumpsys package {pkg}"))
    return int(match.group(1)) if match else None


def install(path, *options):
    said = adb("install", *options, str(path), timeout=300)
    if "Success" not in said:
        fail(f"couldn't install {path}: {said}")


def crashes():
    lines = shell("logcat -d -b crash,main AndroidRuntime:E '*:S'")
    if PKG in lines:
        note(lines)
        fail("Cuttle Apps crashed")
    # Android's own message about this is turned off in main().
    if f"ANR in {PKG}" in shell("logcat -d ActivityManager:E '*:S'"):
        fail("Cuttle Apps stopped responding")


def open_app(*extra):
    shell(" ".join(["am start -W -n", f"{PKG}/.MainActivity", *extra]))
    time.sleep(3)
    crashes()


def get_home():
    """Past first-run setup and the question about error reports, to the list of apps."""
    def arrived():
        seen = nodes()
        for answer in ("No thanks", "Don't allow", "Don’t allow"):
            if button := find(answer, seen=seen):
                tap(button)
                return None
        if any(n[0] == "Set up Cuttle Apps" for n in seen):
            shell("input keyevent BACK")
            time.sleep(1.5)
            return None
        return any(n[0].startswith("CuttleNotes") for n in seen)
    wait("the home screen", arrived)


def newest_tube():
    """The newest CuttleTube release's address, which changes when one is published."""
    with urllib.request.urlopen("https://github.com/CuttleApps/cuttletube/releases.atom", timeout=30) as feed:
        return re.search(r"/releases/tag/[^\"<]+", feed.read().decode())[0]


def finish_install(label, before):
    """Waits for CuttleNotes to change, answering Android's own question if it asks one."""
    asked = swum = False

    def done():
        nonlocal asked, swum
        build = build_of(NOTES)
        if build is not None and build != before:
            return build
        seen = nodes()
        if not swum and any(n[0].startswith(("Downloading", "Installing")) for n in seen):
            shot("loading")
            swum = True
        if button := find("Download", seen=seen):
            tap(button)
        elif any(word in n[0] for n in seen for word in ("Do you want to", "Update this app")):
            if button := find(label, seen=seen) or find("Update anyway", seen=seen):
                if not asked:
                    shot("android_asks")
                asked = True
                tap(button)
        return None
    build = wait(f"CuttleNotes to {label.lower()}", done, 240)
    note(f"CuttleNotes: {before} -> {build}, " + ("after Android asked" if asked else "without Android asking"))
    crashes()


def installed_at(pkg):
    """When this copy of an app was first installed, which an update leaves as it is."""
    return re.search(r"firstInstallTime=(.+)", shell(f"dumpsys package {pkg}"))[1].strip()


def moving():
    """An app from before the rename becomes the Cuttle one with what it keeps still there, and the screen about it says so."""
    install("older/Squill.apk", "-i", PKG)
    before, since = build_of(NOTES), installed_at(NOTES)
    kept = f"/data/data/{NOTES}/kept-by-the-move"
    shell(f"su 0 sh -c 'echo a note > {kept}'")
    if "a note" not in shell(f"su 0 cat {kept}"):
        fail("couldn't give the old app something to keep")
    shell(f"am force-stop {PKG}")
    open_app()
    wait("the home screen to say that an app has its old name", lambda: find("1 app still has its old name"))
    time.sleep(2)
    shot("moving_home")
    tap(find("Move them over"))
    wait("the old name", lambda: find("Squill") and find("Becomes CuttleNotes"))
    shot("moving_before")
    # Off until the update is known.
    tap(wait("a way to move it", lambda: find("Move them over")))

    asked = []

    def moved():
        if not asked and any(n[0].startswith(("Downloading", "Installing")) for n in nodes()):
            shot("moving")
            asked.append(True)
        elif button := find("Move them over") or find("Download") or find("Update"):
            tap(button)
        return build_of(NOTES) != before
    wait("the old app to move over", moved, 240)
    wait("the screen to say so", lambda: find("Your apps all have their Cuttle names") and find("Formerly Squill"))
    time.sleep(1)
    shot("moved")
    if installed_at(NOTES) != since:
        fail("it was installed afresh instead of updated")
    if "a note" not in shell(f"su 0 cat {kept}"):
        fail("the move lost what the app kept")
    note(f"CuttleNotes: {before} -> {build_of(NOTES)}, with what it kept still there")
    # The crossing, slowed down to be photographed.
    shell("settings put global animator_duration_scale 6")
    shell(f"am force-stop {PKG}")
    shell(f"am start -W -a android.intent.action.VIEW -d shoal://moving -n {PKG}/.CuttleActivity")
    for _ in range(5):
        shot("crossing")
    shell("settings put global animator_duration_scale 0")
    crashes()
    adb("uninstall", NOTES)
    shell(f"am force-stop {PKG}")
    open_app()
    wait("CuttleNotes to be offered again", lambda: find("Install", near="CuttleNotes"))
    if find("Your apps all have their Cuttle names"):
        fail("the home screen still says what has been seen")


def keep_cuttle_apps():
    """Keeps Cuttle Apps on the build being tried, or updating everything would replace it with the last release."""
    def kept():
        """Its row may be below the edge of the screen. The list is left at its start."""
        if find("Keeping this version"):
            return True
        shell("input swipe 540 1600 540 1000 500")
        time.sleep(1)
        found = find("Keeping this version")
        shell("input swipe 540 1000 540 1650 500")
        time.sleep(1)
        return found

    if kept():
        return

    def opened():
        seen = nodes()
        if find("Version", seen=seen):
            return True
        # The rows move as each app's changes load, so a tap can miss.
        rows = [n for n in seen if n[0] == "Cuttle Apps"]
        if len(rows) > 1:
            tap(max(rows, key=lambda n: n[2]))
        return None
    wait("Cuttle Apps' page", opened)
    tap(scroll_to("Keep this version"))
    shell("input keyevent BACK")
    wait("Cuttle Apps to be kept", kept)


def scroll_to(text):
    """What starts with [text], brought clear of the bottom edge, where the launcher's gesture bar can take a tap."""
    edge = int(re.findall(r"\d+", shell("wm size"))[-1]) - 200
    before = None
    for _ in range(14):
        found = next((n for n in nodes() if n[0].startswith(text)), None)
        # The end of a list can't go any higher.
        if found and (found[2] < edge or found == before):
            return found
        before = found
        shell(f"input swipe 540 1700 540 {1300 if found else 900} 400")
        time.sleep(1)
    fail(f"couldn't find {text}")


def on_widget(text):
    """Something on the widget. The launcher puts it on whichever page has room, so the next one is tried too."""
    if found := find(text):
        return found
    shell("input swipe 950 1300 130 1300 250")
    time.sleep(1.5)
    if found := find(text):
        return found
    shell("input keyevent HOME")
    return None


def in_shade(text):
    """A notification. Android sometimes ignores being told to open them just after they were closed, so it's told again."""
    if not (found := find(text)):
        shell("cmd statusbar expand-notifications")
        time.sleep(2)
    return found


def run_jobs():
    """Starts Cuttle Apps' background jobs now, and returns them."""
    listed = shell(f"dumpsys jobscheduler {PKG}")
    # WorkManager's jobs are in a namespace of their own on newer Android: "JOB androidx.work.systemjobscheduler:u0a213/3: …".
    jobs = {(space or "", job) for space, job in re.findall(rf"JOB (?:([\w.]+):)?#?u0a\d+/(\d+):[^\n]*{re.escape(PKG)}", listed)}
    note(f"Scheduled jobs: {jobs}")
    if not jobs:
        note("\n".join(line for line in listed.splitlines() if "JOB" in line))
        fail("the hourly check isn't scheduled")
    for space, job in jobs:
        note(shell(" ".join(["cmd jobscheduler run -f", f"-n {space}" if space else "", PKG, job])))
    return jobs


def start_offline():
    """Cuttle Apps as if new, without a connection, and an older CuttleNotes it may update by itself. Returns that one's build."""
    shell("input keyevent WAKEUP; wm dismiss-keyguard")
    adb("uninstall", NOTES)
    shell(f"pm clear {PKG}")
    shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    install("older/Squill.apk", "-i", PKG)
    shell(f"pm grant {NOTES} android.permission.POST_NOTIFICATIONS")
    # Everything else has a lot to say about a lost connection, which pushes out what matters.
    shell("logcat -G 8M; logcat -c")
    shell("svc wifi disable; svc data disable")
    time.sleep(5)
    return build_of(NOTES)


def charging():
    """With "Only while charging", an update waits for the charger. The screen is off, so nothing counts as in use."""
    before = start_offline()
    # Unplugging alone leaves its status at "charging", which is what WorkManager goes by.
    shell("dumpsys battery unplug; dumpsys battery set status 3")
    open_app()
    get_home()
    tap(wait("the settings button", lambda: find("Settings")))
    scroll_to("Only while charging")
    shell("input swipe 540 1400 540 1100 400")
    time.sleep(1.5)
    tap(scroll_to("Only while charging"))
    tap(scroll_to("Fewer notifications"))
    shot("only_while_charging")
    shell("input keyevent HOME")
    shell("input keyevent SLEEP")
    shell("svc wifi enable")
    wait("a connection", lambda: re.search(r"Active default network: \d+", shell("dumpsys connectivity | grep 'Active default network'")))
    time.sleep(20)
    if "Hourly check" not in shell("logcat -d -s CuttleApps"):
        run_jobs()
    wait("the update to wait", lambda: "wait for the charger" in shell("logcat -d -s CuttleApps"), 180)
    time.sleep(10)
    if build_of(NOTES) != before:
        fail("CuttleNotes was updated without the charger")
    shell("dumpsys battery set ac 1; dumpsys battery set status 2")
    time.sleep(5)
    run_jobs()
    after = wait("the update once it's charging", lambda: (lambda build: build != before and build)(build_of(NOTES)), 180)
    note(f"CuttleNotes: {before} -> {after}, once it was charging")
    # With fewer notifications it's still said, but silently: Android groups those as "silent".
    said = wait("a notification about that", lambda: next((n for n in re.split(r"\n\s+NotificationRecord\(", shell("dumpsys notification --noredact"))
                                                          if f"pkg={PKG} " in n and "Updated CuttleNotes" in n), None), 120)
    if "groupKey=silent" not in said and "mGroupKey=silent" not in said and "g:silent" not in said:
        note(said[:3000])
        fail("the notification wasn't silent")
    caught_up("while_you_were_away")
    shell("dumpsys battery reset; svc data enable; input keyevent WAKEUP")
    crashes()


def caught_up(name):
    """The home screen says what was updated by itself, until told it's been read."""
    shell("input keyevent WAKEUP; wm dismiss-keyguard")
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    wait("what happened meanwhile", lambda: find("While you were away"))
    if not any(re.match(r"CuttleNotes · Build \d+ → \d+", n[0]) for n in nodes()):
        fail("it doesn't say that CuttleNotes was updated")
    shot(name)
    tap(find("Done"))
    wait("it to go", lambda: not find("While you were away") and find("Settings"))


def later(hours):
    """Moves the clock on, and starts the hourly check."""
    shell("logcat -c")
    shell(f"cmd alarm set-time {(int(shell('date +%s')) + hours * 3600) * 1000}")
    time.sleep(5)
    # Moving the clock may start it already.
    if "Hourly check" not in shell("logcat -d -s CuttleApps"):
        run_jobs()


def daily():
    """After charging(): with "Daily", an app that was just updated is left alone until tomorrow. The clock is moved to get there."""
    adb("uninstall", NOTES)
    install("older/Squill.apk", "-i", PKG)
    before = build_of(NOTES)
    shell("wm dismiss-keyguard")
    # Settings are still open where they were left.
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    tap(wait("the settings button", lambda: find("Settings")))
    scroll_to("Daily")
    shell("input swipe 540 1400 540 1100 400")
    time.sleep(1.5)
    tap(scroll_to("Daily"))
    shot("daily")
    shell("input keyevent HOME")
    shell("input keyevent SLEEP")
    shell("settings put global auto_time 0")

    later(2)
    wait("the update to rest", lambda: "were updated lately" in shell("logcat -d -s CuttleApps"), 120)
    time.sleep(10)
    if build_of(NOTES) != before:
        fail("CuttleNotes was updated twice in a day")
    shell("input keyevent WAKEUP; wm dismiss-keyguard")
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    wait("the list to say when", lambda: next((n for n in nodes() if n[0].startswith("Updates by itself: ")), None))
    shot("updates_later")
    shell("input keyevent HOME")
    shell("input keyevent SLEEP")
    later(24)
    after = wait("the next day's update", lambda: (lambda build: build != before and build)(build_of(NOTES)), 180)
    note(f"CuttleNotes: {before} -> {after}, the next day")
    shell("input keyevent WAKEUP")
    crashes()


def on_break():
    """After daily(): during a break nothing goes in by itself, however long ago the last update was, and ending it brings updates back."""
    adb("uninstall", NOTES)
    install("older/Squill.apk", "-i", PKG)
    before = build_of(NOTES)
    shell("wm dismiss-keyguard")
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    tap(wait("the settings button", lambda: find("Settings")))
    scroll_to("Take a break")
    shell("input swipe 540 1400 540 1000 400")
    time.sleep(1.5)
    tap(wait("a week to choose", lambda: find("1 week")))
    wait("Settings to say until when", lambda: any(n[0].startswith("Updates start again: ") for n in nodes()))
    shot("break_chosen")
    shell("input keyevent HOME")
    shell("input keyevent SLEEP")
    later(48)
    wait("the hourly check to leave it", lambda: "taking a break" in shell("logcat -d -s CuttleApps"), 120)
    time.sleep(10)
    if build_of(NOTES) != before:
        fail("CuttleNotes was updated during a break")
    shell("input keyevent WAKEUP; wm dismiss-keyguard")
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    end = wait("the button to end it", lambda: find("End the break"))
    time.sleep(3)
    shot("break")
    tap(end)
    wait("the break to be over", lambda: not find("End the break"))
    shell("input keyevent HOME")
    shell("input keyevent SLEEP")
    later(24)
    after = wait("updates to start again", lambda: (lambda build: build != before and build)(build_of(NOTES)), 180)
    note(f"CuttleNotes: {before} -> {after}, after the break")
    shell("input keyevent WAKEUP")
    crashes()


def waits(screen_off=False):
    """
    An update that arrives while CuttleNotes is being used waits, as it would close it. WorkManager only runs
    the hourly check early the first time, so this starts afresh, and it can't begin until there's a connection.
    Before Android 14, only [screen_off] shows that nothing is in use.
    """
    before = start_offline()
    open_app()
    shell(f"monkey -p {NOTES} -c android.intent.category.LAUNCHER 1")
    time.sleep(5)
    process = shell(f"pidof {NOTES}").strip()
    # Mobile data only comes back afterwards, or the check could run on that and leave the download for Wi-Fi.
    shell("svc wifi enable")
    wait("a connection", lambda: re.search(r"Active default network: \d+", shell("dumpsys connectivity | grep 'Active default network'")))
    # Android may hold back an app that isn't on screen, and then its first check is started here. Not otherwise:
    # that would use up the second try, which can be started early only once.
    time.sleep(20)
    if "Hourly check" not in shell("logcat -d -s CuttleApps"):
        run_jobs()
    wait("the update to wait", lambda: "CuttleNotes is in use" in shell("logcat -d -s CuttleApps"), 180)
    if build_of(NOTES) != before or not process or shell(f"pidof {NOTES}").strip() != process:
        fail("CuttleNotes was closed while in use")
    shell("input keyevent HOME")
    open_app()
    get_home()
    wait("the list to say it waits", lambda: find("Updates by itself once you're not using it"))
    shot("update_waits")
    shell("input keyevent HOME")
    if screen_off:
        shell("input keyevent SLEEP")
    time.sleep(3)
    run_jobs()
    after = wait("the update once it's not in use", lambda: (lambda build: build != before and build)(build_of(NOTES)), 150)
    note(f"CuttleNotes: {before} -> {after}, by itself after waiting")
    shell("svc data enable")
    caught_up("away")
    crashes()


def settle():
    """A phone that has just started is so busy that Android calls an app stuck when it's only waiting its turn."""
    def times():
        # user, nice, system, idle, waiting for the disk, …
        spent = [int(n) for n in shell("head -1 /proc/stat").split()[1:]]
        return spent[3], sum(spent)
    end = time.time() + 120
    while time.time() < end:
        idle, total = times()
        time.sleep(4)
        idle_later, total_later = times()
        if (idle_later - idle) / max(1, total_later - total) > .6:
            return
    note("The emulator is still busy after two minutes")


def main():
    if Path("apks/debug-tests.apk").exists():
        settle()
        install("apks/debug.apk")
        install("apks/debug-tests.apk", "-t")
        said = shell(f"am instrument -w {PKG}.debug.test/androidx.test.runner.AndroidJUnitRunner", timeout=400)
        note(said)
        if not re.search(r"^OK \(", said, re.M):
            fail("instrumented tests")
        adb("uninstall", f"{PKG}.debug")

    older = Path("older/CuttleApps.apk")
    if older.exists():
        install(older)
        shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
        open_app()
        get_home()
        shot("last_release")
        before = build_of(PKG)
        install("apks/CuttleApps.apk", "-r")
        note(f"Cuttle Apps: {before} -> {build_of(PKG)}")
        open_app()
        if any(n[0] == "Set up Cuttle Apps" for n in nodes()):
            fail("the update forgot that setup was done")
    else:
        # An older CuttleNotes that Android would ask about, for the first background check to find.
        install("older/Squill.apk")
        install("apks/CuttleApps.apk")
        shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
        open_app()
        shot("setup")
        wait("a notification about the update", lambda: re.search(r"has an update|app updates", shell("dumpsys notification --noredact")), 120)
        shell("cmd statusbar expand-notifications")
        time.sleep(3)
        shot("notification")
        shell("cmd statusbar collapse")
        time.sleep(1)
        # Its button starts the update.
        shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
        get_home()
        keep_cuttle_apps()
        before = build_of(NOTES)
        shell("input keyevent HOME")
        shell("cmd statusbar expand-notifications")
        tap(wait("the notification's button", lambda: find("Update all") or find("Update")))
        finish_install("Update", before)
        shot("updated_from_notification")
        adb("uninstall", NOTES)
        shell(f"am force-stop {PKG}")
        open_app()
    shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    get_home()
    # The hourly check runs for the first time about now; with nothing older installed it has nothing to do.
    time.sleep(15)
    wait("GitHub's answer", lambda: find("Install", near="CuttleNotes"))
    shot("home")
    moving()

    install("older/Squill.apk", "-i", PKG)
    before = build_of(NOTES)
    shell(f"am force-stop {PKG}")
    open_app()
    button = wait("an update to CuttleNotes", lambda: find("Update", near="CuttleNotes"))
    time.sleep(4)
    shot("update_ready")
    # Its cuttlefish leaps while the update waits, slowed down to be photographed.
    shell("settings put global animator_duration_scale 5")
    shell(f"am force-stop {PKG}")
    open_app()
    # The lap for looking for updates comes first.
    time.sleep(10)
    for _ in range(4):
        shot("leaping")
    shell("settings put global animator_duration_scale 0")
    shell(f"am force-stop {PKG}")
    open_app()
    button = wait("the update to CuttleNotes again", lambda: find("Update", near="CuttleNotes"))
    time.sleep(4)
    tap(button)
    finish_install("Update", before)
    wait("CuttleNotes to be up to date", lambda: find("Open", near="CuttleNotes"))
    shot("updated")

    tap(next(n for n in nodes() if n[0].startswith("CuttleNotes")))
    wait("CuttleNotes' page", lambda: find("Version"))
    time.sleep(2)
    shot("app_page")
    tap(wait("the button to share it", lambda: find("Share")))
    wait("its code", lambda: find("Send the link"))
    time.sleep(1)
    shot("share")
    shell("logcat -c")
    tap(wait("sending the app itself", lambda: find("Send the app itself")))
    sent = wait("the app to be sent", lambda: re.search(r"Sending CuttleNotes\.apk, (\d+) bytes", shell("logcat -d -s CuttleApps")))
    path = shell(f"pm path {NOTES}").strip().removeprefix("package:")
    size = shell(f"stat -c %s {path}").strip()
    if sent.group(1) != size:
        fail(f"sent {sent.group(1)} bytes of {size}")
    wait("Android's list of ways to send it", lambda: any("CuttleNotes.apk" in n[0] for n in nodes()))
    time.sleep(1)
    shot("send_app")
    crashes()
    shell("input keyevent BACK")
    time.sleep(1.5)
    # Two quick taps make a picture larger and one closes it. The emulator can be too slow to tap twice in
    # a third of a second, which closes it too, so this gets a few tries.
    for attempt in range(4):
        tap(wait("its pictures", lambda: next((n for n in nodes() if n[0].startswith("Picture 1 of")), None)))
        time.sleep(1)
        if attempt == 0:
            shot("picture")
        shell("input tap 540 1200 & sleep 0.12; input tap 540 1200; wait")
        time.sleep(1.5)
        if any(n[0] == "Picture 1 of CuttleNotes" for n in nodes()):
            break
    else:
        fail("tapping a picture twice closed it")
    shot("picture_larger")
    shell("input keyevent BACK")
    time.sleep(1)
    scroll_to("Checksum matched")
    shot("checksum")
    scroll_to("Uninstall")
    shot("app_page_end")
    # A problem goes to GitHub's form, in the browser.
    tap(wait("a way to report a problem", lambda: find("Report a problem")))
    wait("the browser with GitHub", lambda: "dat=https://github.com" in shell("logcat -d -s ActivityTaskManager")
         and "com.android.chrome" in shell("dumpsys activity activities | grep -m1 topResumedActivity"))
    shell("am force-stop com.android.chrome")
    shell(f"am force-stop {PKG}")
    open_app()
    wait("the list of apps again", lambda: find("Settings"))

    adb("uninstall", NOTES)
    shell(f"am force-stop {PKG}")
    open_app()
    tap(wait("CuttleNotes to be offered", lambda: find("Install", near="CuttleNotes")))
    finish_install("Install", None)
    wait("CuttleNotes to be installed", lambda: find("Open", near="CuttleNotes"))
    shot("installed")

    tap(wait("the settings button", lambda: find("Settings")))
    wait("Settings", lambda: any(n[0] == "Install with" or n[0].startswith("Install with") for n in nodes()))
    shot("settings")
    for host, words in (("history", "CuttleNotes"), ("accounts", "YouTube"), ("changes", "CuttleTube")):
        shell("input keyevent BACK")
        shell(f"am force-stop {PKG}")
        open_app("-a android.intent.action.VIEW", f"-d shoal://{host}")
        wait(host, lambda: any(words in n[0] for n in nodes()))
        shot(host)
        if host == "history" and not find("The last 7 days"):
            fail("the history doesn't say how the week went")

    # Searches for a word that's on the screen, then for one that no notes have.
    seen = [n[0] for n in nodes()]
    first = next(i for i, text in enumerate(seen) if text.startswith("Build "))
    # Longest first, and only from a change, which is the first thing of several words after a build.
    change = next(text for text in seen[first + 1:] if len(text.split()) > 2 and not text.startswith("Build "))
    word = max(re.findall("[A-Za-z]+", change), key=len)
    note(f"Searching What's new for {word}")
    tap(wait("the search", lambda: find("Search every change")))
    shell(f"input text {word}")
    wait("the change with the word", lambda: any(word in text and len(text.split()) > 2 for text in [n[0] for n in nodes()]) and find("Clear"))
    shot("changes_search")
    tap(find("Clear"))
    wait("an empty search", lambda: find("Search every change"))
    shell("input text qqzzqq")
    wait("nothing to be found", lambda: find("No change mentions that"))
    shot("changes_nothing")
    tap(find("Clear"))
    wait("every change again", lambda: any(n[0].startswith("Build ") for n in nodes()))
    shell(f"am force-stop {PKG}")
    open_app("-a android.intent.action.VIEW", "-d shoal://changes")
    wait("What's new without a keyboard", lambda: any(n[0].startswith("Build ") for n in nodes()))

    # From a change to that app's page, and back by swiping. Slowed down to see it move.
    tap(wait("a build in What's new", lambda: next((n for n in nodes() if n[0].startswith("Build ")), None)))
    button = scroll_to("See this app")
    shell("settings put global animator_duration_scale 10")
    shell(f"input tap {button[1]} {button[2]}")
    time.sleep(1)
    shot("page_opening")
    shell("settings put global animator_duration_scale 0")
    wait("the app's page", lambda: find("Version"))
    shell("input motionevent DOWN 2 1200; input motionevent MOVE 120 1200; input motionevent MOVE 300 1200")
    time.sleep(1)
    shot("swiping_back")
    shell("input motionevent UP 300 1200")
    wait("What's new again", lambda: find("See this app"))
    shell("input keyevent BACK")
    row = wait("the list of apps", lambda: next((n for n in nodes() if n[0].startswith("CuttleTube")), None))
    shell("settings put global animator_duration_scale 10")
    shell(f"input tap {row[1]} {row[2]}")
    time.sleep(1)
    shot("icon_gliding")
    shell("settings put global animator_duration_scale 0")
    wait("CuttleTube's page", lambda: find("Version"))
    shot("cuttletube_page")
    shell("input keyevent BACK")
    wait("the list of apps again", lambda: find("Settings"))
    # Pages whose pictures nothing else opens.
    for package, name in ("io.github.shoalapps.cuttlecinema", "CuttleCinema"), (PKG, "Cuttle Apps"):
        shell(f"am force-stop {PKG}")
        open_app("-a android.intent.action.VIEW", f"-d shoal://app/{package}")
        wait(f"{name}'s pictures", lambda: next((n for n in nodes() if n[0].startswith("Picture 1 of")), None))
        shot(f"{name.lower().replace(' ', '_')}_pictures")

    # A big download, with animations on to see the loading bar move. Stopping the app ends it.
    # Nothing can be read while the sea moves, so the button is found first. Its row is the last of four, and
    # how long each app's newest change is decides whether it fits, so everything is a little smaller here.
    shell("wm density 360")
    shell(f"am force-stop {PKG}")
    open_app()
    button = wait("CuttleTube to be offered", lambda: find("Install", near="CuttleTube"))
    time.sleep(3)
    button = find("Install", near="CuttleTube") or button
    # The sea begins 48 dp under the middle of the home card's button, and is 96 dp high.
    card = wait("the home card's button", lambda: find("Check now") or find("Update all"))
    sea = card[2] + round((24 + 48) * int(re.findall(r"density: (\d+)", shell("wm density"))[-1]) / 160)
    shell("settings put global animator_duration_scale 1")
    shell(f"am force-stop {PKG}")
    open_app()
    shot("sea")
    shell("settings put global animator_duration_scale 5")
    shell(f"input tap 250 {sea}")
    time.sleep(3)
    shot("lap")
    shell("settings put global animator_duration_scale 1")
    shell(f"input tap 250 {sea}")
    # CuttleNotes is the only other app here, so its cuttlefish is a little right of the middle. The tide has settled first.
    time.sleep(16)
    shot("shoal")
    shell(f"input tap 590 {sea}")
    time.sleep(2)
    shot("fish_tapped")
    wait("CuttleNotes' page from its cuttlefish", lambda: find("Version"))
    shell("input keyevent BACK")
    time.sleep(2)
    shell(f"input tap {button[1]} {button[2]}")
    for _ in range(4):
        shot("downloading")
    crashes()

    # Stopped part-way and opened again, it carries on from there. (Nothing can be read while the bar moves.)
    def percent():
        seen = nodes()
        for n in seen:
            if match := re.match(r"Downloading (\d+)%", n[0]):
                return int(match.group(1))
        # The emulator is sometimes on its mobile connection, which Cuttle Apps asks about first.
        if button := find("Download", seen=seen):
            tap(button)
        return None

    def far_enough():
        now = percent()
        return now if now is not None and now >= 40 else None

    shell("settings put global animator_duration_scale 0")
    shell(f"am force-stop {PKG}")
    open_app()
    # On a fast connection it could all arrive between two looks at the screen. This is about 1 MB a second.
    # The emulator sometimes starts without joining its Wi-Fi, and slowed like this its mobile connection all but stops.
    if "Wifi is connected" not in shell("cmd wifi status"):
        shell("svc wifi disable")
        time.sleep(3)
        shell("svc wifi enable")
        time.sleep(20)
    if "Wifi is connected" in shell("cmd wifi status"):
        adb("emu", "network", "speed", "8000")
    else:
        note("No Wi-Fi on this emulator, so its mobile connection keeps its own speed")
    for attempt in range(2):
        newest = newest_tube()
        tap(wait("CuttleTube to be offered again", lambda: find("Install", near="CuttleTube")))
        reached = wait("part of CuttleTube", far_enough, 240)
        shell(f"am force-stop {PKG}")
        open_app()
        button = wait("CuttleTube to be offered once more", lambda: find("Install", near="CuttleTube"))
        shell(f"input tap {button[1]} {button[2]}")
        carried_on = wait("the download to carry on", percent)
        note(f"CuttleTube's download: stopped at {reached}%, carried on at {carried_on}%")
        shot("carried_on")
        if carried_on >= reached:
            break
        # A build of CuttleTube that came out meanwhile is another download. GitHub's list of them can be a few minutes behind.
        end = time.time() + 240
        while not attempt and newest_tube() == newest and time.time() < end:
            time.sleep(15)
        if attempt or newest_tube() == newest:
            fail("the download started again from nothing")
        # A new build is a different file, which rightly starts from nothing.
        note("CuttleTube had a new build in between, so once more")
        shell(f"am force-stop {PKG}")
        open_app()

    # Left on its own, it carries on, then a notification leads back to Android's question.
    shell("input keyevent HOME")
    shell("cmd statusbar expand-notifications")
    for _ in range(2):
        time.sleep(3)
        shot("downloading_away")
    shell("cmd statusbar collapse")
    if "DownloadService" not in shell(f"dumpsys activity services {PKG}"):
        note("The download was already over")
    adb("emu", "network", "speed", "full")
    wait("CuttleTube to be ready to install", lambda: "Ready to install: CuttleTube" in shell("dumpsys notification --noredact"), 240)
    if PKG in shell("dumpsys activity activities | grep -m1 topResumedActivity"):
        fail("Cuttle Apps came to the front by itself")
    shell("cmd statusbar expand-notifications")
    time.sleep(3)
    shot("ready_to_install")
    tap(wait("that notification", lambda: in_shade("Ready to install: CuttleTube")))
    tap(wait("Android's question", lambda: find("Install") if any("Do you want to" in n[0] for n in nodes()) else None))
    if older.exists():
        wait("CuttleTube to be installed", lambda: build_of(TUBE), 120)
        wait("the list to show it", lambda: find("Open", near="CuttleTube"))
    else:
        # A pull request's build isn't signed with the release key, so Android refuses to have both: they share a permission.
        wait("Android's answer about CuttleTube", lambda: any(n[0].startswith("An app signed by someone else") for n in nodes()), 120)
        shot("refused")
    crashes()
    if "DownloadService" in shell(f"dumpsys activity services {PKG}"):
        fail("the download's service is still running")
    adb("uninstall", TUBE)
    shell("wm density reset")
    shell(f"am force-stop {PKG}")

    # The widget: added from Settings, then its button starts the update.
    open_app()
    get_home()
    keep_cuttle_apps()
    tap(find("Settings"))
    tap(scroll_to("Add the widget"))
    shot("adding_widget")
    tap(wait("the launcher's question", lambda: find("Add to home screen") or find("Add to Home screen") or find("Add automatically")))
    adb("uninstall", NOTES)
    install("older/Squill.apk", "-i", PKG)
    before = build_of(NOTES)
    shell(f"am force-stop {PKG}")
    open_app()
    shell("input keyevent HOME")
    wait("the widget to show the update", lambda: on_widget("1 update ready"))
    shot("widget")
    tap(find("Update all"))
    finish_install("Update", before)
    shell("input keyevent HOME")
    wait("the widget to see it's done", lambda: on_widget("All your apps are up to date"))
    shot("widget_done")
    # The launcher may suggest the app too, further down.
    tap(min((n for n in nodes() if n[0] == "CuttleNotes"), key=lambda n: n[2]))
    wait("the widget to open CuttleNotes", lambda: any(n[0].startswith("Allow CuttleNotes") for n in nodes())
         or NOTES in shell("dumpsys activity activities | grep -m1 topResumedActivity"))
    shell("input keyevent HOME")
    tap(min((n for n in nodes() if n[0] == "CuttleFeed"), key=lambda n: n[2]))
    wait("CuttleFeed's page", lambda: find("Source code") or find("Share"))
    shell("input keyevent HOME")

    # The Quick Settings tile, which starts the update.
    tile = f"{PKG}/.widget.UpdateTile"
    adb("uninstall", NOTES)
    install("older/Squill.apk", "-i", PKG)
    before = build_of(NOTES)
    shell(f"am force-stop {PKG}")
    open_app()
    wait("an update for the tile", lambda: find("Update", near="CuttleNotes"))
    # Added last: stopping the app just after adding it leaves Android calling the tile unavailable.
    shell(f"cmd statusbar add-tile {tile}")
    time.sleep(3)
    shell("input keyevent HOME")
    shell("cmd statusbar expand-settings")
    time.sleep(4)
    shot("tile")
    wait("the tile to show the update", lambda: any("1 update ready" in n[0] for n in nodes()), 30)
    shell(f"cmd statusbar click-tile {tile}")
    finish_install("Update", before)

    # Cuttle Apps replacing itself, which closes it. The same build does here.
    shell("cmd notification cancel_all")
    install("apks/CuttleApps.apk", "-r")
    wait("Cuttle Apps to say it was updated", lambda: "Updated Cuttle Apps" in shell("dumpsys notification --noredact"), 40)
    shell("cmd statusbar expand-notifications")
    time.sleep(3)
    shot("updated_itself")
    tap(wait("that notification", lambda: in_shade("Updated Cuttle Apps")))
    wait("Cuttle Apps to open from it", lambda: PKG in shell("dumpsys activity activities | grep -m1 topResumedActivity"), 30)

    # Its own colours, for the app and the widget.
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    for name in "Coral", "Ocean":
        tap(wait("the settings button", lambda: find("Settings")))
        scroll_to("Wallpaper")
        time.sleep(1)
        tap(scroll_to(name))
        time.sleep(1.5)
        shot(f"colours_{name.lower()}")
        shell("input keyevent BACK")
        wait("the list", lambda: find("Settings"))
        time.sleep(1)
        shot(f"home_{name.lower()}")
    shell("cmd uimode night yes")
    time.sleep(3)
    shot("home_ocean_dark")
    shell("input keyevent HOME")
    wait("the widget in those colours", lambda: on_widget("All your apps are up to date") or on_widget("1 update ready"))
    shot("widget_ocean_dark")
    shell("cmd uimode night no")
    open_app()
    tap(wait("the settings button", lambda: find("Settings")))
    tap(scroll_to("Wallpaper"))
    time.sleep(1)
    shell("input keyevent BACK")

    # As wide as a tablet, there's room for two panes.
    shell("wm size 2560x1600")
    shell("wm density 320")
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    wait("what's new beside the list", lambda: find("All") and find("Settings"))
    time.sleep(2)
    shot("wide")
    tap(min((n for n in nodes() if n[0].startswith("CuttleNotes")), key=lambda n: n[1]))
    wait("CuttleNotes' page beside the list", lambda: find("Version") and find("Settings"))
    time.sleep(2)
    shot("wide_app")
    shell("input keyevent BACK")
    wait("what's new again", lambda: find("All") and not find("Version"))
    shell("wm size reset")
    shell("wm density reset")

    # In German, the main screens shouldn't fall back to English.
    shell(f"cmd locale set-app-locales {PKG} --user 0 --locales de")
    shell(f"am force-stop {PKG}")
    open_app()
    wait("the list in German", lambda: find("Einstellungen") and (find("Installiert") or find("Aktuell")))
    time.sleep(2)
    shot("german")
    tap(find("Einstellungen"))
    time.sleep(2)
    shot("german_settings")
    shell(f"cmd locale set-app-locales {PKG} --user 0 --locales ja")
    shell(f"am force-stop {PKG}")
    open_app()
    wait("the list in Japanese", lambda: find("設定"))
    time.sleep(2)
    shot("japanese")
    tap(find("設定"))
    time.sleep(2)
    shot("japanese_settings")
    shell(f"am force-stop {PKG}")
    open_app("-a android.intent.action.VIEW", "-d shoal://checkup")
    wait("the check-up in Japanese", lambda: find("GitHub は応答しています"))
    time.sleep(2)
    shot("japanese_checkup")
    shell(f"cmd locale set-app-locales {PKG} --user 0 --locales ''")

    # What keeps updates away is said on the home screen, until it's put aside.
    shell(f"cmd appops set {PKG} RUN_ANY_IN_BACKGROUND ignore")
    shell(f"am force-stop {PKG}")
    open_app()
    wait("the home screen to say what's wrong", lambda: find("Android blocks Cuttle Apps in the background"))
    shot("home_notice")
    tap(find("See what to do"))
    wait("the check-up", lambda: find("Check-up") and find("Android blocks Cuttle Apps in the background"))
    shell("input keyevent BACK")
    tap(wait("the card again", lambda: find("Not now")))
    wait("the card to go", lambda: (lambda seen: find("Settings", seen=seen) and not find("Not now", seen=seen))(nodes()))
    shell(f"cmd appops set {PKG} RUN_ANY_IN_BACKGROUND allow")

    # The check-up finds what's in the way, and the button for it helps.
    shell(f"cmd appops set {PKG} REQUEST_INSTALL_PACKAGES deny")
    shell(f"am force-stop {PKG}")
    open_app("-a android.intent.action.VIEW", "-d shoal://checkup")
    wait("the check-up to finish", lambda: any("to look at" in n[0] for n in nodes()))
    if not find("Not allowed to install updates"):
        fail("the check-up missed that installing isn't allowed")
    shot("checkup")
    shell(f"cmd appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    shell(f"dumpsys deviceidle whitelist +{PKG}")
    tap(find("Check again"))
    wait("the check-up to notice", lambda: find("Allowed to install updates"))
    time.sleep(2)
    shot("checkup_better")

    # Another colour of the icon, which changes after leaving, then the first one again.
    def launcher_icons():
        found = shell(f"cmd package query-activities --brief -a android.intent.action.MAIN -c android.intent.category.LAUNCHER {PKG}")
        return re.findall(rf"{re.escape(PKG)}/\.(\w+)", found)
    for label, alias in (("Deep sea", "IconDeep"), ("Reef", "MainActivity")):
        # By the activity's own name, as the icon it's usually opened with may be off.
        shell(f"am start -W -n {PKG}/.CuttleActivity -a android.intent.action.VIEW -d shoal://history")
        time.sleep(3)
        shell("input keyevent BACK")
        time.sleep(1.5)
        # The colours above have the same names, so it's the one below "App icon".
        def icon():
            seen = nodes()
            row = find("App icon", seen=seen)
            return row and next((n for n in seen if n[0] == label and n[2] > row[2]), None)
        scroll_to("App icon")
        for _ in range(4):
            if (found := icon()) and found[2] < 2200:
                break
            shell("input swipe 540 1400 540 1000 400")
            time.sleep(1.5)
        tap(wait(f"the {label} icon to pick", icon))
        shot("icons")
        if launcher_icons() == [alias]:
            fail("the icon changed before leaving")
        shell("input keyevent HOME")
        wait(f"only the {label} icon", lambda: launcher_icons() == [alias], 20)
        time.sleep(4)
        shot("icon_changed")
        crashes()

    # Dark, and the hourly check as Android would start it.
    shell("cmd uimode night yes")
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    shot("home_dark")

    run_jobs()
    time.sleep(10)
    crashes()
    worker = shell("logcat -d WM-WorkerWrapper:* WM-WorkerFactory:* '*:S'")
    note(worker)
    # The widget's library keeps a job of its own years ahead that isn't meant to run, so only ours counts.
    if re.search(r"Could not (instantiate|create Worker) io\.github\.shoalapps", worker):
        fail("the hourly check couldn't start")

    waits()

    # What this phone has, saved to a file for the next one. Coral, to see it come back.
    shell(f"am force-stop {PKG}")
    open_app()
    get_home()
    tap(wait("the settings button", lambda: find("Settings")))
    tap(scroll_to("Coral"))
    scroll_to("Bring back your setup")
    tap(find("Save your setup"))
    # Android's own file picker asks where.
    save = wait("somewhere to save it", lambda: find("SAVE") or find("Save"))
    shot("saving_setup")
    tap(save)
    wait("the file to be saved", lambda: find("Saved"))
    shot("saved_setup")

    # A new phone: the file puts the settings back and picks the apps, and setup installs what's picked.
    adb("uninstall", NOTES)
    shell(f"pm clear {PKG}")
    shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    open_app()

    def offered():
        seen = nodes()
        if button := find("No thanks", seen=seen):
            tap(button)
            return None
        return find("Pick your apps", seen=seen) and find("CuttleNotes", seen=seen)
    wait("setup to offer the apps", offered)
    shot("coming_from_another")
    tap(find("Choose the file"))
    tap(wait("the saved file", lambda: next((n for n in nodes() if n[0].startswith("Cuttle Apps setup")), None)))
    wait("the settings to come back", lambda: find("Your settings are back, and the apps you had are picked."))
    time.sleep(2)
    shot("setup_back")
    # Picked by the file; a tap leaves it out, and another picks it again.
    tap(scroll_to("CuttleNotes"))
    scroll_to("Finish")
    for _ in range(4):
        shell("input swipe 540 900 540 1900 400")
    time.sleep(1.5)
    tap(wait("CuttleNotes to pick again", lambda: find("CuttleNotes")))
    shot("picking")
    tap(scroll_to("Install 1 app"))
    finish_install("Install", None)
    shot("picked")

    note(shell("logcat -d -s CuttleApps"))
    note("Everything worked")


def downloads():
    """Leaves a download, looks at its notification, and cancels it there."""
    install("apks/CuttleApps.apk")
    shell(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    open_app()
    get_home()
    offered = wait("CuttleTube to be offered", lambda: find("Install", near="CuttleTube"))
    # Only mobile data can be held back.
    shell("svc wifi disable")
    time.sleep(5)
    tap(offered)

    def under_way():
        seen = nodes()
        # Tapped between two networks, it waits for the next one, then says it's mobile data.
        if button := find("Download", seen=seen) or find("Try again", seen=seen):
            note(f"{button[0]}, after: " + " | ".join(n[0] for n in seen if "%" in n[0] or "onnection" in n[0] or "mobile data" in n[0]))
            tap(button)
        return any((match := re.match(r"Downloading (\d+)%", n[0])) and int(match.group(1)) >= 15 for n in seen)
    wait("part of CuttleTube", under_way, 120)
    # As good as stopped, so there's time to look at the notification.
    note("Slower network: " + adb("emu", "network", "speed", "8000").strip())
    shell("input keyevent HOME")
    shell("cmd notification cancel_all")
    time.sleep(4)
    shot("away")
    shell("cmd statusbar expand-notifications")
    time.sleep(6)
    if button := find("Expand", near="CuttleTube"):
        tap(button)
    shot("progress")
    note("\n".join(line for line in shell(f"dumpsys notification --noredact | grep 'flags=.*' | grep {PKG}").splitlines()[:5]))
    tap(wait("the Cancel button", lambda: find("Cancel"), 30))
    wait("the download's service to stop", lambda: "DownloadService" not in shell(f"dumpsys activity services {PKG}"), 20)
    shell("cmd statusbar collapse")
    adb("emu", "network", "speed", "full")
    open_app()
    wait("CuttleTube to be offered again", lambda: find("Install", near="CuttleTube"))
    shot("cancelled")
    crashes()
    skies()
    readers()
    names()
    new_year()
    note("Everything worked")


def skies():
    """The sea at different hours. Changing the time zone is enough, and doesn't upset the clock."""
    zone = shell("getprop persist.sys.timezone").strip() or "GMT"
    now = int(shell("date -u +%H"))
    for name, hour in ("dawn", 7), ("noon", 12), ("dusk", 18), ("night", 22), ("late_night_dark", 2):
        ahead = (hour - now + 12) % 24 - 12
        # In these names the sign is the other way round: Etc/GMT-3 is three hours ahead.
        shell(f"cmd alarm set-timezone Etc/GMT{-ahead:+d}")
        there = int(shell("date +%H"))
        if there not in (hour, (hour + 1) % 24):
            fail(f"The emulator's clock says {there} o'clock, not {hour}")
        if name.endswith("dark"):
            shell("cmd uimode night yes")
        shell(f"am force-stop {PKG}")
        open_app()
        wait("the list", lambda: find("Settings"))
        time.sleep(2)
        shot("sky_" + name)
    shell("cmd uimode night no")
    shell(f"cmd alarm set-timezone {zone}")
    crashes()


def new_year():
    """Fireworks on New Year's Eve, and a greeting the day after. Last, because it moves the clock."""
    shell("settings put global auto_time 0")
    year = int(shell("date +%Y"))
    # It looks for updates at today's date and then stays open. GitHub's certificate isn't valid yet
    # or any more when the next New Year is months away, and then a look would end in an error instead.
    shell(f"am force-stop {PKG}")
    open_app()
    wait("a look for updates to end well", lambda: {"Check now", "Last checked just now"} <= {n[0] for n in nodes()})
    for name, date in ("eve", f"{year}-12-31 22:00"), ("day", f"{year + 1}-01-01 12:00"):
        seconds = int(shell(f"date -d '{date}' +%s"))
        shell(f"cmd alarm set-time {seconds * 1000}")
        if not shell("date '+%Y-%m-%d'").startswith(date[:10]):
            fail(f"the clock didn't move to {date}")
        # The sky follows the clock once a minute.
        if name == "eve":
            time.sleep(63)
        else:
            wait("the greeting", lambda: find("Happy New Year!"), 90)
        shot("new_year_" + name)
    crashes()


def nameless(screen, seen):
    """Adds to [seen] what can be tapped on this screen but has no words for a screen reader, and what's hard to hit."""
    shell("uiautomator dump /sdcard/ui.xml", timeout=40)
    try:
        root = ET.fromstring(shell("cat /sdcard/ui.xml").strip())
    except ET.ParseError:
        fail(f"couldn't read what's on {screen}")
    dp = int(re.findall(r"\d+", shell("wm density"))[-1]) / 160
    tall = int(re.findall(r"\d+", shell("wm size"))[-1])
    looked = 0
    for node in root.iter("node"):
        if node.get("package") != PKG or "true" not in (node.get("clickable"), node.get("checkable"), node.get("long-clickable")):
            continue
        looked += 1
        left, top, right, bottom = (int(n) for n in re.findall(r"-?\d+", node.get("bounds")))
        words = [w for n in node.iter("node") for w in (n.get("text"), n.get("content-desc")) if w]
        where = f"{screen}: {node.get('class').split('.')[-1]} at {left},{top} {right - left}x{bottom - top}"
        small = min(right - left, bottom - top) < 47 * dp
        # Something half scrolled away looks smaller than it is, and its words may be out of sight.
        if bottom >= tall - 2 or small and (top < 300 or bottom > tall - 200):
            continue
        if not words:
            seen["nameless"].append(where)
        elif small:
            seen["small"].append(f"{where}, {words[0]}, {(right - left) / dp:.0f}x{(bottom - top) / dp:.0f} dp")
    if not looked:
        fail(f"nothing to tap on {screen}")


def names():
    """Goes through the screens the way TalkBack would, looking for what it couldn't read out."""
    seen = {"nameless": [], "small": []}
    for screen, link, pages in ("home", None, 2), ("app", f"app/{TUBE}", 4), ("accounts", "accounts", 3), ("history", "history", 1), ("changes", "changes", 2), ("checkup", "checkup", 2), ("settings", None, 7):
        shell(f"am force-stop {PKG}")
        open_app(*(["-a android.intent.action.VIEW", f"-d shoal://{link}"] if link else []))
        if screen == "settings":
            tap(wait("the settings button", lambda: find("Settings")))
        time.sleep(3)
        for page in range(pages):
            nameless(f"{screen} {page + 1}", seen)
            shell("input swipe 540 1800 540 700 500")
            time.sleep(1)
    for problem in dict.fromkeys(seen["small"]):
        note(f"Small: {problem}")
    for problem in dict.fromkeys(seen["nameless"]):
        note(f"Nameless: {problem}")
    if seen["nameless"]:
        fail("some buttons have no name for a screen reader")


def readers():
    """The main screens with Android's largest text, and from right to left in Arabic."""
    shell("svc wifi enable")
    shell("settings put system font_scale 2.0")
    shell(f"am force-stop {PKG}")
    open_app()
    wait("the list in large text", lambda: find("Settings"))
    time.sleep(2)
    shot("large_home")
    shell("input swipe 540 1700 540 700 400")
    time.sleep(1)
    shot("large_home_more")
    for host in "app/" + TUBE, "checkup", "changes":
        shell(f"am force-stop {PKG}")
        open_app("-a android.intent.action.VIEW", f"-d shoal://{host}")
        time.sleep(4)
        shot(f"large_{host.split('/')[0]}")
        shell("input swipe 540 1700 540 700 400")
        time.sleep(1)
        shot(f"large_{host.split('/')[0]}_more")
        crashes()
    shell(f"am force-stop {PKG}")
    open_app()
    tap(wait("the settings button", lambda: find("Settings")))
    time.sleep(2)
    for part in range(4):
        shot(f"large_settings_{part}")
        shell("input swipe 540 1900 540 500 500")
        time.sleep(1)
    shell("settings put system font_scale 1.0")
    shell(f"cmd locale set-app-locales {PKG} --user 0 --locales ar")
    shell(f"am force-stop {PKG}")
    open_app()
    wait("the list in Arabic", lambda: find("الإعدادات"))
    time.sleep(2)
    shot("arabic")
    tap(find("الإعدادات"))
    time.sleep(2)
    shot("arabic_settings")
    shell(f"am force-stop {PKG}")
    open_app("-a android.intent.action.VIEW", f"-d shoal://app/{TUBE}")
    time.sleep(4)
    shot("arabic_app")
    crashes()
    shell(f"cmd locale set-app-locales {PKG} --user 0 --locales ''")


def old():
    """The oldest Android there is an app for: every screen, and an install with Android's question."""
    install("apks/CuttleApps.apk")
    shell(f"appops set {PKG} REQUEST_INSTALL_PACKAGES allow")
    open_app()
    shot("setup")
    get_home()
    wait("CuttleNotes to be offered", lambda: find("Install", near="CuttleNotes"))
    time.sleep(3)
    shot("home")
    for host, words in (("history", "Update history"), ("accounts", "YouTube"), ("changes", "Search every change"), ("checkup", "Check again")):
        shell(f"am force-stop {PKG}")
        open_app("-a android.intent.action.VIEW", f"-d shoal://{host}")
        wait(host, lambda: any(n[0].startswith(words) for n in nodes()))
        time.sleep(3)
        shot(host)
        crashes()
    shell(f"am force-stop {PKG}")
    open_app()
    tap(wait("the settings button", lambda: find("Settings")))
    wait("Settings", lambda: any(n[0].startswith("Install with") for n in nodes()))
    shot("settings")
    for _ in range(4):
        shell("input swipe 540 1700 540 700 400")
        time.sleep(1)
    shot("settings_end")
    crashes()
    shell("input keyevent BACK")
    tap(wait("CuttleNotes in the list", lambda: next((n for n in nodes() if n[0].startswith("CuttleNotes")), None)))
    wait("CuttleNotes' page", lambda: find("Version"))
    time.sleep(2)
    shot("app_page")
    tap(wait("the button to share it", lambda: find("Share")))
    wait("its code", lambda: find("Send the link"))
    shot("share")
    shell("input keyevent BACK")
    time.sleep(1.5)
    tap(wait("its button", lambda: find("Install")))
    asked = False

    def installed():
        nonlocal asked
        if build := build_of(NOTES):
            return build
        seen = nodes()
        if button := find("Download", seen=seen):
            tap(button)
        elif any("Do you want to" in n[0] for n in seen):
            # The first time it's turned down, which should leave a way to try again.
            answer = "install" if asked else "cancel"
            if button := next((n for n in seen if n[0].lower() == answer), None):
                if not asked:
                    shot("android_asks")
                else:
                    # Someone reading it first. The question fills the screen here, as if Cuttle Apps was left.
                    time.sleep(5)
                tap(button)
                if not asked:
                    tap(wait("a way to try again", lambda: find("Try again")))
                asked = True
        return None
    note(f"CuttleNotes: None -> {wait('CuttleNotes to install', installed, 240)}")
    wait("its page to say so", lambda: find("Open"))
    shot("installed")
    crashes()
    note("Everything worked")


if __name__ == "__main__":
    part = sys.argv[1] if len(sys.argv) > 1 else "all"
    # A slow emulator's launcher freezes now and then, and Android's message about it covers everything.
    shell("settings put global hide_error_dialogs 1")
    if part == "waits":
        install("apks/CuttleApps.apk")
        waits(screen_off=True)
        charging()
        daily()
        on_break()
        note("Everything worked")
    else:
        {"downloads": downloads, "old": old, "all": main}[part]()
