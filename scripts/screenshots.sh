#!/usr/bin/env bash
# Store screenshots of Notes, run on an emulator by .github/workflows/screenshots.yml:
#   bash scripts/screenshots.sh path/to/app.apk
# Writes a few made-up notes as Markdown files into Documents/Notes on the emulator (in
# notebooks, some pinned, coloured or checklists), picks that folder in Android's folder picker
# as a person would, then walks through the tabs and a couple of notes, saving each screen as a
# PNG in $RUNNER_TEMP/shots. The folder picker itself isn't pictured. Steps that don't work are
# skipped with a warning.
set -u
APK=$1
OUT=${RUNNER_TEMP:-/tmp}/shots
mkdir -p "$OUT"
DUMP=/sdcard/ui.xml
N=0

# Prints the centre of an on-screen element as "x y". Ways to name it:
#   find_node TEXT                    text or description is exactly TEXT (the first one)
#   find_node containing TEXT         text contains TEXT
#   find_node last TEXT               the last element that is exactly TEXT
#   find_node below ANCHOR TEXT       the first TEXT lower on screen than ANCHOR
#   find_node matching REGEX          text or description matches REGEX, ignoring case
# A screen that is still animating can make the dump fail, so it tries three times.
find_node() {
  local try
  for try in 1 2 3; do
    if adb shell uiautomator dump "$DUMP" > /dev/null 2>&1 && adb exec-out cat "$DUMP" > "$OUT/ui.xml" 2> /dev/null; then
      python3 - "$OUT/ui.xml" "$@" <<'PY' && return 0
import re, sys, xml.etree.ElementTree as ET
args = sys.argv[2:]
mode = args[0] if args[0] in ("containing", "last", "below", "matching") and len(args) > 1 else "exact"
if mode != "exact":
    args = args[1:]
try:
    nodes = list(ET.parse(sys.argv[1]).iter("node"))
except ET.ParseError:
    sys.exit(1)
def box(n):
    m = re.findall(r"\d+", n.get("bounds", ""))
    return tuple(map(int, m)) if len(m) == 4 else None
def named(n, t):
    return t in (n.get("text"), n.get("content-desc"))
hits = []
floor = -1
if mode == "below":
    anchor = next((box(n) for n in nodes if named(n, args[0]) and box(n)), None)
    if anchor is None:
        sys.exit(1)
    floor, args = anchor[3], args[1:]
for n in nodes:
    b = box(n)
    if not b or b[1] < floor:
        continue
    if mode == "matching":
        hit = any(re.search(args[0], v or "", re.I) for v in (n.get("text"), n.get("content-desc")))
    elif mode == "containing":
        hit = args[0] in (n.get("text") or "")
    else:
        hit = named(n, args[0])
    if hit:
        hits.append(b)
if not hits:
    sys.exit(1)
x1, y1, x2, y2 = hits[-1] if mode == "last" else hits[0]
print((x1 + x2) // 2, (y1 + y2) // 2)
PY
    fi
    sleep 1
  done
  return 1
}

# Scrolls down until find_node's arguments are on screen (up to eight swipes).
scroll_to() {
  local i
  for i in 1 2 3 4 5 6 7 8; do
    find_node "$@" > /dev/null && return 0
    adb shell input swipe 540 1700 540 900 400
    sleep 1
  done
  echo "::warning title=Screenshots::Couldn't find \"$*\" after scrolling."
  return 1
}

# Taps what find_node finds; says so either way.
tap() {
  local at
  if at=$(find_node "$@"); then
    adb shell input tap $at
    echo "Tapped: $*"
    return 0
  fi
  echo "::warning title=Screenshots::Couldn't find \"$*\" on screen; skipped that step."
  return 1
}

# Saves the screen as the next numbered picture, named after what it shows.
shot() {
  demo_mode # again each time: once at the start doesn't always stick
  sleep 1
  N=$((N + 1))
  local file
  file=$(printf '%s/%02d-%s.png' "$OUT" "$N" "$1")
  adb exec-out screencap -p > "$file"
  echo "Saved $(basename "$file")"
}

# A tidy status bar, as in store pictures: full battery and signal, no notification icons. The
# clock is left real, so it agrees with any time the app shows.
demo_mode() {
  adb shell settings put global sysui_demo_allowed 1
  adb shell am broadcast -a com.android.systemui.demo -e command enter > /dev/null
  adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false > /dev/null
  adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 > /dev/null
  adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile show -e datatype none -e level 4 > /dev/null
  adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false > /dev/null
}

# Grants every runtime permission the app asks for, so no permission prompts get in the way.
grant_all() {
  for p in $(adb shell dumpsys package "$1" | sed -n '/requested permissions:/,/install permissions:/p' | grep -o 'android\.permission\.[A-Z_]*\|com\.android\.voicemail\.permission\.[A-Z_]*' | sort -u); do
    adb shell pm grant "$1" "$p" > /dev/null 2>&1 || true
  done
}

# Presses keys in order, each found by the label it shows (the last match, since a display above
# the keys can show the same text).
press() {
  local k
  for k in "$@"; do tap last "$k" > /dev/null || echo "::warning title=Screenshots::No key \"$k\"."; done
}
# Puts the keyboard away if one is showing (Back would otherwise leave the screen).
hide_keyboard() {
  if adb shell dumpsys input_method | grep -q "mInputShown=true"; then
    adb shell input keyevent KEYCODE_BACK
    sleep 1
  fi
}

PKG=app.slate.notes
NOTES=/sdcard/Documents/Notes
SRC=$(mktemp -d)

# One note: path inside the notes folder, then its text (front matter included).
note() { mkdir -p "$SRC/$(dirname "$1")"; cat > "$SRC/$1"; }
note "Personal/Packing for the coast.md" <<'MD'
---
pinned: true
color: yellow
---
- [x] Rain jacket
- [x] Hiking boots
- [ ] Binoculars
- [ ] Tide table
- [ ] Thermos
- [ ] Camera charger
MD
note "Personal/Gift ideas.md" <<'MD'
---
color: pink
---
**Maya** – a pottery class, or the blue glaze mug from the market

**Sam** – new bike lights

**Mom** – framed photo from the lake trip
MD
note "Recipes/Lemon pasta.md" <<'MD'
---
color: green
---
A weeknight favourite. Serves 2.

## You need
- 200 g spaghetti
- 1 lemon, zest and juice
- 40 g butter
- Parmesan and black pepper

## Method
1. Cook the pasta; keep a cup of the water.
2. Melt the butter with the zest, add the juice and a splash of the water.
3. Toss in the pasta and cheese until **glossy**. Pepper to finish.
MD
note "Recipes/Weekly shop.md" <<'MD'
- [ ] Lemons
- [ ] Spaghetti
- [x] Oat milk
- [ ] Coffee beans
- [ ] Basil
MD
note "Work/Project kickoff.md" <<'MD'
---
pinned: true
color: blue
reminder: 2030-01-08T09:30
---
Agenda for Thursday

- Goals for the quarter
- Who owns what
- *First milestone:* the end of the month

Bring the printed timeline.
MD
note "Work/Ideas.md" <<'MD'
---
color: teal
---
A shared calendar for the team's days off. Fewer meetings on Fridays. A quiet room on the third floor.
MD
note "Books to read.md" <<'MD'
- [ ] The Overstory
- [x] Piranesi
- [ ] A Psalm for the Wild-Built
- [ ] Braiding Sweetgrass
MD
note "Wi-Fi at the cabin.md" <<'MD'
---
color: purple
---
Network: *Pinecone*
The router is behind the bookshelf.
MD

# Shared storage won't let the shell create documents, so they're written underneath it with
# root, owned as Android's own storage files are.
adb root > /dev/null 2>&1; sleep 3; adb wait-for-device
DATA=/data/media/0/Documents/Notes
adb shell mkdir -p "$DATA"
adb push "$SRC/." "$DATA/" > /dev/null || echo "::warning::Couldn't copy the notes."
adb shell "chown -R media_rw:media_rw /data/media/0/Documents && find /data/media/0/Documents -type d -exec chmod 0771 {} + && find $DATA -type f -exec chmod 0660 {} +"
adb shell ls -R "$NOTES" | head -30

adb install "$APK" || { echo "::error::Couldn't install the APK."; exit 1; }
# Gesture navigation, as on a phone set up today.
adb shell cmd overlay enable-exclusive --category com.android.internal.systemui.navbar.gestural
grant_all "$PKG"
adb shell am start -W -n "$PKG/.MainActivity" > /dev/null
sleep 6

# Android's folder picker: find Documents › Notes on the phone's storage and allow it.
pick_folder() {
  tap "Choose folder" || return 1
  sleep 4
  if ! find_node Notes > /dev/null; then
    if ! find_node Documents > /dev/null; then
      tap matching "show roots|navigate up|menu" && sleep 2
      tap matching "sdk_gphone|internal storage|^android sdk|^emulator" && sleep 3
    fi
    tap Documents && sleep 3
  fi
  tap Notes && sleep 3
  tap matching "^use this folder$" && sleep 3
  tap matching "^allow$" && sleep 6
}
pick_folder || echo "::warning::Couldn't pick the notes folder."

shot notes
if tap Lists; then sleep 3; shot lists; fi
if tap Organize; then sleep 3; shot organize; fi
tap Notes && sleep 3
tap Recipes && sleep 3   # the notebook chip, so the note is on screen
if tap "Lemon pasta"; then
  sleep 3
  hide_keyboard
  tap "Show formatted" && sleep 2   # the eye button: the note as it reads, not its Markdown
  shot note
  adb shell input keyevent KEYCODE_BACK
  sleep 2
fi
tap All && sleep 2
if tap "Packing for the coast"; then
  sleep 3
  hide_keyboard
  shot checklist
  adb shell input keyevent KEYCODE_BACK
  sleep 2
fi

adb shell cmd uimode night yes
sleep 3
adb shell am force-stop "$PKG"
adb shell am start -W -n "$PKG/.MainActivity" > /dev/null
sleep 5
tap Notes && sleep 2
shot notes-dark
adb shell cmd uimode night no

ls -la "$OUT"/*.png
