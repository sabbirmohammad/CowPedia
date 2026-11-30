import { createServer } from 'node:http';
import { createHash, timingSafeEqual } from 'node:crypto';
import { organizeWithGemini, ServiceError } from './gemini.mjs';

const key = process.env.GEMINI_API_KEY;
const token = process.env.COWPEDIA_ACCESS_TOKEN;
const model = process.env.GEMINI_MODEL ?? 'gemini-3.1-flash-lite';
const host = process.env.HOST ?? '127.0.0.1';
const port = Number(process.env.PORT ?? 8787);
if (!key || !token || !/^[A-Za-z0-9_-]{32,128}$/.test(token) || !/^[a-zA-Z0-9.-]+$/.test(model)) {
  console.error('Set GEMINI_API_KEY, a 32–128 character COWPEDIA_ACCESS_TOKEN and an optional GEMINI_MODEL.');
  process.exit(1);
}

const hash = value => createHash('sha256').update(value).digest();
const authorization = hash(`Bearer ${token}`);
const recent = [];
let inFlight = 0;
function send(res, status, body) {
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff'
  });
  res.end(JSON.stringify(body));
}

async function readLines(req) {
  if (req.headers['content-type']?.split(';')[0]?.trim() !== 'application/json') {
    throw new ServiceError(415, 'unsupported_media_type');
  }
  const length = Number(req.headers['content-length']);
  if (!Number.isInteger(length) || length < 1 || length > 12288) {
    throw new ServiceError(413, 'invalid_size');
  }
  const chunks = [];
  for await (const chunk of req) chunks.push(chunk);
  let payload;
  try {
    payload = JSON.parse(Buffer.concat(chunks).toString('utf8'));
  } catch {
    throw new ServiceError(400, 'invalid_json');
  }
  const lines = payload?.lines;
  if (!Array.isArray(lines) || lines.length < 1 || lines.length > 12 ||
      lines.some(line => typeof line !== 'string' || !line.trim() || line.length > 300 ||
        /[\r\n]/.test(line)) ||
      lines.reduce((total, line) => total + line.length, 0) > 1800) {
    throw new ServiceError(400, 'invalid_observations');
  }
  return lines;
}

const server = createServer({ requestTimeout: 10000, headersTimeout: 8000 }, async (req, res) => {
  if (req.method === 'GET' && req.url === '/healthz') return send(res, 200, { status: 'ok' });
  if (req.method !== 'POST' || req.url !== '/v1/organize-observations') {
    return send(res, 404, { error: 'not_found' });
  }
  if (!timingSafeEqual(hash(req.headers.authorization ?? ''), authorization)) {
    return send(res, 401, { error: 'unauthorized' });
  }

  try {
    const lines = await readLines(req);
    const now = Date.now();
    while (recent.length && now - recent[0] >= 60000) recent.shift();
    if (recent.length >= 10 || inFlight >= 2) {
      res.setHeader('Retry-After', '60');
      throw new ServiceError(429, 'rate_limited');
    }
    recent.push(now);
    inFlight++;
    try {
      send(res, 200, { observations: await organizeWithGemini(lines, { key, model }) });
    } finally {
      inFlight--;
    }
  } catch (error) {
    send(res, error.status ?? 500, { error: error.code ?? 'service_error' });
  }
});
server.setTimeout(26000, socket => socket.destroy());
server.listen(port, host, () => console.log(`CowPedia Gemini server listening on ${host}:${port}`));
