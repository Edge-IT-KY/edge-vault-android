import { createSign } from 'node:crypto';

const b64 = (b) => Buffer.from(b).toString('base64url');
export function jwt(sa, now = Math.floor(Date.now() / 1000)) {
  const head = b64(JSON.stringify({ alg: 'RS256', typ: 'JWT' }));
  const body = b64(JSON.stringify({ iss: sa.client_email, scope: 'https://www.googleapis.com/auth/androidpublisher', aud: 'https://oauth2.googleapis.com/token', iat: now, exp: now + 3000 }));
  const sig = createSign('RSA-SHA256').update(head + '.' + body).sign(sa.private_key);
  return head + '.' + body + '.' + b64(sig);
}
