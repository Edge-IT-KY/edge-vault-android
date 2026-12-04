// Sets an app's Google Play store listing (title, descriptions, icon, feature graphic) through the Play Developer API.
// Copied from Edge-IT-KY/edge-crm tools/play-listing.mjs.
// Usage: node tools/play-listing.mjs <service-account.json> <package> <listing.json> <icon.png> <feature.png> [screenshots-dir] [--dry-run]
// screenshots-dir (optional): PNG/JPEG phone screenshots, uploaded in file-name order (replaces the existing ones).
// listing.json: { "language": "en-US", "title": "...", "shortDescription": "...", "fullDescription": "..." }
// The service account needs "Manage store presence" for the app in Play Console (Users and permissions).
import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { jwt } from './play-jwt.mjs';

const args = process.argv.slice(2).filter((a) => !a.startsWith('--'));
const dry = process.argv.includes('--dry-run');
const [keyFile, pkg, listingFile, iconFile, featureFile, shotsDir] = args;
if (!keyFile || !pkg || !listingFile || !iconFile || !featureFile) { console.error('usage: play-listing.mjs <service-account.json> <package> <listing.json> <icon.png> <feature.png> [--dry-run]'); process.exit(2); }

const L = JSON.parse(readFileSync(listingFile, 'utf8'));
for (const k of ['language', 'title', 'shortDescription', 'fullDescription']) if (!L[k]) { console.error(`listing.json is missing "${k}"`); process.exit(2); }
if (L.title.length > 30) { console.error('Play titles are at most 30 characters.'); process.exit(2); }
if (L.shortDescription.length > 80) { console.error('Play short descriptions are at most 80 characters.'); process.exit(2); }
if (L.fullDescription.length > 4000) { console.error('Play full descriptions are at most 4000 characters.'); process.exit(2); }
const icon = readFileSync(iconFile), feature = readFileSync(featureFile);
const shots = shotsDir ? readdirSync(shotsDir).filter((f) => /\.(png|jpe?g)$/i.test(f)).sort().map((f) => ({ f, body: readFileSync(join(shotsDir, f)), type: /\.png$/i.test(f) ? 'image/png' : 'image/jpeg' })) : [];
if (shotsDir && (shots.length < 2 || shots.length > 8)) { console.error('Play needs 2 to 8 phone screenshots in ' + shotsDir); process.exit(2); }

if (dry) { console.log(`dry run: would set ${pkg} listing "${L.title}" (${L.language}) with icon ${icon.length} bytes, feature graphic ${feature.length} bytes and ${shots.length} phone screenshots`); process.exit(0); }

async function call(url, token, init = {}, step = '') {
  const r = await fetch(url, { ...init, headers: { authorization: 'Bearer ' + token, ...(init.headers || {}) } });
  const text = await r.text();
  let j; try { j = JSON.parse(text); } catch { j = { raw: text }; }
  if (!r.ok) throw new Error(`${step ? step + ': ' : ''}${r.status} ${j.error?.message || text.slice(0, 300)}`);
  return j;
}

const sa = JSON.parse(readFileSync(keyFile, 'utf8'));
const tok = await (await fetch('https://oauth2.googleapis.com/token', { method: 'POST', headers: { 'content-type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: jwt(sa) }) })).json();
if (!tok.access_token) { console.error('Google sign-in failed: ' + (tok.error_description || tok.error || 'no token')); process.exit(1); }
const T = tok.access_token;
const base = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${pkg}`;
const up = `https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/${pkg}`;
try {
  const edit = await call(`${base}/edits`, T, { method: 'POST', headers: { 'content-type': 'application/json' }, body: '{}' }, 'create edit');
  await call(`${base}/edits/${edit.id}/listings/${L.language}`, T, { method: 'PUT', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ language: L.language, title: L.title, shortDescription: L.shortDescription, fullDescription: L.fullDescription }) }, 'save listing text');
  for (const [type, body] of [['icon', icon], ['featureGraphic', feature]]) {
    await call(`${up}/edits/${edit.id}/listings/${L.language}/${type}?uploadType=media`, T, { method: 'POST', headers: { 'content-type': 'image/png' }, body }, 'upload ' + type);
  }
  if (shots.length) {
    await call(`${base}/edits/${edit.id}/listings/${L.language}/phoneScreenshots`, T, { method: 'DELETE' }, 'clear phone screenshots');
    for (const x of shots) await call(`${up}/edits/${edit.id}/listings/${L.language}/phoneScreenshots?uploadType=media`, T, { method: 'POST', headers: { 'content-type': x.type }, body: x.body }, 'upload screenshot ' + x.f);
  }
  await call(`${base}/edits/${edit.id}:commit`, T, { method: 'POST' }, 'commit');
  console.log(`Set the Play listing for ${pkg}: "${L.title}", icon, feature graphic${shots.length ? ` and ${shots.length} phone screenshots` : ''} (${L.language}).`);
} catch (e) { console.error(`Play listing failed for ${pkg}: ${e.message}`); process.exit(1); }
