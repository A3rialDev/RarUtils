const http = require('http');
const https = require('https');
const fs = require('fs');
const path = require('path');

const ROOT = __dirname;
const PORT = parseInt(process.env.SERVER_PORT, 10) || 3000;
const MIME = {
  '.html': 'text/html',
  '.js': 'text/javascript',
  '.css': 'text/css',
  '.png': 'image/png',
  '.webp': 'image/webp',
  '.otf': 'font/otf',
  '.ico': 'image/x-icon',
  '.json': 'application/json',
  '.ogg': 'audio/ogg',
  '.webm': 'video/webm',
  '.mp4': 'video/mp4',
  '.wav': 'audio/wav'
};

// site-config.json: { "botUrl": "http://YOUR-PTERO-IP:8130/apply", "secret": "same-secret-as-bot" }
let SITE = { botUrl: '', secret: '' };
try { SITE = Object.assign(SITE, JSON.parse(fs.readFileSync(path.join(ROOT, 'site-config.json'), 'utf8'))); } catch (e) {}

const APPS_FILE = path.join(ROOT, 'applications.json');
function saveApplication(data) {
  let all = [];
  try { all = JSON.parse(fs.readFileSync(APPS_FILE, 'utf8')); } catch (e) {}
  all.push(data);
  fs.writeFileSync(APPS_FILE, JSON.stringify(all, null, 2));
}

function clientIp(req) {
  let ip = (req.headers['x-forwarded-for'] || '').split(',')[0].trim() || req.socket.remoteAddress || '';
  if (ip.startsWith('::ffff:')) ip = ip.slice(7);
  return ip;
}

function forwardToBot(data) {
  return new Promise(resolve => {
    if (!SITE.botUrl) return resolve({ delivered: false, blocked: false });
    let u;
    try { u = new URL(SITE.botUrl); } catch (e) { return resolve({ delivered: false, blocked: false }); }
    const mod = u.protocol === 'https:' ? https : http;
    const body = JSON.stringify(data);
    const req = mod.request(u, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Content-Length': Buffer.byteLength(body),
        'X-Auth-Token': SITE.secret
      }
    }, res => { res.resume(); resolve({ delivered: res.statusCode >= 200 && res.statusCode < 300, blocked: res.statusCode === 403 }); });
    req.on('error', () => resolve({ delivered: false, blocked: false }));
    req.setTimeout(8000, () => { req.destroy(); resolve({ delivered: false, blocked: false }); });
    req.end(body);
  });
}

function checkBlocked(ip) {
  return new Promise(resolve => {
    if (!SITE.botUrl || !ip) return resolve(false);
    let u;
    try { u = new URL(SITE.botUrl + '/check?ip=' + encodeURIComponent(ip)); } catch (e) { return resolve(false); }
    const mod = u.protocol === 'https:' ? https : http;
    const req = mod.request(u, { method: 'GET', headers: { 'X-Auth-Token': SITE.secret } }, res => {
      let body = '';
      res.on('data', c => { body += c; });
      res.on('end', () => { try { resolve(!!JSON.parse(body).blocked); } catch (e) { resolve(false); } });
    });
    req.on('error', () => resolve(false));
    req.setTimeout(5000, () => { req.destroy(); resolve(false); });
    req.end();
  });
}

http.createServer((req, res) => {
  if (req.method === 'POST' && req.url === '/api/apply') {
    let body = '';
    req.on('data', c => { body += c; if (body.length > 200000) req.destroy(); });
    req.on('end', async () => {
      let data;
      try { data = JSON.parse(body); } catch (e) {
        res.writeHead(400, { 'Content-Type': 'application/json' });
        return res.end(JSON.stringify({ ok: false, error: 'bad json' }));
      }
      const age = parseInt(data.answers && data.answers.age, 10);
      if (!data.answers || !data.answers.ign || !data.answers.discord || !(age >= 13)) {
        res.writeHead(400, { 'Content-Type': 'application/json' });
        return res.end(JSON.stringify({ ok: false, error: 'invalid application (age 13+ required)' }));
      }
      data.submitterIp = clientIp(req);
      const fw = await forwardToBot(data);
      if (fw.blocked) {
        res.writeHead(403, { 'Content-Type': 'application/json' });
        return res.end(JSON.stringify({ ok: false, blocked: true, error: 'You are blocked from applying.' }));
      }
      saveApplication(data);
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ ok: true, delivered: fw.delivered }));
    });
    return;
  }

  if (req.method === 'GET' && req.url.split('?')[0] === '/api/check') {
    checkBlocked(clientIp(req)).then(blocked => {
      res.writeHead(200, { 'Content-Type': 'application/json' });
      res.end(JSON.stringify({ blocked }));
    });
    return;
  }

  let file = req.url.split('?')[0];
  if (file === '/') file = '/index.html';
  const full = path.join(ROOT, path.normalize(file));
  if (!full.startsWith(ROOT) || !fs.existsSync(full) || fs.statSync(full).isDirectory()) {
    res.writeHead(404, { 'Content-Type': 'text/plain' });
    return res.end('404 - chunk not found');
  }
  res.writeHead(200, { 'Content-Type': MIME[path.extname(full)] || 'application/octet-stream' });
  fs.createReadStream(full).pipe(res);
}).listen(PORT, () => console.log('RARSMP applications running at http://localhost:' + PORT + (SITE.botUrl ? ' | forwarding to bot: ' + SITE.botUrl : ' | bot forwarding NOT configured (site-config.json)')));
