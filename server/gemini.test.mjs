import { test } from 'node:test';
import assert from 'node:assert/strict';
import { organizeLines, organizeWithGemini } from './gemini.mjs';

test('preserves all notes and rejects invalid classifications', () => {
  assert.deepEqual(organizeLines(['গতকাল থেকে।', 'Drank less.', 'New note'], [
    { line: 0, category: 'timing', text: 'invented' },
    { line: 0, category: 'behavior' },
    { line: 1, category: 'unsupported' },
    { line: 99, category: 'movement' }
  ]), [
    { text: 'গতকাল থেকে।', category: 'timing' },
    { text: 'Drank less.', category: 'other' },
    { text: 'New note', category: 'other' }
  ]);
});

test('submits structured input to Gemini and reads the category', async () => {
  const fetchApi = async (url, request) => {
    assert.equal(url, 'https://generativelanguage.googleapis.com/v1beta/models/gemini-3.1-flash-lite:generateContent');
    assert.equal(request.headers['x-goog-api-key'], 'test-only');
    const body = JSON.parse(request.body);
    assert.deepEqual(JSON.parse(body.contents[0].parts[0].text), [{ line: 0, text: 'Drank less.' }]);
    return Response.json({ candidates: [
      { finishReason: 'STOP', content: { parts: [{ text: '{"assignments":[{"line":0,"category":"eating"}]}' }] } }
    ] });
  };
  const result = await organizeWithGemini(['Drank less.'], { key: 'test-only', model: 'gemini-3.1-flash-lite', fetchApi });
  assert.deepEqual(result, [{ text: 'Drank less.', category: 'eating' }]);
});

test('preserves the provider quota error without returning any output', async () => {
  await assert.rejects(
    organizeWithGemini(['note'], { key: 'test-only', model: 'test', fetchApi: async () => new Response(null, { status: 429 }) }),
    { status: 429, code: 'rate_limited' }
  );
});

test('retries a transient Google outage once and preserves the original note', async () => {
  let attempts = 0;
  const fetchApi = async () => {
    attempts++;
    if (attempts === 1) return new Response(null, { status: 503 });
    return Response.json({ candidates: [
      { finishReason: 'STOP', content: { parts: [{ text: '{"assignments":[{"line":0,"category":"timing"}]}' }] } }
    ] });
  };
  const result = await organizeWithGemini(['গতকাল থেকে'], { key: 'test-only', model: 'test', fetchApi, retryDelay: async () => {} });
  assert.equal(attempts, 2);
  assert.deepEqual(result, [{ text: 'গতকাল থেকে', category: 'timing' }]);
});

test('does not retry a blocked or quota-limited request', async () => {
  const outcomes = [
    [() => new Response(null, { status: 429 }), 'rate_limited'],
    [() => Response.json({ promptFeedback: { blockReason: 'SAFETY' } }), 'provider_blocked']
  ];
  for (const [respond, code] of outcomes) {
    let attempts = 0;
    await assert.rejects(organizeWithGemini(['note'], {
      key: 'test-only', model: 'test', fetchApi: async () => { attempts++; return respond(); }
    }), { code });
    assert.equal(attempts, 1);
  }
});

test('surfaces the service outage after the retry budget is exhausted', async () => {
  let attempts = 0;
  await assert.rejects(organizeWithGemini(['note'], {
    key: 'test-only', model: 'test',
    fetchApi: async () => { attempts++; return new Response(null, { status: 504 }); },
    retryDelay: async () => {}
  }), { code: 'provider_unavailable', status: 503 });
  assert.equal(attempts, 2);
});
