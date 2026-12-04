const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const os = require('os');
const path = require('path');

const visionService = require('../src/services/vision.service');
const errorHandler = require('../src/middleware/error.middleware');
const { ExternalServiceError } = require('../src/utils/errors');

// Replace the Gemini client with a stub so no network call is ever made.
// Each generateContent call consumes the next scripted failure.
const stubGemini = (failures) => {
  const modelsTried = [];
  const queue = failures.slice();
  visionService.genAI = {
    getGenerativeModel(params) {
      modelsTried.push(params.model);
      return {
        generateContent: async () => {
          const failure = queue.shift();
          if (!failure) throw new Error('test stub: no scripted response left');
          const err = new Error(failure.message);
          err.status = failure.status;
          throw err;
        },
      };
    },
  };
  return modelsTried;
};

// The service deletes the file it is given, so each call gets its own temp image
// (outside backend/uploads).
const makeTempImage = (t) => {
  const dir = fs.mkdtempSync(path.join(os.tmpdir(), 'vision-fallback-'));
  t.after(() => fs.rmSync(dir, { recursive: true, force: true }));
  const imagePath = path.join(dir, 'frame.jpg');
  fs.writeFileSync(imagePath, 'fake-jpeg-bytes');
  return { path: imagePath, mimetype: 'image/jpeg', originalname: 'frame.jpg' };
};

// Minimal Express-like res to observe what error.middleware sends
const fakeRes = () => {
  const res = { statusCode: null, body: null };
  res.status = (code) => { res.statusCode = code; return res; };
  res.json = (body) => { res.body = body; return res; };
  return res;
};

test('Vision Service - all fallback models overloaded -> ExternalServiceError 503', async (t) => {
  const originalGenAI = visionService.genAI;
  t.after(() => { visionService.genAI = originalGenAI; });

  const modelsTried = stubGemini([
    { status: 503, message: 'model one is overloaded' },
    { status: 503, message: 'model two is overloaded' },
    { status: 503, message: 'The model is overloaded. Please try again later.' },
  ]);
  const image = makeTempImage(t);

  let thrown;
  await assert.rejects(
    () => visionService.analyzeImage(image, 'find my keys'),
    (err) => { thrown = err; return true; }
  );

  assert.strictEqual(modelsTried.length, 3, 'every fallback model should be tried');
  assert.ok(thrown instanceof ExternalServiceError, `expected ExternalServiceError, got ${thrown && thrown.constructor.name}`);
  assert.strictEqual(thrown.statusCode, 503);
  // Raw SDK text stays in the server logs, not in the client-facing message
  assert.strictEqual(thrown.message, 'Gemini service error: All Gemini fallback models exhausted');
  assert.strictEqual(fs.existsSync(image.path), false, 'service should still delete the image');

  // The error middleware must answer 503 Service Unavailable, not 500
  const res = fakeRes();
  errorHandler(thrown, { path: '/api/vision/analyze', method: 'POST' }, res, () => {});
  assert.strictEqual(res.statusCode, 503);
  assert.strictEqual(res.body.success, false);
  assert.strictEqual(res.body.message, thrown.message);
});

test('Vision Service - non-retryable error still fails fast with 502 after one model', async (t) => {
  const originalGenAI = visionService.genAI;
  t.after(() => { visionService.genAI = originalGenAI; });

  const modelsTried = stubGemini([
    { status: 400, message: 'API key not valid. Please pass a valid API key.' },
  ]);
  const image = makeTempImage(t);

  await assert.rejects(
    () => visionService.analyzeImage(image, 'find my keys'),
    (err) => {
      assert.ok(err instanceof ExternalServiceError);
      assert.strictEqual(err.statusCode, 502);
      assert.ok(err.message.includes('API key not valid'));
      return true;
    }
  );
  assert.deepStrictEqual(modelsTried.length, 1, 'non-retryable error must not fall through to other models');
});
