// Renders the SVG scenes made by scenes.py to PNG with Chromium: node render.js SVG_DIR OUT_DIR
const fs = require('fs'), path = require('path');
const { chromium } = require('playwright');
const [from, to] = process.argv.slice(2);
(async () => {
  fs.mkdirSync(to, { recursive: true });
  const browser = await chromium.launch();
  const page = await browser.newPage({ viewport: { width: 1200, height: 800 } });
  for (const f of fs.readdirSync(from).filter((n) => n.endsWith('.svg'))) {
    await page.setContent('<style>body{margin:0}svg{display:block}</style>' + fs.readFileSync(path.join(from, f), 'utf8'));
    await page.screenshot({ path: path.join(to, f.replace('.svg', '.png')) });
  }
  await browser.close();
})();
