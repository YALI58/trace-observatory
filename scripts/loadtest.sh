#!/bin/bash
# trace-observatory 摄取压测：生成 N 条 trace（8 span/trace）→ 等全部落库 → spans/s
# 用法: bash scripts/loadtest.sh [TRACES]  默认 2000（=16000 spans，队列容量 20000 内）
set -u
cd "$(dirname "$0")/.."
TRACES="${1:-2000}"
BASE=http://127.0.0.1:9400
mkdir -p logs
OUT=logs/loadtest.txt
sleep 2
BEFORE=$(curl -s --max-time 5 $BASE/api/ingest/stats | python3 -c "import sys,json;print(json.load(sys.stdin)['stored'])")
T0=$(date +%s%3N)
SIM=$(curl -s --max-time 60 -X POST $BASE/api/sim/generate -H 'Content-Type: application/json' -d "{\"traces\":$TRACES,\"seed\":99}")
SPANS=$(echo "$SIM" | python3 -c "import sys,json;print(json.load(sys.stdin).get('spans',0))")
python3 - "$BASE" "$BEFORE" "$SPANS" "$T0" >> "$OUT" <<'PY'
import sys, time, json, urllib.request
base, before, spans, t0 = sys.argv[1], int(sys.argv[2]), int(sys.argv[3]), int(sys.argv[4])
target = before + spans
deadline = time.time() + 120
stored = before
while time.time() < deadline:
    with urllib.request.urlopen(base + "/api/ingest/stats", timeout=5) as r:
        stored = json.load(r)["stored"]
    if stored >= target:
        break
    time.sleep(0.1)
dt = max(1, int(time.time() * 1000) - t0)
tp = spans / (dt / 1000)
print(f"===== loadtest {time.strftime('%FT%T')} =====")
print(f"spans={spans} target={target} stored={stored} elapsed_ms={dt} throughput={tp:.0f} span/s")
print("PASS" if stored >= target and tp >= 1000 else "FAIL")
PY
cat "$OUT"
