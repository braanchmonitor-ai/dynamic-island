#!/usr/bin/env bash
# A/B battery measurement for com.dynamicisland. Needs: adb, USB debugging, device UNPLUGGED (use wireless adb).
# Usage:  ./measure_battery.sh <label> <minutes>
#   Run it twice under equivalent conditions, e.g.
#     1) Island switched OFF in the app (master switch)   -> ./measure_battery.sh island_off 60
#     2) Island switched ON, same apps/brightness/network -> ./measure_battery.sh island_on 60
# Compare the printed numbers; write them into docs/COMPATIBILITY_AND_TESTING.md. Nothing is estimated here.
set -euo pipefail
PKG=com.dynamicisland
LABEL=${1:?label}
MIN=${2:-60}
OUT="measure_${LABEL}_$(date +%Y%m%d_%H%M%S)"
mkdir -p "$OUT"

echo "Resetting battery stats..."
adb shell dumpsys batterystats --enable full-wake-history >/dev/null
adb shell dumpsys batterystats --reset >/dev/null
START_LEVEL=$(adb shell dumpsys battery | awk '/level/ {print $2}')
echo "Battery level at start: $START_LEVEL%  | running for $MIN min (keep the same usage pattern in both runs)"
sleep $((MIN * 60))

END_LEVEL=$(adb shell dumpsys battery | awk '/level/ {print $2}')
adb shell dumpsys batterystats --charged "$PKG" > "$OUT/batterystats_pkg.txt"
adb shell dumpsys batterystats               > "$OUT/batterystats_full.txt"
adb shell dumpsys meminfo "$PKG"             > "$OUT/meminfo.txt"
adb shell dumpsys gfxinfo "$PKG"             > "$OUT/gfxinfo.txt"
adb shell dumpsys deviceidle whitelist       > "$OUT/deviceidle_whitelist.txt"
adb shell dumpsys alarm | grep -c "$PKG"     > "$OUT/alarm_count.txt" || true
adb shell dumpsys power | grep -i "$PKG"     > "$OUT/wakelocks.txt" || true   # expect empty: the app holds none

echo "---- RESULT ($LABEL) ----"
echo "Battery drop: $((START_LEVEL - END_LEVEL)) points over $MIN min"
grep -E "Estimated power use|Uid .*$PKG|Computed drain|cpu=|Wake lock" "$OUT/batterystats_pkg.txt" | head -20 || true
grep -E "TOTAL PSS|Java Heap|Native Heap" "$OUT/meminfo.txt" | head -5 || true
echo "Raw files in $OUT/"
echo "Tip: Perfetto trace for the ACTIVE case:  adb shell perfetto -o /data/misc/perfetto-traces/t.pftrace -t 30s sched freq idle am wm gfx view"
