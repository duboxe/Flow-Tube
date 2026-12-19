#!/usr/bin/env bash
# Flow Tube - experimental native Cobalt engine build (not a production APK).
# Use Linux with Chromium depot_tools, Android toolchains and ample RAM/disk.
set -euo pipefail

COBALT_REF="5207ad9d43b575d5f7f8aa5ff3642b4345810d0d"
WORKDIR="$HOME/flow-tube-cobalt-native"
PROJECT_ROOT="$(cd "$(dirname "$0")/.." && pwd)"

if ! command -v gclient >/dev/null || ! command -v autoninja >/dev/null; then
  echo "ERROR: Chromium depot_tools (gclient + autoninja) missing in PATH." >&2
  exit 2
fi

mkdir -p "$WORKDIR"
cd "$WORKDIR"
if [ ! -f .gclient ]; then
  gclient config --name=src https://github.com/youtube/cobalt.git
  printf "\ntarget_os = ['android']\n" >> .gclient
fi
gclient sync --revision "src@$COBALT_REF" --nohooks --shallow --no-history --force
gclient runhooks
cd "$WORKDIR/src"

# Minimal identity override for a separate experiment package.
# Launcher assets and updater behavior still require review and integration.
python3 - <<'PY'
from pathlib import Path
p = Path("cobalt/android/BUILD.gn")
s = p.read_text()
old = '"manifest_package=dev.cobalt.coat"'
new = '"manifest_package=br.com.duboxetv.flowtube.cobalt"'
if old not in s and new not in s:
    raise SystemExit("Cobalt package definition changed; review required.")
p.write_text(s.replace(old, new))
p = Path("cobalt/shell/android/shell_apk/AndroidManifest.xml.jinja2")
s = p.read_text()
old = "{% block application_label %}Cobalt Shell{% endblock %}"
new = "{% block application_label %}Flow Tube Cobalt Experimento{% endblock %}"
if old not in s and new not in s:
    raise SystemExit("Cobalt app label definition changed; review required.")
p.write_text(s.replace(old, new))
PY

cobalt/build/gn.py -p android-arm64 -C qa --no-rbe
autoninja -C out/android-arm64_qa cobalt/android:cobalt_apk

mkdir -p "$PROJECT_ROOT/cobalt-experimental-output"
find out/android-arm64_qa -type f -name '*.apk' -path '*/apks/*' \
  -exec cp -v {} "$PROJECT_ROOT/cobalt-experimental-output/" \;

echo "Experimental APK output: $PROJECT_ROOT/cobalt-experimental-output"
echo "This does NOT yet contain full Flow Tube branding, tested login, or verified update policy."
