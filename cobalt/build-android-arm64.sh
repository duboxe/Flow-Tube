#!/usr/bin/env bash
# Flow Tube - experimental native Cobalt engine build (not a production APK).
# Use Linux with Chromium depot_tools, Android toolchains and ample RAM/disk.
set -euo pipefail

COBALT_REF="5207ad9d43b575d5f7f8aa5ff3642b4345810d0d"
WORKDIR="$HOME/flow-tube-cobalt-native"
PROJECT_ROOT="$(cd "$(dirname "$0")/../.." && pwd)"
OUTPUT_DIR="$PROJECT_ROOT/cobalt-experimental-output"

if [[ "${1:-}" == "--preflight" ]]; then
  echo "Flow Tube Cobalt native build preflight"
  echo "Operating system: $(uname -s)"
  echo "Work directory: $WORKDIR"
  for tool in git python3 gclient gn autoninja java curl; do
    if command -v "$tool" >/dev/null 2>&1; then
      echo "OK: $tool"
    else
      echo "MISSING: $tool"
    fi
  done
  df -h "$HOME" | tail -n 1
  echo "Cobalt native builds require large amounts of disk/RAM and may need compatible Linux toolchains."
  exit 0
fi

if [[ "$(uname -s)" != "Linux" ]]; then
  echo "ERROR: this experimental build script requires Linux." >&2
  exit 2
fi

if ! command -v gclient >/dev/null || ! command -v autoninja >/dev/null || ! command -v gn >/dev/null; then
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

# Apply Flow Tube branding to Cobalt's native Android resources.
# These images are owned by the Flow Tube project, not TizenTube.
BRAND_BASE="https://raw.githubusercontent.com/duboxe/Flow-Tube/main"
curl --fail --location --retry 3 --output /tmp/flow-tube-icon.png "$BRAND_BASE/Flow_Tube_icone_original.png"
curl --fail --location --retry 3 --output /tmp/flow-tube-banner.png "$BRAND_BASE/Flow_Tube_banner_original.png"
test -s /tmp/flow-tube-icon.png && test -s /tmp/flow-tube-banner.png
for mipmap in hdpi mdpi xhdpi xxhdpi; do
  dst="cobalt/shell/android/java/res/mipmap-${mipmap}/ic_app.png"
  if [[ -f "$dst" ]]; then cp /tmp/flow-tube-icon.png "$dst"; fi
done
cp /tmp/flow-tube-banner.png cobalt/shell/android/java/res/drawable-xhdpi/app_banner.png
# Cobalt's built-in logo image is part of its startup assets; replace with our icon.
cp /tmp/flow-tube-icon.png cobalt/android/apk/app/src/app/assets/web/cobalt_logo_1024.png

cobalt/build/gn.py -p android-arm64 -C qa --no-rbe
autoninja -C out/android-arm64_qa cobalt/android:cobalt_apk

mkdir -p "$OUTPUT_DIR"
find out/android-arm64_qa -type f -name '*.apk' -path '*/apks/*' \
  -exec cp -v {} "$OUTPUT_DIR/" \;

echo "Experimental APK output: $OUTPUT_DIR"
if ! find "$OUTPUT_DIR" -maxdepth 1 -name '*.apk' -print -quit | grep -q .; then
  echo "ERROR: GN/Ninja returned, but no APK was found. Check output paths." >&2
  exit 1
fi
echo "This does NOT yet contain full Flow Tube branding, tested login, or verified update policy."
