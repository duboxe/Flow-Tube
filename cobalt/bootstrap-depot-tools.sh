#!/usr/bin/env bash
# Prepare the Chromium depot_tools required for a native Flow Tube Cobalt build.
# Does not install a GitHub runner or start a compilation.
set -euo pipefail
if [[ "$(uname -s)" != "Linux" ]]; then
  echo "ERROR: use a Linux build machine." >&2
  exit 2
fi
for cmd in git python3; do
  command -v "$cmd" >/dev/null || { echo "ERROR: missing $cmd" >&2; exit 2; }
done

TOOLS_DIR="${FLOW_DEPOT_TOOLS_DIR:-$HOME/depot_tools}"
if [[ ! -d "$TOOLS_DIR/.git" ]]; then
  git clone https://chromium.googlesource.com/chromium/tools/depot_tools.git "$TOOLS_DIR"
fi
printf '\nAdd depot_tools to your shell environment:\n'
printf '  export PATH="%s:$PATH"\n' "$TOOLS_DIR"
printf '\nThen run from Flow-Tube root:\n  bash cobalt/build-android-arm64.sh --preflight\n'
printf '  bash cobalt/build-android-arm64.sh\n'
