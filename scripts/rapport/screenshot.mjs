// Capture d'écran d'une page via le protocole Chrome DevTools (rapport final, US-034).
// Contrairement à `chrome --screenshot`, on attend que la page soit réellement affichée,
// même si elle garde des connexions ouvertes (SSE des notifications, suivi d'intervention).
//
//   node --experimental-websocket scripts/rapport/screenshot.mjs <url> <fichier.png> [largeur] [hauteur] [attente ms]
// Variable CHROME : chemin du navigateur (Chrome ou Edge).
import { spawn } from 'node:child_process';
import { mkdtempSync, writeFileSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join, resolve } from 'node:path';

const [url, out, width = '1500', height = '850', wait = '6000'] = process.argv.slice(2);
if (!url || !out) { console.error('usage : screenshot.mjs <url> <fichier.png> [largeur] [hauteur] [attente ms]'); process.exit(2); }
const chrome = process.env.CHROME || 'C:/Program Files/Google/Chrome/Application/chrome.exe';
const profile = mkdtempSync(join(tmpdir(), 'assetpilot-cdp-'));
const port = 9300 + Math.floor(Math.random() * 500);
const proc = spawn(chrome, ['--headless=new', '--disable-gpu', '--hide-scrollbars', '--no-first-run', '--disable-extensions',
  `--user-data-dir=${profile}`, `--remote-debugging-port=${port}`, `--window-size=${width},${height}`, 'about:blank'], { stdio: 'ignore' });
const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

async function target() {
  for (let i = 0; i < 50; i++) {
    try {
      const list = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
      const page = list.find((t) => t.type === 'page');
      if (page) return page.webSocketDebuggerUrl;
    } catch { /* navigateur pas encore prêt */ }
    await sleep(200);
  }
  throw new Error('navigateur injoignable');
}

let code = 0;
try {
  const ws = new WebSocket(await target());
  await new Promise((r, j) => { ws.onopen = r; ws.onerror = j; });
  let id = 0; const pending = new Map();
  ws.onmessage = (m) => { const d = JSON.parse(m.data); if (pending.has(d.id)) { pending.get(d.id)(d); pending.delete(d.id); } };
  const send = (method, params = {}) => new Promise((r) => { const i = ++id; pending.set(i, r); ws.send(JSON.stringify({ id: i, method, params })); });
  await send('Emulation.setDeviceMetricsOverride', { width: +width, height: +height, deviceScaleFactor: 1, mobile: false });
  await send('Page.enable');
  await send('Page.navigate', { url });
  await sleep(+wait);
  const shot = await send('Page.captureScreenshot', { format: 'png' });
  writeFileSync(resolve(out), Buffer.from(shot.result.data, 'base64'));
  console.log(`capture ${out}`);
  ws.close();
} catch (e) {
  console.error(`capture impossible : ${e.message}`); code = 1;
} finally {
  proc.kill();
  await sleep(500);
  try { rmSync(profile, { recursive: true, force: true }); } catch { /* fichiers encore verrouillés */ }
  process.exit(code);
}
