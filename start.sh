#!/usr/bin/env bash
# Builds (first time) and starts ExamAttend: backend on :8081, web app on :3000.
#   ./start.sh            start both
#   ./start.sh --share    also print a public https link (phones need https for the camera)
#   ./start.sh --stop     stop both
set -e
cd "$(dirname "$0")"
LOGS="$PWD/logs"; mkdir -p "$LOGS"

if [ "$1" = "--stop" ]; then
  [ -f "$LOGS/backend.pid" ] && kill "$(cat "$LOGS/backend.pid")" 2>/dev/null || true
  [ -f "$LOGS/frontend.pid" ] && kill "$(cat "$LOGS/frontend.pid")" 2>/dev/null || true
  rm -f "$LOGS"/*.pid; echo "Stopped."; exit 0
fi

JAR=backend/target/exam-attendance-1.0.0.jar
if [ ! -f "$JAR" ]; then echo "Building backend…"; (cd backend && mvn -q -DskipTests package); fi
if [ ! -d frontend/node_modules ]; then echo "Installing frontend packages…"; (cd frontend && npm install --no-fund --no-audit); fi
if [ ! -d frontend/.next ]; then echo "Building frontend…"; (cd frontend && NEXT_TELEMETRY_DISABLED=1 npx next build); fi

if ! curl -s -o /dev/null http://localhost:8081/api/health; then
  (cd backend && nohup java -Xmx512m -jar "target/exam-attendance-1.0.0.jar" > "$LOGS/backend.log" 2>&1 & echo $! > "$LOGS/backend.pid")
  echo -n "Starting backend"; for i in $(seq 1 60); do curl -s -o /dev/null http://localhost:8081/api/health && break; echo -n "."; sleep 1; done; echo
fi
if ! curl -s -o /dev/null http://localhost:3000/login; then
  (cd frontend && NEXT_TELEMETRY_DISABLED=1 nohup npx next start -p 3000 > "$LOGS/frontend.log" 2>&1 & echo $! > "$LOGS/frontend.pid")
  sleep 3
fi
echo "ExamAttend is running: http://localhost:3000   (stop with ./start.sh --stop)"

if [ "$1" = "--share" ]; then
  CF=$(command -v cloudflared || echo "$HOME/.local/bin/cloudflared")
  echo "Opening a public https link — keep this window open, Ctrl+C stops sharing:"
  "$CF" tunnel --url http://localhost:3000 2>&1 | grep --line-buffered -o 'https://[a-z0-9-]*\.trycloudflare\.com'
fi
