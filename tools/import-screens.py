#!/usr/bin/env python3
"""Brings the website's drawings of the apps' screens into Cuttle Apps, which draws them in the phone's own colours.

    python3 tools/import-screens.py path/to/cuttleapps.github.io

scripts/draw-screens.py there makes them. The status bar is left out, because Cuttle Apps draws the phone's own
one, and so is anything else that depends on when they're looked at: "{date}" becomes today's date.
"""
import importlib.util
import re
import sys
from pathlib import Path

OUT = Path(__file__).resolve().parent.parent / "app/src/main/assets/screens"


def main(site):
    spec = importlib.util.spec_from_file_location("draw_screens", site / "scripts/draw-screens.py")
    drawings = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(drawings)
    drawings.status = lambda: ""

    OUT.mkdir(parents=True, exist_ok=True)
    used = set()
    for name, (function, _) in drawings.SCREENS.items():
        body = drawings.tidy(function()).replace("2 January 2027", "{date}")
        used |= set(re.findall(r'href="#([\w-]+)"', body))
        body = drawings.r(0, 0, drawings.W, drawings.H, 0, "f") + body
        (OUT / f"{name}.svg").write_text(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {drawings.W} {drawings.H}">{body}</svg>\n', encoding="utf-8")

    page = (site / "index.html").read_text(encoding="utf-8")
    symbols = []
    for name in sorted(used):
        # An icon is a symbol with paths on a 24 unit grid; the cuttlefish and the cookie are single paths.
        found = re.search(rf'<symbol id="{name}".*?</symbol>|<path id="{name}"[^>]*/>', page, re.S)
        symbols.append(found[0] if found else sys.exit(f"The site has no drawing named {name}"))
    (OUT / "symbols.svg").write_text('<svg xmlns="http://www.w3.org/2000/svg">' + "\n".join(symbols) + "</svg>\n", encoding="utf-8")
    print(f"{len(drawings.SCREENS)} screens, {len(symbols)} symbols")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
