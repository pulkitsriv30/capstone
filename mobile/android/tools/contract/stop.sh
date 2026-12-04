#!/usr/bin/env bash
# Stops the stubbed backend started by start.sh.
DIR="$(cd "$(dirname "$0")" && pwd)"
if [ -f "$DIR/backend.pid" ]; then
  PID="$(cat "$DIR/backend.pid")"
  if command -v taskkill > /dev/null 2>&1; then
    taskkill //PID "$PID" //F
  else
    kill "$PID"
  fi
  rm -f "$DIR/backend.pid"
fi
curl -sS -m 2 http://127.0.0.1:3917/api/health > /dev/null 2>&1 && echo "STILL RUNNING" || echo "backend stopped"
