#!/usr/bin/env node
// 把仓库所有交付文档渲染成静态文档站（分组 + 侧边栏 + 搜索）。
// 用法：node scripts/build-docs-site.mjs
// 原则：HTML 不手写正文，正文只来自仓库 Markdown；每页顶部标源文件与生成时间。
// 说明：源文件不存在的页面自动跳过（如第 14 周文档未产出时），补齐文档后重跑即出现。

import { readFileSync, writeFileSync, mkdirSync, existsSync } from 'node:fs';

const GROUPS = [
  {
    name: '总览',
    pages: [{ file: 'docs.html', title: '文档总览', src: null }],
  },
  {
    name: 'MVP2 · 增量拆解',
    pages: [
      { file: 'mvp2-scope.html', title: '范围与 AC', src: 'spec/mvp2-scope.md' },
      { file: 'mvp2-plan.html', title: '任务拆解', src: 'plans/mvp2-plan.md' },
      { file: 'mvp2-migration.html', title: '迁移与回滚', src: 'docs/architecture/mvp2-migration-plan.md' },
      { file: 'mvp2-boundaries.html', title: '复杂任务边界', src: 'docs/review/mvp2-task-boundaries.md' },
    ],
  },
  {
    name: 'MVP1 · 验收资产',
    pages: [
      { file: 'mvp1-acceptance.html', title: '验收记录', src: 'docs/acceptance/mvp1-acceptance.md' },
      { file: 'mvp1-patch-list.html', title: '补丁清单', src: 'docs/acceptance/mvp1-patch-list.md' },
      { file: 'mvp1-badpoints.html', title: 'Spec 坏点', src: 'docs/acceptance/spec-badpoints.md' },
      { file: 'mvp1-hallucination.html', title: 'AI 幻觉日志', src: 'docs/acceptance/ai-hallucination-log.md' },
      { file: 'mvp1-demo-script.html', title: '演示脚本', src: 'docs/demo/mvp1-demo-script.md' },
      { file: 'mvp1-rollback.html', title: '演示基线回滚', src: 'docs/demo/mvp1-rollback.md' },
      { file: 'mvp1-s4.html', title: 'PR 闭环自查', src: 'docs/review/s4-selfcheck.md' },
    ],
  },
  {
    name: '第 14 周 · 冲刺资产',
    pages: [
      { file: 't13-execution.html', title: '迁移执行与门禁', src: 'docs/review/t11-migration-execution.md' },
      { file: 'mvp2-regression.html', title: '回归证据', src: 'docs/review/mvp2-regression-evidence.md' },
      { file: 'mvp2-context.html', title: '上下文规则', src: 'docs/review/mvp2-context-rules.md' },
      { file: 'pr-crossmodule.html', title: '跨模块检查', src: 'docs/review/pr-mvp2-crossmodule.md' },
    ],
  },
  {
    name: '规范与协作',
    pages: [
      { file: 'mvp1-scope.html', title: 'MVP1 全局 AC 表', src: 'spec/mvp1-scope.md' },
      { file: 'claude.html', title: '协作规则与幻觉黑名单', src: 'CLAUDE.md' },
    ],
  },
];

const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
const inline = (s) => {
  const codes = [];
  const t = esc(s)
    .replace(/`([^`]+)`/g, (_, c) => { codes.push(c); return `\u0000${codes.length - 1}\u0000`; })
    .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>');
  return t.replace(/\u0000(\d+)\u0000/g, (_, i) => `<code>${codes[+i]}</code>`);
};

function render(md) {
  const lines = md.split(/\r?\n/); const out = []; let i = 0;
  while (i < lines.length) {
    const line = lines[i];
    if (line.startsWith('```')) {
      const buf = []; i++;
      while (i < lines.length && !lines[i].startsWith('```')) buf.push(lines[i++]);
      i++; out.push(`<pre><code>${esc(buf.join('\n'))}</code></pre>`); continue;
    }
    const h = line.match(/^(#{1,6})\s+(.*)$/);
    if (h) { out.push(`<h${h[1].length}>${inline(h[2])}</h${h[1].length}>`); i++; continue; }
    if (/^\s*\|.*\|\s*$/.test(line) && i + 1 < lines.length && /^\s*\|[\s:|-]+\|\s*$/.test(lines[i + 1])) {
      const head = line.split('|').slice(1, -1).map(c => c.trim()); i += 2;
      const rows = [];
      while (i < lines.length && /^\s*\|.*\|\s*$/.test(lines[i])) { rows.push(lines[i].split('|').slice(1, -1).map(c => c.trim())); i++; }
      out.push('<div class="tw"><table><thead><tr>' + head.map(c => `<th>${inline(c)}</th>`).join('') + '</tr></thead><tbody>'
        + rows.map(r => '<tr>' + r.map(c => `<td>${inline(c)}</td>`).join('') + '</tr>').join('') + '</tbody></table></div>');
      continue;
    }
    if (/^\s*[-*]\s+/.test(line) || /^\s*\d+\.\s+/.test(line)) {
      const ordered = /^\s*\d+\.\s+/.test(line); const items = [];
      while (i < lines.length && (/^\s*[-*]\s+/.test(lines[i]) || /^\s*\d+\.\s+/.test(lines[i]))) items.push(lines[i++].replace(/^\s*(?:[-*]|\d+\.)\s+/, ''));
      const tag = ordered ? 'ol' : 'ul';
      out.push(`<${tag}>` + items.map(t => `<li>${inline(t)}</li>`).join('') + `</${tag}>`); continue;
    }
    if (/^>\s?/.test(line)) {
      const buf = []; while (i < lines.length && /^>\s?/.test(lines[i])) buf.push(lines[i++].replace(/^>\s?/, ''));
      out.push(`<blockquote>${inline(buf.join(' '))}</blockquote>`); continue;
    }
    if (!line.trim()) { i++; continue; }
    const buf = [line]; i++;
    while (i < lines.length && lines[i].trim() && !/^(#{1,6}\s|```|\s*[-*]\s|\s*\d+\.\s|>)/.test(lines[i]) && !/^\s*\|/.test(lines[i])) buf.push(lines[i++]);
    out.push(`<p>${inline(buf.join(' '))}</p>`);
  }
  return out.join('\n');
}

const stamp = new Date().toISOString().replace('T', ' ').slice(0, 19) + ' UTC';
const allPages = GROUPS.flatMap(g => g.pages.map(p => ({ ...p, group: g.name })));

const sidebar = (cur) => GROUPS.map((g) => {
  const pages = g.pages.filter((p) => !p.src || existsSync(p.src));
  if (!pages.length) return '';
  return `<div class="grp"><div class="gt">${esc(g.name)}</div>`
    + pages.map(p => `<a class="ln${p.file === cur ? ' on' : ''}" href="${p.file}" data-k="${esc((p.title + ' ' + (p.src || '')).toLowerCase())}">${esc(p.title)}</a>`).join('')
    + '</div>';
}).join('');

const CSS = `
:root{--bg:#0a0f1c;--panel:#0f1728;--fg:#e6ebf5;--mut:#8ea0bf;--line:#1b2540;--acc:#5b8cff;--ok:#3fbf87;--warn:#f0b34a}
*{box-sizing:border-box}html,body{margin:0}
body{background:var(--bg);color:var(--fg);font:15px/1.78 -apple-system,"Segoe UI",system-ui,sans-serif}
.wrap{display:flex;min-height:100vh}
aside{width:268px;flex:0 0 268px;border-right:1px solid var(--line);background:var(--panel);padding:18px 14px;position:sticky;top:0;height:100vh;overflow:auto}
.brand{font-weight:700;font-size:15px;margin:2px 6px 14px;letter-spacing:.2px}
.brand small{display:block;color:var(--mut);font-weight:400;font-size:12px;margin-top:4px}
.home{display:block;margin:0 6px 14px;padding:7px 10px;border:1px solid var(--line);border-radius:8px;background:#131d33;color:#cfe0ff;text-decoration:none;font-size:12.5px}
.home:hover{background:#1a2742;color:#fff}
.home-m{display:none}
.search{width:100%;margin:0 0 14px;padding:8px 10px;border-radius:8px;border:1px solid var(--line);background:#0b1324;color:var(--fg);font-size:13px;outline:none}
.search:focus{border-color:var(--acc)}
.grp{margin-bottom:16px}.gt{color:var(--mut);font-size:11.5px;letter-spacing:.6px;text-transform:uppercase;margin:0 6px 6px}
.ln{display:block;padding:6px 10px;border-radius:7px;color:#c6d2ea;text-decoration:none;font-size:13.5px}
.ln:hover{background:#131d33;color:#fff}.ln.on{background:#17233d;color:#fff;box-shadow:inset 2px 0 0 var(--acc)}
main{flex:1;min-width:0;padding:34px 40px 90px;max-width:1020px}
.crumb{color:var(--mut);font-size:12.5px;margin-bottom:6px}
.src{margin:0 0 26px;padding:9px 12px;border:1px solid var(--line);border-radius:8px;background:#0d1526;color:var(--mut);font-size:12.5px;word-break:break-all}
h1{font-size:27px;margin:6px 0 14px;letter-spacing:.2px}
h2{font-size:20px;margin:36px 0 12px;padding-bottom:8px;border-bottom:1px solid var(--line)}
h3{font-size:16.5px;margin:26px 0 8px;color:#dbe6fb}
p{margin:10px 0}hr{border:0;border-top:1px solid var(--line);margin:26px 0}
.tw{overflow:auto;margin:14px 0}
table{border-collapse:collapse;width:100%;font-size:13.5px}
th,td{border:1px solid var(--line);padding:8px 10px;text-align:left;vertical-align:top}th{background:#131d33;position:sticky;top:0}
code{background:#131d33;padding:2px 5px;border-radius:4px;font-size:12.5px}
pre{background:#0c1424;border:1px solid var(--line);border-radius:9px;padding:14px;overflow:auto}pre code{background:none;padding:0}
blockquote{margin:14px 0;padding:10px 14px;border-left:3px solid var(--acc);background:#101a2f;color:#b9c7e0}
.cards{display:grid;grid-template-columns:repeat(auto-fill,minmax(240px,1fr));gap:14px;margin:18px 0}
.card{display:block;padding:16px;border:1px solid var(--line);border-radius:12px;background:#0f1728;text-decoration:none;color:inherit;transition:.15s}
.card:hover{border-color:var(--acc);transform:translateY(-2px)}
.card b{display:block;font-size:14.5px;margin-bottom:6px}.card span{color:var(--mut);font-size:12.5px}
.kpi{display:grid;grid-template-columns:repeat(auto-fit,minmax(150px,1fr));gap:12px;margin:18px 0}
.kbox{border:1px solid var(--line);border-radius:12px;padding:14px;background:#0f1728}
.kbox i{display:block;color:var(--mut);font-size:12px;font-style:normal;margin-bottom:6px}
.kbox b{font-size:22px;letter-spacing:.4px}.kbox b.ok{color:var(--ok)}.kbox b.warn{color:var(--warn)}
footer{margin-top:60px;padding-top:16px;border-top:1px solid var(--line);color:var(--mut);font-size:12px}
@media(max-width:860px){aside{display:none}.home-m{display:inline-block;margin:0 0 14px;padding:7px 12px;border:1px solid var(--line);border-radius:8px;background:#131d33;color:#cfe0ff;text-decoration:none;font-size:12.5px}main{padding:24px 18px 70px}}
`;

const shell = (title, cur, src, body) => `<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(title)} · Campus Career Platform 文档站</title><style>${CSS}</style></head>
<body><div class="wrap">
<aside>
  <div class="brand">Campus Career Platform<small>MVP1 验收 · MVP2 冲刺 · 统一文档站</small></div>
  <a class="home" href="index.html">← 返回求职首页</a>
  <input class="search" id="q" placeholder="搜索文档标题…" autocomplete="off">
  <nav id="nav">${sidebar(cur)}</nav>
</aside>
<main>
  <a class="home-m" href="index.html">← 求职首页</a>
  <div class="crumb">${esc(allPages.find(p => p.file === cur)?.group || '')}</div>
  ${src ? `<div class="src">源文件：<code>${esc(src)}</code> · 生成时间：${esc(stamp)}</div>` : ''}
  ${body}
  <footer>本页由 <code>scripts/build-docs-site.mjs</code> 从仓库 Markdown 渲染生成，请勿手改 HTML；改文档后重跑脚本即可同步。</footer>
</main></div>
<script>
const q=document.getElementById('q'),nav=document.getElementById('nav');
q&&q.addEventListener('input',()=>{const v=q.value.trim().toLowerCase();
 nav.querySelectorAll('.grp').forEach(g=>{let n=0;g.querySelectorAll('.ln').forEach(a=>{const hit=!v||a.dataset.k.includes(v);a.style.display=hit?'':'none';if(hit)n++});g.style.display=n?'':'none'})});
</script></body></html>`;

function homePage() {
  const cards = (gname) => GROUPS.filter(g => g.name === gname)[0].pages
    .filter(p => !p.src || existsSync(p.src))
    .map(p => `<a class="card" href="${p.file}"><b>${esc(p.title)}</b><span>${esc(p.src || '站点首页')}</span></a>`).join('');
  const body = `
<h1>文档站总览</h1>
<blockquote>本页与仓库文档同源：所有内容由 Markdown 渲染生成，修改文档后重跑 <code>node scripts/build-docs-site.mjs</code> 即同步，不存在两处各写。</blockquote>
<div class="kpi">
  <div class="kbox"><i>MVP1 AC 总数</i><b>54</b></div>
  <div class="kbox"><i>通过 / 整改 / 豁免</i><b class="ok">28</b> <span style="color:var(--mut)">/</span> <b class="warn">24</b> <span style="color:var(--mut)">/</span> <b>1</b></div>
  <div class="kbox"><i>MVP2 AC</i><b>16</b></div>
  <div class="kbox"><i>MVP2 任务</i><b>12</b></div>
  <div class="kbox"><i>新增错误码</i><b>8</b></div>
  <div class="kbox"><i>回滚脚本</i><b>8</b></div>
</div>
<h2>求职小网站</h2>
<div class="cards"><a class="card" href="careers.html"><b>校园职途 · 岗位推荐</b><span>求职网站演示首页（演示数据）</span></a></div>
<h2>MVP2 · 增量拆解</h2><div class="cards">${cards('MVP2 · 增量拆解')}</div>
<h2>MVP1 · 验收资产</h2><div class="cards">${cards('MVP1 · 验收资产')}</div>
<h2>第 14 周 · 冲刺资产</h2><div class="cards">${cards('第 14 周 · 冲刺资产')}</div>
<h2>规范与协作</h2><div class="cards">${cards('规范与协作')}</div>
<h2>说明</h2>
<ul>
  <li>数据口径：MVP1 通过 28 / 整改 24 / 豁免 1（M2-AC-2 于 2026-12-10 由验收人复验改判通过）。</li>
  <li>MVP2 新增错误码 8 个，详见 <a href="mvp2-scope.html">范围与 AC</a>。</li>
  <li>回滚脚本 8 个，执行顺序见 <a href="mvp2-migration.html">迁移与回滚</a> §3.1。</li>
  <li>第 14 周文档产出后重跑脚本即自动出现在「冲刺资产」分组。</li>
</ul>`;
  return shell('文档总览', 'docs.html', null, body);
}

// 首页 = 求职小网站（frontend/public/careers.html），只做最小注入：文档入口 + 窄屏适配 + 页脚链接。
const CAREERS_SRC = 'frontend/public/careers.html';
function careersHome() {
  if (!existsSync(CAREERS_SRC)) return null;
  let html = readFileSync(CAREERS_SRC, 'utf8');
  if (!html.includes('data-injected="site-nav"')) {
    html = html.replace(
      '</head>',
      '<style data-injected="site-nav">@media(max-width:820px){header .nav>span{display:none}.logo,.btn-sm{white-space:nowrap}}</style>\n</head>',
    );
    html = html.replace(
      '<div class="sp"></div>',
      '<div class="sp"></div>\n    <a class="btn btn-g btn-sm" href="docs.html" style="text-decoration:none;white-space:nowrap">项目文档</a>',
    );
    html = html.replace(
      '</footer>',
      '<div style="max-width:1200px;margin:0 auto;padding:0 0 20px;font-size:12px;color:#7c8aa5">'
      + '本站为课程演示站点，数据均为演示样例。<a href="docs.html" style="color:#2f5fd0">项目文档</a>'
      + ' · 生成时间：' + esc(stamp) + ' · 源文件：frontend/public/careers.html</div></footer>',
    );
  }
  return html;
}

mkdirSync('docs-site', { recursive: true });
const careers = careersHome();
if (careers) {
  writeFileSync('docs-site/index.html', careers, 'utf8');
  writeFileSync('docs-site/careers.html', careers, 'utf8');
} else {
  console.warn('未找到 ' + CAREERS_SRC + '，首页回落到文档总览');
  writeFileSync('docs-site/index.html', homePage(), 'utf8');
}
writeFileSync('docs-site/docs.html', homePage(), 'utf8');
let n = careers ? 2 : 1; const skipped = [];
for (const p of allPages) {
  if (!p.src) continue;
  if (!existsSync(p.src)) { skipped.push(p.src); continue; }
  const md = readFileSync(p.src, 'utf8');
  writeFileSync('docs-site/' + p.file, shell(p.title, p.file, p.src, render(md)), 'utf8');
  n++;
}
console.log(`已生成 ${n} 页 → docs-site/（首页 = 求职网站 careers.html，文档总览 = docs.html）`);
if (skipped.length) console.log('跳过（文件尚未产出，产出后重跑即出现）：\n  ' + skipped.join('\n  '));
