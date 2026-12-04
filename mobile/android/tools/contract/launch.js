// Contract-test launcher: runs the REAL backend (<repo>/backend) on
// 127.0.0.1:3917 with every external AI service stubbed and all outbound network blocked.
//
//   Gemini ('@google/generative-ai') -> replaced before the backend loads it:
//       audio part                 -> "where are my keys"
//       object-search prompt       -> fixed valid object-search JSON
//       environment prompt         -> fixed valid environment JSON
//   ElevenLabs (global fetch)      -> CONTRACT_TTS=A: fake MP3 bytes, CONTRACT_TTS=B: HTTP 503
//   Any other fetch / socket / http(s) request / DNS lookup -> throws.
//
// Start and stop it with start.sh / stop.sh (see README.md). The working directory must be this
// folder, so dotenv finds no .env and real keys can never be loaded.
'use strict';

const path = require('path');
const fs = require('fs');
const Module = require('module');
const net = require('net');
const tls = require('tls');
const http = require('http');
const https = require('https');
const dns = require('dns');

// mobile/android/tools/contract -> repo root -> backend
const BACKEND = path.resolve(__dirname, '../../../../backend');
const PORT = 3917;
const SCENARIO = (process.env.CONTRACT_TTS || 'A').toUpperCase();
if (SCENARIO !== 'A' && SCENARIO !== 'B') throw new Error(`CONTRACT_TTS must be A or B, got ${SCENARIO}`);

// Refuse to start with anything but the stub keys, so a real key can never be used.
const EXPECTED = {
  GEMINI_API_KEY: 'stub-gemini-key',
  ELEVENLABS_API_KEY: 'stub-elevenlabs-key',
  ELEVENLABS_VOICE_ID: 'stub-voice-id',
};
for (const [k, v] of Object.entries(EXPECTED)) {
  if (process.env[k] !== v) throw new Error(`launcher: ${k} must be set explicitly to the stub value`);
}
if (fs.existsSync(path.join(process.cwd(), '.env'))) {
  throw new Error('launcher: run from a directory without a .env file');
}

const say = (...a) => process.stdout.write(`[contract-stub] ${a.join(' ')}\n`);

// ── 1. Block all outbound network ──────────────────────────────────────────
const blocked = (what) => () => {
  const e = new Error(`contract-stub: outbound network blocked (${what})`);
  say('BLOCKED OUTBOUND', what);
  throw e;
};
net.Socket.prototype.connect = blocked('net.Socket.connect');
net.connect = net.createConnection = blocked('net.connect');
tls.connect = blocked('tls.connect');
http.request = http.get = blocked('http.request');
https.request = https.get = blocked('https.request');
// server.listen('127.0.0.1') resolves its host through dns.lookup, so IP literals pass through.
const origLookup = dns.lookup;
dns.lookup = function (host, ...rest) {
  if (net.isIP(host)) return origLookup.call(this, host, ...rest);
  return blocked(`dns.lookup ${host}`)();
};
dns.promises.lookup = blocked('dns.promises.lookup');

// ── 2. Fixed answers ───────────────────────────────────────────────────────
// Non-ASCII ("café", em dash) and '+' prove the client's URL-decoding of the headers.
const TRANSCRIPT = 'where are my keys';
const SEARCH_JSON = {
  found: true,
  target: 'keys',
  position: { horizontal: 'left', vertical: 'bottom' },
  distance_category: 'near',
  location: 'on the café table',
  confidence: 0.92,
  description: 'Your keys are on the café table — 2+ steps to your left.',
};
const ENV_JSON = {
  found: true,
  target: 'environment',
  position: { horizontal: 'center', vertical: 'center' },
  distance_category: 'unknown',
  location: 'immediate surroundings',
  confidence: 0.88,
  description: 'Hallway ahead is clear — a café chair + table sit on your right.',
};
// "ID3" tag header followed by an MPEG frame sync; the test expects exactly these bytes.
const FAKE_MP3 = Buffer.from([0x49, 0x44, 0x33, 0x04, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0xff, 0xfb, 0x90, 0x64, 0x00, 0x2a]);

const ENV_PROMPT = fs.readFileSync(path.join(BACKEND, '../shared/prompts/environment.prompt'), 'utf8').trim();

let geminiCalls = 0;
let ttsCalls = 0;

class StubGoogleGenerativeAI {
  constructor(apiKey) {
    if (apiKey !== 'stub-gemini-key') throw new Error('contract-stub: unexpected Gemini key');
  }
  getGenerativeModel(params) {
    return {
      generateContent: async (parts) => {
        geminiCalls += 1;
        const prompt = typeof parts[0] === 'string' ? parts[0] : '';
        const media = parts[1] && parts[1].inlineData;
        if (!media || !media.data) throw new Error('contract-stub: Gemini call without inline media');
        let text;
        let kind;
        if (String(media.mimeType).startsWith('audio/')) {
          kind = 'stt';
          text = TRANSCRIPT;
        } else if (prompt === ENV_PROMPT) {
          kind = 'environment';
          text = JSON.stringify(ENV_JSON);
        } else if (prompt.includes(`User is searching for: ${TRANSCRIPT}`)) {
          kind = 'object-search';
          text = JSON.stringify(SEARCH_JSON);
        } else {
          throw new Error('contract-stub: unrecognised Gemini prompt');
        }
        say(`gemini#${geminiCalls} model=${params.model} kind=${kind} media=${media.mimeType}`);
        return { response: { text: () => text } };
      },
    };
  }
}

const origLoad = Module._load;
Module._load = function (request, parent, isMain) {
  if (request === '@google/generative-ai') {
    say('serving stub for @google/generative-ai');
    return { GoogleGenerativeAI: StubGoogleGenerativeAI };
  }
  return origLoad.apply(this, arguments);
};

globalThis.fetch = async (url, init = {}) => {
  const u = String(url);
  if (u === `https://api.elevenlabs.io/v1/text-to-speech/stub-voice-id` && init.method === 'POST') {
    ttsCalls += 1;
    if (init.headers['xi-api-key'] !== 'stub-elevenlabs-key') throw new Error('contract-stub: unexpected TTS key');
    say(`elevenlabs-tts#${ttsCalls} scenario=${SCENARIO}`);
    if (SCENARIO === 'A') {
      return new Response(FAKE_MP3, { status: 200, headers: { 'Content-Type': 'audio/mpeg' } });
    }
    return new Response('{"detail":"stubbed outage"}', { status: 503, statusText: 'Service Unavailable' });
  }
  say('BLOCKED OUTBOUND fetch', u);
  throw new Error(`contract-stub: outbound fetch blocked (${u})`);
};

// ── 3. Start the real app ──────────────────────────────────────────────────
process.env.PORT = String(PORT);
const app = require(path.join(BACKEND, 'src/server.js'));
const server = app.listen(PORT, '127.0.0.1', () => {
  say(`backend listening on http://127.0.0.1:${PORT} (TTS scenario ${SCENARIO})`);
  fs.writeFileSync(path.join(__dirname, 'backend.pid'), String(process.pid));
});
const shutdown = () => {
  say(`shutting down; gemini calls=${geminiCalls} tts calls=${ttsCalls}`);
  server.close(() => process.exit(0));
  setTimeout(() => process.exit(0), 2000).unref();
};
process.on('SIGINT', shutdown);
process.on('SIGTERM', shutdown);
