/**
 * C-B4 前端识图验收：DOM 断言（不看截图）
 * 1. trace-list 有项（含缩略光路 svg）；点第一条 → span-table 行 ≥8 + critical-path-bar 出现
 * 2. 2D 依赖图渲染（svg + 边 ≥5 + 关键路径链段 data-path-seg）+ 关键节点 label data-critical=1 存在
 * 3. 点 span 行 → data-selected-service 变化（signature 落点）
 * 4. 1280/390 无横向溢出
 */
import puppeteer from "puppeteer-core";

const URL = process.argv[2] || "http://127.0.0.1:4273/";
let passed = 0, failed = 0;
const ok = (n) => { passed++; console.log(`  [PASS] ${n}`); };
const bad = (n, d) => { failed++; console.log(`  [FAIL] ${n}${d ? " — " + d : ""}`); };

const browser = await puppeteer.launch({
  executablePath: "/usr/bin/chromium",
  headless: "new",
  args: ["--no-sandbox", "--disable-dev-shm-usage", "--enable-unsafe-swiftshader", "--use-gl=angle", "--use-angle=swiftshader"],
});

async function overflow(page, w, h, tag) {
  await page.setViewport({ width: w, height: h });
  await new Promise((r) => setTimeout(r, 300));
  const { doc, inner } = await page.evaluate(() => ({
    doc: document.scrollingElement.scrollWidth - document.scrollingElement.clientWidth,
    inner: [...document.querySelectorAll("*")]
      .filter((el) => !["INPUT", "TEXTAREA", "CANVAS", "SELECT"].includes(el.tagName)
        && el.clientWidth > 0 && el.scrollWidth - el.clientWidth > 2
        && !["auto", "scroll"].includes(getComputedStyle(el).overflowX)).length,
  }));
  if (doc <= 0 && inner === 0) ok(`无横向溢出 @${tag}`);
  else bad(`无横向溢出 @${tag}`, `doc=${doc} inner=${inner}`);
}

try {
  const page = await browser.newPage();
  await page.setViewport({ width: 1280, height: 900 });
  await page.goto(URL, { waitUntil: "domcontentloaded", timeout: 30000 });
  await page.waitForFunction(() => document.querySelectorAll('[data-testid="trace-item"]').length > 0, { timeout: 15000 });
  const listInfo = await page.evaluate(() => ({
    items: document.querySelectorAll('[data-testid="trace-item"]').length,
    thumbs: document.querySelectorAll('[data-testid="trace-item"] svg').length,
  }));
  ok(`trace 列表 ${listInfo.items} 条，缩略光路 svg ${listInfo.thumbs} 个`);

  await page.click('[data-testid="trace-item"]');
  await page.waitForFunction(() => document.querySelectorAll('[data-testid="span-row"]').length >= 8, { timeout: 15000 });
  await new Promise((r) => setTimeout(r, 800));
  const drawer = await page.evaluate(() => ({
    rows: document.querySelectorAll('[data-testid="span-row"]').length,
    cpBar: document.querySelector('[data-testid="critical-path-bar"]')?.textContent || "",
    critLabel: document.querySelectorAll('[data-star-node][data-critical="1"]').length,
  }));
  drawer.rows >= 8 ? ok(`span 明细 ${drawer.rows} 行`) : bad("span 明细", String(drawer.rows));
  /→.*self \d+ms/.test(drawer.cpBar) ? ok(`关键路径条：${drawer.cpBar.trim().slice(0, 60)}`) : bad("关键路径条", drawer.cpBar.slice(0, 60));
  drawer.critLabel >= 1 ? ok(`依赖图关键节点标记（data-critical=1 ×${drawer.critLabel}）`) : bad("关键节点标记", String(drawer.critLabel));

  const graphInfo = await page.evaluate(() => ({
    svg: !!document.querySelector('[data-testid="dep-graph"] svg'),
    lines: document.querySelectorAll('[data-testid="dep-graph"] line').length,
    pathSegs: document.querySelectorAll('[data-testid="dep-graph"] [data-path-seg]').length,
  }));
  graphInfo.svg && graphInfo.lines >= 5 && graphInfo.pathSegs >= 1
    ? ok(`2D 依赖图（${graphInfo.lines} 边 · 关键路径链 ${graphInfo.pathSegs} 段）`)
    : bad("2D 依赖图", JSON.stringify(graphInfo));

  // 点最后一行 span（大概率 critical red row）→ data-selected-service 非空
  const lastSvc = await page.evaluate(() => {
    const rows = [...document.querySelectorAll('[data-testid="span-row"]')];
    const r = rows.find((x) => x.className.includes('bg-alarm')) || rows[rows.length - 1];
    r.click();
    return r.children[0].textContent || "";
  });
  await new Promise((r) => setTimeout(r, 200));
  const sel = await page.evaluate(() => document.querySelector('[data-selected-service]')?.getAttribute('data-selected-service'));
  sel === lastSvc ? ok(`点 span 行 → 选中服务 ${sel}`) : bad("点 span 行 → 选中服务", `${sel} vs ${lastSvc}`);

  await overflow(page, 1280, 900, "1280px");
  await overflow(page, 390, 844, "390px");
} catch (e) {
  bad("E2E 中断", String(e).slice(0, 200));
} finally {
  await browser.close();
}

console.log(`\n===== C-B4 前端识图验收: ${passed} passed, ${failed} failed =====`);
process.exit(failed === 0 ? 0 : 1);
