#!/usr/bin/env bash
# Starts the stubbed backend in the background and waits for GET /api/health.
# Usage: bash start.sh A|B
set -u
DIR="$(cd "$(dirname "$0")" && pwd)"
SCENARIO="${1:?scenario A or B}"
cd "$DIR" || exit 1
rm -f backend.pid
env -u PORT -u CORS_ORIGINS \
  GEMINI_API_KEY=stub-gemini-key \
  ELEVENLABS_API_KEY=stub-elevenlabs-key \
  ELEVENLABS_VOICE_ID=stub-voice-id \
  CONTRACT_TTS="$SCENARIO" \
  nohup node launch.js > "backend-$SCENARIO.log" 2>&1 &
for i in $(seq 1 50); do
  if curl -fsS http://127.0.0.1:3917/api/health > /dev/null 2>&1; then
    echo "backend up (scenario $SCENARIO, pid $(cat backend.pid))"
    exit 0
  fi
  sleep 0.2
done
echo "backend did not come up; log:"; cat "backend-$SCENARIO.log"; exit 1
