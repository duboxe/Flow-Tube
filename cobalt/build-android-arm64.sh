#!/usr/bin/env bash
# Flow Tube - experimental native Cobalt engine build (not a production APK).
# Use Linux with Chromium depot_tools, Android toolchains and ample RAM/disk.
set -euo pipefail

COBALT_REF="5207ad9d43b575d5f7f8aa5ff3642b4345810d0d"
WORKDIR="$HOME/flow-tube-cobalt-native"
# Lower concurrency to reduce out-of-memory failures on consumer WSL machines.
COBALT_JOBS="${FLOW_COBALT_JOBS:-2}"
# --arm32 builds for older Android TV boxes; --arm64 remains the default.
case "${1:-}" in
  --arm32) PLATFORM="android-arm" ;;
  --arm64|--preflight|"") PLATFORM="android-arm64" ;;
  *) echo "Usage: $0 [--preflight|--arm32|--arm64]" >&2; exit 2 ;;
esac
CONFIG="qa"
OUT_PATH="out/${PLATFORM}_${CONFIG}"
PROJECT_ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
OUTPUT_DIR="$PROJECT_ROOT/cobalt-experimental-output"

if [[ "${1:-}" == "--preflight" ]]; then
  echo "Flow Tube Cobalt native build preflight"
  echo "Operating system: $(uname -s)"
  echo "Work directory: $WORKDIR"
  for tool in git python3 gclient gn autoninja java gperf; do
    if command -v "$tool" >/dev/null 2>&1; then
      echo "OK: $tool"
    else
      echo "MISSING: $tool"
    fi
  done
  df -h "$HOME" | tail -n 1
  echo "Parallel build jobs: $COBALT_JOBS (override with FLOW_COBALT_JOBS)."
  echo "Selected target: $PLATFORM"
  echo "IMPORTANT: df shows Linux virtual filesystem, not necessarily Windows physical free space."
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

# Fail fast on missing branding instead of wasting another long source download.
if [[ ! -s "$PROJECT_ROOT/Flow_Tube_icone_original.png" || ! -s "$PROJECT_ROOT/Flow_Tube_banner_original.png" ]]; then
  echo "ERROR: Flow Tube images missing from $PROJECT_ROOT" >&2
  echo 'Check: ls -lh Flow_Tube_*png' >&2
  exit 2
fi
python3 "$PROJECT_ROOT/cobalt/check-identity.py"

if ! command -v gperf >/dev/null 2>&1; then
  echo "ERROR: gperf is required by Chromium/Cobalt native builds." >&2
  echo "Install it in Ubuntu with: sudo apt install -y gperf" >&2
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
# A partially recovered checkout may have source files but no git metadata.
# Do not package such a tree or silently report success.
if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  echo "ERROR: Cobalt checkout lacks Git metadata; sync did not produce a valid source tree." >&2
  echo "Inspect $WORKDIR/_bad_scm before retrying sync. Do NOT delete it blindly." >&2
  exit 2
fi
if ! git log -1 --format=%H >/dev/null 2>&1; then
  echo "ERROR: Cobalt checkout has no valid Git HEAD after sync." >&2
  exit 2
fi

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
# Always verify assets BEFORE downloading gigabytes of Cobalt dependencies.
ICON="$PROJECT_ROOT/Flow_Tube_icone_original.png"
BANNER="$PROJECT_ROOT/Flow_Tube_banner_original.png"
for file in "$ICON" "$BANNER"; do
  if [[ ! -s "$file" ]]; then
    echo "ERROR: missing Flow Tube branding asset: $file" >&2
    echo "Restore it with: git -C \"$PROJECT_ROOT\" restore -- \"$(basename "$file")\"" >&2
    exit 2
  fi
done
python3 "$PROJECT_ROOT/cobalt/check-identity.py"
for mipmap in hdpi mdpi xhdpi xxhdpi; do
  dst="cobalt/shell/android/java/res/mipmap-${mipmap}/ic_app.png"
  if [[ -f "$dst" ]]; then cp "$ICON" "$dst"; fi
done
cp "$BANNER" cobalt/shell/android/java/res/drawable-xhdpi/app_banner.png
# Cobalt's built-in logo image is part of its startup assets; replace with our icon.
cp "$ICON" cobalt/android/apk/app/src/app/assets/web/cobalt_logo_1024.png

cobalt/build/gn.py -p "$PLATFORM" -C "$CONFIG" --no-rbe
autoninja -j "$COBALT_JOBS" -C "$OUT_PATH" cobalt/android:cobalt_apk

# Do not reuse a stale APK or silently package the wrong CPU architecture.
ARCH="arm64"
ABI="arm64-v8a"
if [[ "$PLATFORM" == "android-arm" ]]; then ARCH="arm32"; ABI="armeabi-v7a"; fi
APK="$OUT_PATH/apks/Cobalt.apk"
if [[ ! -s "$APK" ]]; then
  echo "ERROR: new APK missing: $APK" >&2
  exit 1
fi
python3 - "$APK" "$ABI" <<'PY_VERIFY'
import sys, zipfile
apk, abi = sys.argv[1:]
with zipfile.ZipFile(apk) as z:
    libs = [x.filename for x in z.infolist() if x.filename.startswith("lib/") and x.filename.endswith(".so")]
    expected = "lib/" + abi + "/libchrobalt.so"
    if expected not in libs:
        raise SystemExit("Wrong architecture: expected " + expected + ", found " + repr(libs))
    if "assets/cobalt_shell.pak" not in z.namelist():
        raise SystemExit("Cobalt shell resources missing from APK")
    if "classes.dex" not in z.namelist():
        raise SystemExit("Java bootstrap missing from APK")
print("Validated native ABI:", abi)
PY_VERIFY
mkdir -p "$OUTPUT_DIR"
cp -v "$APK" "$OUTPUT_DIR/Flow_Tube_Cobalt_${ARCH}_EXPERIMENTAL.apk"
echo "Experimental APK output: $OUTPUT_DIR/Flow_Tube_Cobalt_${ARCH}_EXPERIMENTAL.apk"
echo "This does NOT yet contain full Flow Tube branding, tested login, or verified update policy."
