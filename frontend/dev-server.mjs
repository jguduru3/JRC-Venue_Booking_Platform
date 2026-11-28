// Local dev server: serves app/ and forwards /api/* to the backend (same origin, so no CORS in development).
//   node dev-server.mjs            -> http://127.0.0.1:5180, API at http://localhost:8090
//   PORT=5181 API=http://localhost:8080 node dev-server.mjs
import { createServer, request } from 'node:http';
import { readFile } from 'node:fs/promises';
import { extname, join, normalize, sep } from 'node:path';
import { fileURLToPath } from 'node:url';

const PORT = +(process.env.PORT || 5180);
const HOST = process.env.HOST || '127.0.0.1'; // IPv4 loopback: other local dev servers often hold [::1] on common ports
const API = new URL(process.env.API || 'http://localhost:8090');
const ROOT = fileURLToPath(new URL('./app/', import.meta.url));
const TYPES = { '.html': 'text/html; charset=utf-8', '.js': 'text/javascript; charset=utf-8', '.css': 'text/css; charset=utf-8',
  '.svg': 'image/svg+xml', '.png': 'image/png', '.ico': 'image/x-icon', '.json': 'application/json' };

// The same policy production hosting should send. Inline style attributes are used by the approved design.
const SECURITY_HEADERS = {
  'Content-Security-Policy': "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; " +
    "font-src https://fonts.gstatic.com; img-src 'self' data:; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'",
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'no-referrer',
};

function proxy(req, res) {
  // To the browser this is a same-origin call, so drop Origin/Referer: the API's CORS allowlist is for real cross-origin hosts.
  const { origin, referer, ...headers } = req.headers;
  const upstream = request({ hostname: API.hostname === 'localhost' ? '127.0.0.1' : API.hostname, port: API.port, path: req.url, method: req.method,
    headers: { ...headers, host: API.host } }, up => { res.writeHead(up.statusCode, up.headers); up.pipe(res); });
  upstream.on('error', () => { res.writeHead(502, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify({ code: 'API_DOWN', detail: `The API at ${API.origin} is not reachable.` })); });
  req.pipe(upstream);
}

async function serveStatic(req, res) {
  const path = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  const file = normalize(join(ROOT, path === '/' ? 'index.html' : path));
  if (!file.startsWith(ROOT.endsWith(sep) ? ROOT : ROOT + sep)) { res.writeHead(403); return res.end(); } // no ../ escapes
  try {
    const body = await readFile(file);
    res.writeHead(200, { 'Content-Type': TYPES[extname(file)] || 'application/octet-stream', 'Cache-Control': 'no-cache', ...SECURITY_HEADERS });
    res.end(body);
  } catch {
    res.writeHead(404, { 'Content-Type': 'text/plain' });
    res.end('Not found');
  }
}

createServer((req, res) => (req.url.startsWith('/api/') ? proxy(req, res) : serveStatic(req, res)))
  .listen(PORT, HOST, () => console.log(`VenueOps web on http://${HOST}:${PORT} (API ${API.origin})`));
