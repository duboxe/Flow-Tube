#!/usr/bin/env bash
# Flow IPTV Pro — build the ReisXD TizenTube Cobalt fork for ARM32.
# This produces an isolated native-engine validation APK, NOT yet the merged Flow IPTV Pro APK.
set -euo pipefail
ROOT="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd)"
WORK="${FLOW_COBALT_WORKDIR:-$HOME/flowpro-tizentube-cobalt}"
JOBS="${FLOW_COBALT_JOBS:-2}"
REF="v2.0.3"
REPO="https://github.com/reisxd/TizenTubeCobalt.git"
OUT="$ROOT/flow-iptv/cobalt-native-output"
[[ "$(uname -s)" == Linux ]] || { echo "Linux x86_64 required"; exit 2; }
for t in git python3 gclient gn autoninja java; do command -v "$t" >/dev/null || { echo "Missing tool: $t"; exit 2; }; done
mkdir -p "$WORK"
cd "$WORK"
if [[ ! -f .gclient ]]; then
  gclient config --name=src "$REPO"
  printf "\ntarget_os = ['android']\n" >> .gclient
fi
gclient sync --revision "src@$REF" --nohooks --shallow --no-history
gclient runhooks
cd "$WORK/src"
git describe --tags --exact-match HEAD 2>/dev/null | grep -Fx "$REF" || {
  echo "Checkout is not exactly $REF; refusing an unpinned build."; exit 3;
}
# TizenTube's own Android target and package metadata come from its fork.
# Change only the package id for an isolated Flow-branded test app.
python3 - <<'PY'
from pathlib import Path
p=Path("cobalt/android/BUILD.gn")
s=p.read_text()
old='"manifest_package=io.gh.reisxd.tizentube.cobalt"'
new='"manifest_package=br.com.duboxetv.flowiptv.cobalt.experimental"'
if old not in s:
    raise SystemExit("Expected TizenTube package id not found; inspect upstream changes.")
p.write_text(s.replace(old,new,1))
p=Path("cobalt/shell/android/shell_apk/AndroidManifest.xml.jinja2")
s=p.read_text()
old="{% block application_label %}TizenTube{% endblock %}"
new="{% block application_label %}Flow IPTV Pro Cobalt Experimental{% endblock %}"
if old not in s:
    raise SystemExit("Expected TizenTube app label not found; inspect upstream changes.")
p.write_text(s.replace(old,new,1))
PY
cobalt/build/gn.py -p android-arm -C qa --no-rbe
autoninja -j "$JOBS" -C out/android-arm_qa cobalt/android:cobalt_apk
mkdir -p "$OUT"
find out/android-arm_qa -type f -path '*/apks/*.apk' -exec cp -v {} "$OUT/Flow-IPTV-Pro-Cobalt-ARM32-EXPERIMENTAL.apk" \;
test -s "$OUT/Flow-IPTV-Pro-Cobalt-ARM32-EXPERIMENTAL.apk"
echo "Experimental native Cobalt APK: $OUT"
echo "This is a validation package only; merge into Flow IPTV Pro requires a separate Activity/JNI/service integration."
