const test = require('node:test');
const assert = require('node:assert');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');
const app = require('../src/server');
const aiOrchestratorService = require('../src/services/ai-orchestrator.service');
const visionService = require('../src/services/vision.service');

const uploadDir = path.resolve(__dirname, '../uploads');

// Each request uploads content tagged with a unique marker so only files created
// by this test are inspected (other test runs may write to uploads/ concurrently).
const newMarker = () => `upload-cleanup-test-${crypto.randomUUID()}`;

const filesWithMarker = (marker) =>
  fs
    .readdirSync(uploadDir)
    .filter((name) => name !== '.gitkeep')
    .map((name) => path.join(uploadDir, name))
    .filter((filePath) => {
      try {
        return fs.readFileSync(filePath, 'utf8').includes(marker);
      } catch (_) {
        return false; // removed between readdir and read
      }
    });

// The cleanup runs on the server's 'finish' event, which can land just after the
// client has read the response, so allow a short grace period.
const waitForNoFiles = async (marker) => {
  const deadline = Date.now() + 1000;
  let remaining = filesWithMarker(marker);
  while (remaining.length > 0 && Date.now() < deadline) {
    await new Promise((resolve) => setTimeout(resolve, 25));
    remaining = filesWithMarker(marker);
  }
  return remaining;
};

const removeLeftovers = (marker) => {
  for (const filePath of filesWithMarker(marker)) {
    fs.unlinkSync(filePath);
  }
};

const withServer = async (fn) => {
  const server = app.listen(0);
  const port = server.address().port;
  try {
    await fn(`http://localhost:${port}`);
  } finally {
    server.close();
  }
};

const searchForm = (marker, sessionId) => {
  const form = new FormData();
  form.append('sessionId', sessionId);
  form.append('audio', new Blob([`audio ${marker}`], { type: 'audio/mpeg' }), 'query.mp3');
  form.append('image', new Blob([`image ${marker}`], { type: 'image/png' }), 'frame.png');
  return form;
};

test('Upload cleanup - rejected search (blank sessionId) leaves no files in uploads', async (t) => {
  const marker = newMarker();
  t.after(() => removeLeftovers(marker));
  const orchestrator = t.mock.method(aiOrchestratorService, 'processNavigationCommand', async () => {
    throw new Error('orchestrator must not run for a rejected request');
  });

  await withServer(async (baseUrl) => {
    const res = await fetch(`${baseUrl}/api/navigation/search`, {
      method: 'POST',
      body: searchForm(marker, '   '),
    });
    const body = await res.json();
    assert.strictEqual(res.status, 400);
    assert.strictEqual(body.message, 'sessionId is required');
  });

  assert.strictEqual(orchestrator.mock.callCount(), 0);
  assert.deepStrictEqual(await waitForNoFiles(marker), []);
});

test('Upload cleanup - successful search keeps files for the service, then removes them', async (t) => {
  const marker = newMarker();
  t.after(() => removeLeftovers(marker));
  let filesExistedDuringService = false;
  // Stub does not delete the files itself, so only the middleware can remove them
  t.mock.method(aiOrchestratorService, 'processNavigationCommand', async (sessionId, audioFile, imageFile) => {
    filesExistedDuringService = fs.existsSync(audioFile.path) && fs.existsSync(imageFile.path);
    return { status: 'searching', textResponse: 'Turn left.', userQuery: 'where are my keys', audioBuffer: null };
  });

  await withServer(async (baseUrl) => {
    const res = await fetch(`${baseUrl}/api/navigation/search`, {
      method: 'POST',
      body: searchForm(marker, 'session-1'),
    });
    const body = await res.json();
    assert.strictEqual(res.status, 200);
    assert.strictEqual(body.textResponse, 'Turn left.');
  });

  assert.strictEqual(filesExistedDuringService, true);
  assert.deepStrictEqual(await waitForNoFiles(marker), []);
});

test('Upload cleanup - error thrown by the service still removes the upload', async (t) => {
  const marker = newMarker();
  t.after(() => removeLeftovers(marker));
  t.mock.method(visionService, 'analyzeImage', async () => {
    throw new Error('stubbed vision failure');
  });

  await withServer(async (baseUrl) => {
    const form = new FormData();
    form.append('image', new Blob([`image ${marker}`], { type: 'image/png' }), 'frame.png');
    const res = await fetch(`${baseUrl}/api/vision/analyze`, { method: 'POST', body: form });
    await res.json();
    assert.strictEqual(res.status, 500);
  });

  assert.deepStrictEqual(await waitForNoFiles(marker), []);
});
