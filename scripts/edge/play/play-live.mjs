// Edge IT Vault (Android): prints the highest version code that is fully live (status "completed") on the Google Play
// PRODUCTION track, as one number on stdout. Read-only (it opens an edit and throws it away). Prints 0 when nothing is
// live or Play does not let this service account read the production track. Used by the "Force update" workflow.
// Usage: node play-live.mjs <service-account.json> <package>
import { readFileSync } from 'node:fs';
import { jwt } from './play-jwt.mjs';

const [keyFile, pkg] = process.argv.slice(2);
if (!keyFile || !pkg) { console.error('usage: play-live.mjs <service-account.json> <package>'); process.exit(2); }
const sa = JSON.parse(readFileSync(keyFile, 'utf8'));
const tok = await (await fetch('https://oauth2.googleapis.com/token', { method: 'POST', headers: { 'content-type': 'application/x-www-form-urlencoded' }, body: new URLSearchParams({ grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer', assertion: jwt(sa) }) })).json();
if (!tok.access_token) { console.error('Google sign-in failed: ' + (tok.error_description || tok.error || 'no token')); process.exit(1); }
const h = { authorization: 'Bearer ' + tok.access_token };
const base = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${pkg}`;
const get = async (url, init = {}) => {
  const r = await fetch(url, { ...init, headers: { ...h, ...(init.headers || {}) } });
  const text = await r.text();
  return { ok: r.ok, status: r.status, json: (() => { try { return JSON.parse(text); } catch { return {}; } })(), text };
};
const edit = await get(`${base}/edits`, { method: 'POST', headers: { 'content-type': 'application/json' }, body: '{}' });
if (!edit.ok) { console.error(`Play edit refused (${edit.status}): ${edit.text.slice(0, 200)}`); console.log(0); process.exit(0); }
const track = await get(`${base}/edits/${edit.json.id}/tracks/production`);
await get(`${base}/edits/${edit.json.id}`, { method: 'DELETE' });
if (!track.ok) { console.error(`Production track not readable (${track.status}): ${track.text.slice(0, 200)}`); console.log(0); process.exit(0); }
let best = 0;
for (const r of track.json.releases || []) {
  if (r.status !== 'completed') continue;
  for (const c of r.versionCodes || []) best = Math.max(best, Number(c));
}
console.error(`production releases: ${(track.json.releases || []).map((r) => `${r.status}:${(r.versionCodes || []).join(',')}`).join(' ') || 'none'}; live code ${best}`);
console.log(best);
