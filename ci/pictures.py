#!/usr/bin/env python3
"""
Takes pictures of the newest CuttleNotes and CuttleFeed for their pages in Cuttle Apps. Nothing is checked:
a step that doesn't work is noted in shots/log.txt, and the next picture is tried.

Choose from the ci-pictures branch, make them 540 wide and put them in app/src/main/res/drawable-nodpi.
"""
import re
import subprocess
import tempfile
import time
import xml.etree.ElementTree as ET
from pathlib import Path

NOTES = "io.github.shoalapps.squill"
FEED = "io.github.shoalapps.blobfish"
SHOTS = Path("shots")
SHOTS.mkdir(exist_ok=True)
log = (SHOTS / "log.txt").open("w")
taken = 0

# A made-up student's notes, which link to each other for the graph.
VAULT = {
    "Science revision": "---\npinned: true\ncolour: blue\n---\n# Science revision\n\n- [x] [[Cells]]\n- [x] [[Photosynthesis]]\n- [ ] [[Forces]]\n- [ ] [[The water cycle]]\n\nTest on **Friday**. #science\n",
    "Photosynthesis": "---\ncolour: green\n---\n# Photosynthesis\n\nPlants make their own food from **light**, water and carbon dioxide. It happens in the chloroplasts of their [[Cells]].\n\n> Carbon dioxide + water → glucose + oxygen\n\n## What speeds it up\n\n- More light\n- More carbon dioxide\n- Warmth, up to a point\n\n## To do\n\n- [x] Draw a leaf\n- [ ] Learn the equation\n- [ ] Ask about limiting factors\n\nSee also [[The water cycle]]. #science\n",
    "Cells": "# Cells\n\nPlant cells have a wall, a vacuole and chloroplasts. Animal cells don't.\n\nUsed in [[Photosynthesis]]. #science\n",
    "Forces": "# Forces\n\nForce = mass × acceleration. Measured in newtons. #science\n\nSee [[Rocket project]].\n",
    "The water cycle": "# The water cycle\n\n1. Evaporation\n2. Condensation\n3. Rain\n4. Back to the [[Coral reefs|sea]]\n\n#geography\n",
    "Coral reefs": "# Coral reefs\n\nHome to a quarter of all sea life, on less than 1% of the sea floor.\n\nPart of [[Sea project]]. #geography\n",
    "Cuttlefish": "---\ncolour: purple\n---\n# Cuttlefish\n\n- Three hearts\n- Blue-green blood\n- Change colour in under a second\n\nFor the [[Sea project]].\n",
    "Sea project": "---\npinned: true\ncolour: teal\n---\n# Sea project\n\n- [x] Pick an animal: [[Cuttlefish]]\n- [x] Read about [[Coral reefs]]\n- [ ] Make the poster\n- [ ] Practise the talk\n",
    "Rocket project": "# Rocket project\n\nA bottle, a cork and a bicycle pump. How does the angle change how far it goes?\n\n[[Forces]]\n",
    "Shopping": "---\ncolour: yellow\n---\n# Shopping\n\n- [x] Milk\n- [ ] Bread\n- [ ] Felt-tip pens\n- [ ] Card for the poster\n",
}


def note(words):
    print(words, flush=True)
    log.write(words + "\n")
    log.flush()


def adb(*args):
    r = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=120)
    return (r.stdout + r.stderr).strip()


def shell(command):
    return adb("shell", command)


def nodes():
    shell("uiautomator dump /sdcard/ui.xml")
    try:
        root = ET.fromstring(shell("cat /sdcard/ui.xml"))
    except ET.ParseError:
        return []
    found = []
    for node in root.iter("node"):
        x1, y1, x2, y2 = map(int, re.findall(r"-?\d+", node.get("bounds", "[0,0][0,0]")))
        found += [(words, (x1 + x2) // 2, (y1 + y2) // 2) for words in (node.get("text"), node.get("content-desc")) if words]
    return found


def tap(words, seconds=12, last=False):
    """Taps what says this, if it turns up."""
    end = time.time() + seconds
    while time.time() < end:
        if found := [n for n in nodes() if n[0] == words]:
            _, x, y = found[-1 if last else 0]
            shell(f"input tap {x} {y}")
            time.sleep(2)
            return True
        time.sleep(1)
    note(f"No {words}: " + " | ".join(n[0][:60] for n in nodes()))
    return False


def write(words):
    shell(f"input text '{words.replace(' ', '%s')}'")
    time.sleep(1)


def shot(name):
    global taken
    taken += 1
    with (SHOTS / f"{taken:02d}_{name}.png").open("wb") as out:
        subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=out, timeout=60)
    note(f"{taken:02d} {name}: " + " | ".join(n[0][:60] for n in nodes()))


def launch(pkg, *extra):
    shell(f"am force-stop {pkg}")
    shell(" ".join(["am start -W", *extra]) if extra else f"monkey -p {pkg} -c android.intent.category.LAUNCHER 1")
    time.sleep(6)


def clear_away(*words):
    """Whatever comes up by itself over a new app."""
    for _ in range(4):
        seen = nodes()
        if not (found := next((n for n in seen if n[0] in words), None)):
            return
        shell(f"input tap {found[1]} {found[2]}")
        time.sleep(2)


def notes():
    launch(NOTES)
    clear_away("Skip", "No thanks", "Let's dive in", "Done")
    shell(f"am force-stop {NOTES}")
    vault = f"/data/data/{NOTES}/files/vault"
    owner = shell(f"stat -c %u:%g {vault}")
    note(f"The vault is {owner}'s: " + shell(f"ls {vault}"))
    shell(f"rm -f {vault}/*.md")
    with tempfile.TemporaryDirectory() as folder:
        for name, words in reversed(VAULT.items()):
            file = Path(folder) / f"{name}.md"
            file.write_text(words)
            adb("push", str(file), "/data/local/tmp/note.md")
            shell(f"cp /data/local/tmp/note.md '{vault}/{name}.md'")
            time.sleep(1.1)
    shell(f"chown -R {owner} {vault}; restorecon -R {vault}")
    launch(NOTES)
    clear_away("Skip", "No thanks", "Let's dive in", "Done")
    shot("notes")
    tap("Photosynthesis")
    shot("note")
    launch(NOTES)
    tap("Graph", last=True)
    time.sleep(8)
    shot("graph")
    tap("Reminders", last=True)
    for words in "Hand in the poster", "Water the plants":
        tap("Jot down") and tap("Reminder") and (write(words), tap("Save"))
    shot("reminders")
    launch(NOTES)
    tap("New", last=True)
    shot("new")
    tap("From a template")
    shot("templates")


def feed():
    launch(FEED)
    clear_away("Let's dive in", "No thanks", "Skip")
    shot("feed_first")
    tap("Feeds")
    shot("feeds")
    tap("RSS")
    for address in "https://www.nasa.gov/feed/", "https://apod.nasa.gov/apod.rss", "https://www.sciencedaily.com/rss/top/science.xml":
        if tap("Website or feed address"):
            write(address)
            tap("Add feed")
            time.sleep(6)
    shot("rss_feeds")
    if tap("Find podcasts") and tap("Podcast name"):
        write("nasa")
        tap("Search", last=True)
        time.sleep(8)
        shot("podcasts")
    launch(FEED)
    tap("RSS")
    time.sleep(6)
    shot("rss")
    if article := next((n for n in nodes() if len(n[0]) > 35 and 600 < n[2] < 1900), None):
        shell(f"input tap {article[1]} {article[2]}")
        time.sleep(8)
        shot("article")
    launch(FEED, f"-a android.intent.action.VIEW -d https://bsky.app/profile/nasa.gov {FEED}")
    time.sleep(8)
    shot("profile")
    launch(FEED)
    tap("Lemmy")
    time.sleep(8)
    shot("lemmy")
    tap("All")
    time.sleep(8)
    shot("all")
    tap("Search", last=True)
    time.sleep(5)
    shot("search")


if __name__ == "__main__":
    shell("settings put global hide_error_dialogs 1")
    adb("root")
    time.sleep(5)
    adb("wait-for-device")
    # The clock and full bars that pictures of apps always have.
    shell("settings put global sysui_demo_allowed 1")
    for command in "enter", "clock -e hhmm 1000", "network -e wifi show -e level 4 -e fully true", "network -e mobile show -e level 4 -e datatype none", "battery -e level 100 -e plugged false", "notifications -e visible false":
        shell(f"am broadcast -a com.android.systemui.demo -e command {command}")
    shell("cmd uimode night no")
    for pkg, apk, pictures in (NOTES, "CuttleNotes.apk", notes), (FEED, "CuttleFeed.apk", feed):
        note(adb("install", f"latest/{apk}"))
        shell(f"pm grant {pkg} android.permission.POST_NOTIFICATIONS")
        try:
            pictures()
        except Exception as e:
            note(f"{pkg}: {e!r}")
