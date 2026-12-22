// node tools/manual/pdf.js in.html out.pdf [...]: prints the sheets of mk.py; stops when something does not fit its sheet.
const { chromium } = require('playwright');
(async () => {
  const b = await chromium.launch(); let bad = 0;
  for (let i = 2; i < process.argv.length; i += 2) {
    const p = await b.newPage({ viewport: { width: 1123, height: 794 } });
    await p.goto('file://' + process.argv[i]); await p.emulateMedia({ media: 'print' }); await p.evaluate(() => document.fonts.ready);
    // the largest type that fits every sheet; sheets with only text may go up to 12 pt
    await p.evaluate(() => { for (const s of document.querySelectorAll('.page:not(.cover):not(.opener)')) {
      const b = s.querySelector('.body'), low = b.getBoundingClientRect().bottom, right = b.getBoundingClientRect().right;
      const fits = () => [...b.querySelectorAll('p,li,td,dd,h3,h4,figcaption,section')].every(e => [...e.getClientRects()].every(q => q.bottom <= low && q.right <= right + 1));
      for (let f = s.querySelector('figure') ? 11 : 12; f >= 9; f -= .25) { b.style.setProperty('--fs', f + 'pt'); if (fits()) break; }
    } });
    const faults = await p.evaluate(() => [...document.querySelectorAll('.page')].flatMap((s, n) => {
      const r = s.querySelector('.body').getBoundingClientRect(), out = [];
      for (const e of s.querySelectorAll('.body :is(p,li,td,dd,h2,h3,h4,img,b,figcaption,section,.block,.cells>div)')) {
        if (e.closest('svg') || e.closest('.ruler')) continue;
        const q = e.getBoundingClientRect();
        if (q.width && (q.bottom > r.bottom + 1 || q.right > r.right + 12 || q.top < r.top - 1)) out.push(e);
      }
      for (const e of s.querySelectorAll('footer span')) if (e.scrollWidth > e.clientWidth + 1) out.push(e);
      for (const e of s.querySelectorAll('img')) if (!e.naturalWidth) out.push(e);
      return out.slice(0, 1).map(e => `sheet ${n + 1}: ${e.tagName} "${(e.textContent || e.src).trim().slice(0, 50)}" ${Math.round((e.getBoundingClientRect().bottom - r.bottom) / 3.78)} mm`);
    }));
    faults.forEach(f => console.error(process.argv[i], f)); bad += faults.length;
    await p.pdf({ path: process.argv[i + 1], preferCSSPageSize: true, printBackground: true, outline: true, tagged: true }); await p.close();
  }
  await b.close(); process.exitCode = bad ? 1 : 0;
})();
