// Uploads the signed Play bundle (.aab) to Google Play through the Play Developer API (no dependencies).
// Copied from Edge-IT-KY/edge-crm tools/play-upload.mjs, plus the draft-app fallback below.
// Usage: node play-upload.mjs <service-account.json> <package> <file.aab> [track=internal] [status=completed] [--dry-run]
// The service account needs release rights for the app in Play Console (Users and permissions).
// Safe to run again: a version code Play already has is reported and skipped, not an error.
// A new app that has never been published only takes "draft" releases. If Play says so, the release
// is saved as a draft instead, and someone rolls it out in Play Console once.
import { readFileSync } from 'node:fs';
import { jwt } from './play-jwt.mjs';

const args = process.argv.slice(2).filter((a) => !a.startsWith('--'));
const dry = process.argv.includes('--dry-run');
const [keyFile, pkg, aab, track = 'internal', status = 'completed'] = args;
if (!keyFile || !pkg || !aab) { console.error('usage: play-upload.mjs <service-account.json> <package> <file.aab> [track] [status] [--dry-run]'); process.exit(2); }

async function call(url, token, init = {}) {
  const r = await fetch(url, { ...init, headers: { authorization: 'Bearer ' + token, ...(init.headers || {}) } });
  const text = await r.text();
  let j; try { j = JSON.parse(text); } catch { j = { raw: text }; }
  if (!r.ok) { const e = new Error(`${r.status} ${j.error?.message || text.slice(0, 300)}`); e.status = r.status; throw e; }
  return j;
}

if (dry) { console.log(`dry run: would upload ${aab} to ${pkg}, track ${track}, status ${status}`); process.exit(0); }

const sa = JSON.parse(readFileSync(keyFile, 'utf8'));
const tok = await (await fetch('https://oauth2.googleapis.com/token', { method: 'POST', headers: { 'content-type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: jwt(sa) }) })).json();
if (!tok.access_token) { console.error('Google sign-in failed: ' + (tok.error_description || tok.error || 'no token')); process.exit(1); }
const T = tok.access_token;
const base = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${pkg}`;
try {
  const edit = await call(`${base}/edits`, T, { method: 'POST', headers: { 'content-type': 'application/json' }, body: '{}' });
  let up;
  try {
    up = await call(`https://androidpublisher.googleapis.com/upload/androidpublisher/v3/applications/${pkg}/edits/${edit.id}/bundles?uploadType=media`, T, { method: 'POST', headers: { 'content-type': 'application/octet-stream' }, body: readFileSync(aab) });
  } catch (e) {
    if (/version code .*already|already been used/i.test(e.message)) { console.log(`Play already has this version of ${pkg}; skipped.`); await call(`${base}/edits/${edit.id}`, T, { method: 'DELETE' }).catch(() => {}); process.exit(0); }
    throw e;
  }
  const setTrack = (s) => call(`${base}/edits/${edit.id}/tracks/${track}`, T, { method: 'PUT', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ track, releases: [{ name: process.env.RELEASE_NAME || undefined, status: s, versionCodes: [String(up.versionCode)] }] }) });
  let used = status;
  try {
    await setTrack(status);
    await call(`${base}/edits/${edit.id}:commit`, T, { method: 'POST' });
  } catch (e) {
    if (status === 'draft' || !/draft app/i.test(e.message)) throw e;
    console.log('Play says the app is still a draft app, so the release is saved as a draft.');
    used = 'draft';
    await setTrack('draft');
    await call(`${base}/edits/${edit.id}:commit`, T, { method: 'POST' });
  }
  console.log(`Uploaded ${pkg} versionCode ${up.versionCode} to Play (${track}, ${used}).`);
  if (used === 'draft') console.log(`::notice::Play release saved as a draft. Roll it out once in Play Console > Test and release > ${track}.`);
} catch (e) { console.error(`Play upload failed for ${pkg}: ${e.message}`); process.exit(1); }
