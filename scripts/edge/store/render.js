// Edge IT Vault: renders the Google Play icon (512x512) and feature graphic (1024x500).
// Run from this folder with Playwright installed: node render.js. paths.json holds the emblem paths from make_icons.py.
// Output goes to fastlane/metadata/android/en-US/images/ (copy icon-512.png -> icon.png, feature graphic -> featureGraphic.png).
const { chromium } = require('playwright');
const fs = require('fs');
const P = JSON.parse(fs.readFileSync(__dirname + '/paths.json'));
// letter bbox approx x 199-384, y 0-160
function letterSvg(size, h) {
  const s = h / 160, tx = size / 2 - s * 291.5, ty = size / 2 - s * 80;
  return `<g transform="translate(${tx} ${ty}) scale(${s})">${P.letter.map(d => `<path fill="#fff" d="${d}"/>`).join('')}</g>`;
}
const icon = `<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512">
<defs><linearGradient id="g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#4F78EC"/><stop offset="1" stop-color="#3559C9"/></linearGradient></defs>
<rect width="512" height="512" fill="url(#g)"/>${letterSvg(512, 250)}</svg>`;
const tile = (size) => `<svg xmlns="http://www.w3.org/2000/svg" width="${size}" height="${size}" viewBox="0 0 ${size} ${size}">
<rect width="${size}" height="${size}" rx="${size*0.22}" fill="#436BE2"/>${letterSvg(size, size*0.5)}</svg>`;
const feature = `<!doctype html><html><head><style>
*{margin:0;box-sizing:border-box}
body{width:1024px;height:500px;font-family:Inter,sans-serif;color:#fff;
background:radial-gradient(circle at 100% 100%,#3F63D8 0,rgba(63,99,216,0) 55%),linear-gradient(135deg,#0A0660 0%,#141C78 55%,#1F2C93 100%);
display:flex;align-items:center;padding:0 88px;gap:56px;overflow:hidden}
h1{font-size:68px;font-weight:700;letter-spacing:-1px;line-height:1.05}
p{font-size:28px;color:#D5DCFA;margin-top:18px;line-height:1.35}
.t{filter:drop-shadow(0 12px 30px rgba(0,0,0,.35))}
</style></head><body><div class="t">${tile(200)}</div><div><h1>Edge IT Vault</h1><p>Your passwords, protected by Edge IT.<br>Sign in with your work account.</p></div></body></html>`;
(async () => {
  const b = await chromium.launch();
  const pg = await b.newPage({ viewport: { width: 512, height: 512 } });
  await pg.setContent(`<html><body style="margin:0">${icon}</body></html>`);
  await pg.screenshot({ path: 'icon-512.png', omitBackground: false });
  await pg.setViewportSize({ width: 1024, height: 500 });
  await pg.setContent(feature); await pg.waitForTimeout(300);
  await pg.screenshot({ path: 'feature-graphic-1024x500.png' });
  await b.close();
})();
