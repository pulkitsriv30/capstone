# Backend contract test

`NavigationApiContractTest` (in `app/src/test/.../network/`) runs the app's real
`NavigationApiClient` against the real backend in `/backend`, with Gemini and ElevenLabs
replaced by stubs. No API keys are used and every other outbound network call is blocked, so
nothing leaves the machine.

The test is skipped unless `CONTRACT_BACKEND_URL` is set, so normal builds don't need a backend.

## Run it

Needs Node and `npm install` in `/backend`. From `mobile/android`, in Bash (Git Bash on Windows):

```bash
bash tools/contract/start.sh A     # A: server speech works; B: server speech fails (JSON fallback)
CONTRACT_BACKEND_URL=http://127.0.0.1:3917 CONTRACT_TTS=A ./gradlew :app:testDebugUnitTest --tests "*NavigationApiContractTest*" --rerun
bash tools/contract/stop.sh
```

Repeat with `B` to cover the fallback. `--rerun` is needed because Gradle doesn't treat the
environment variables as task inputs, so it would otherwise skip the second run as up to date.

## What the stubs answer

- Speech-to-text: "where are my keys"
- Object search and scene description: fixed JSON whose text contains "café", an em dash and
  "+", to prove the client decodes the URL-encoded response headers
- ElevenLabs: 16 fake MP3 bytes (A) or HTTP 503 (B)

The stub recognises the backend's prompts by their text. If `shared/prompts` changes, the
launcher fails with "unrecognised Gemini prompt" and needs updating to match.

The backend keeps uploaded files when it rejects a request with 400, so the test's
rejected-request case leaves two files in `backend/uploads` on every run.
