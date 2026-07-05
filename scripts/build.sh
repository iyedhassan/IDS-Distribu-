#!/bin/bash
# =============================================================
# IDS Distribué — Build Script
# Compiles all Java sources into /out/
# =============================================================

set -e  # Exit on any error

PROJECT_ROOT="$(cd "$(dirname "$0")/.." && pwd)"
SRC="$PROJECT_ROOT/src"
OUT="$PROJECT_ROOT/out"

echo "======================================"
echo " IDS Distribué — Build"
echo "======================================"

# Clean and recreate output directory
rm -rf "$OUT"
mkdir -p "$OUT"

echo "Compiling all sources..."

# Compile in dependency order: model → server interface → worker → client
javac -d "$OUT" \
    "$SRC/model/Event.java" \
    "$SRC/model/Alert.java" \
    "$SRC/server/IDSService.java" \
    "$SRC/server/AnalysisServer.java" \
    "$SRC/worker/DetectionEngine.java" \
    "$SRC/worker/WorkerHandler.java" \
    "$SRC/worker/WorkerNode.java" \
    "$SRC/client/SensorClient.java"

echo ""
echo "Build successful! Classes written to: $OUT"
echo ""
echo "======================================"
echo " HOW TO RUN (open 4 terminals)"
echo "======================================"
echo ""
echo "1. Start Worker 1 (port 5000):"
echo "   cd $OUT && java worker.WorkerNode 5000"
echo ""
echo "2. Start Worker 2 (port 5001):"
echo "   cd $OUT && java worker.WorkerNode 5001"
echo ""
echo "3. Start RMI Analysis Server:"
echo "   cd $OUT && java server.AnalysisServer"
echo ""
echo "4. Run Sensor Client (choose a scenario):"
echo "   cd $OUT && java client.SensorClient mixed"
echo "   cd $OUT && java client.SensorClient scan"
echo "   cd $OUT && java client.SensorClient bruteforce"
echo ""
