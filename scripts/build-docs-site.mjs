#!/usr/bin/env node
// 第 13 周 D7：把仓库 Markdown 渲染成静态文档站。
// 用法：node scripts/build-docs-site.mjs
// 输出：docs-site/*.html（不手写正文，正文只来自下列 Markdown 文件）

import { readFileSync, writeFileSync, mkdirSync, existsSync } from 'node:fs';
import { dirname, join } from 'node:path';

const PAGES = [
  { out: 'index.html', title: 'MVP2 总览', src: 'spec/mvp2-scope.md' },
  { out: 'plan.html', title: '任务拆解', src: 'plans/mvp2-plan.md' },
  { out: 'migration.html', title: '迁移与回滚', src: 'docs/architecture/mvp2-migration-plan.md' },
  { out: 'boundaries.html', title: '复杂任务边界', src: 'docs/review/mvp2-task-boundaries.md' },
];

const esc = (s) => s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

// 极简 Markdown 渲染：标题 / 表格 / 列表 / 代码块 / 引用 / 段落
function render(md) {
  const lines = md.split(/\r?\n/);
  const out = [];
  let i = 0;
  while (i < lines.length) {
    const line = lines[i];
    if (line.startsWith('```')) {
      const buf = [];
      i++;
      while (i < lines.length && !lines[i].startsWith('```')) buf.push(lines[i++]);
      i++;
      out.push(`<pre><code>${esc(buf.join('\n'))}</code></pre>`);
      continue;
    }
    const h = line.match(/^(#{1,6})\s+(.*)$/);
    if (h) { out.push(`<h${h[1].length}>${esc(h[2])}</h${h[1].length}>`); i++; continue; }
    if (/^\s*\|.*\|\s*$/.test(line) && i + 1 < lines.length && /^\s*\|[\s:|-]+\|\s*$/.test(lines[i + 1])) {
      const head = line.split('|').slice(1, -1).map((c) => c.trim());
      i += 2;
      const rows = [];
      while (i < lines.length && /^\s*\|.*\|\s*$/.test(lines[i])) {
        rows.push(lines[i].split('|').slice(1, -1).map((c) => c.trim()));
        i++;
      }
      out.push('<table><thead><tr>' + head.map((c) => `<th>${inline(c)}</th>`).join('') + '</tr></thead><tbody>'
        + rows.map((r) => '<tr>' + r.map((c) => `<td>${inline(c)}</td>`).join('') + '</tr>').join('') + '</tbody></table>');
      continue;
    }
    if (/^\s*[-*]\s+/.test(line) || /^\s*\d+\.\s+/.test(line)) {
      const ordered = /^\s*\d+\.\s+/.test(line);
      const items = [];
      while (i < lines.length && (/^\s*[-*]\s+/.test(lines[i]) || /^\s*\d+\.\s+/.test(lines[i]))) {
        items.push(lines[i].replace(/^\s*(?:[-*]|\d+\.)\s+/, ''));
        i++;
      }
      const tag = ordered ? 'ol' : 'ul';
      out.push(`<${tag}>` + items.map((t) => `<li>${inline(t)}</li>`).join('') + `</${tag}>`);
      continue;
    }
    if (/^>\s?/.test(line)) {
      const buf = [];
      while (i < lines.length && /^>\s?/.test(lines[i])) buf.push(lines[i++].replace(/^>\s?/, ''));
      out.push(`<blockquote>${inline(buf.join(' '))}</blockquote>`);
      continue;
    }
    if (!line.trim()) { i++; continue; }
    const buf = [line];
    i++;
    while (i < lines.length && lines[i].trim() && !/^(#{1,6}\s|```|\s*[-*]\s|\s*\d+\.\s|>)/.test(lines[i]) && !/^\s*\|/.test(lines[i])) {
      buf.push(lines[i++]);
    }
    out.push(`<p>${inline(buf.join(' '))}</p>`);
  }
  return out.join('\n');
}

function inline(s) {
  return esc(s)
    .replace(/`([^`]+)`/g, '<code>$1</code>')
    .replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
}

const shell = (title, nav, body, src, stamp) => `<!doctype html>
<html lang="zh-CN"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>${esc(title)} · Campus Career Platform</title>
<style>
:root{--bg:#0b1020;--fg:#e6ebf5;--mut:#8ea0bf;--line:#1e2942;--acc:#6aa6ff}
*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--fg);font:15px/1.75 -apple-system,"Segoe UI",System-ui,sans-serif}
header{position:sticky;top:0;background:rgba(11,16,32,.9);backdrop-filter:blur(8px);border-bottom:1px solid var(--line);padding:14px 24px}
header .t{font-weight:600;margin-right:20px}header a{color:var(--mut);text-decoration:none;margin-right:16px}header a:hover{color:var(--acc)}
main{max-width:960px;margin:0 auto;padding:28px 24px 80px}
h1{font-size:26px;margin:8px 0 20px}h2{font-size:20px;margin:32px 0 12px;padding-bottom:8px;border-bottom:1px solid var(--line)}
h3{font-size:16px;margin:24px 0 8px}
table{border-collapse:collapse;width:100%;margin:12px 0;font-size:14px}
th,td{border:1px solid var(--line);padding:8px 10px;text-align:left;vertical-align:top}th{background:#131b30}
code{background:#131b30;padding:2px 5px;border-radius:4px;font-size:13px}
pre{background:#0e1526;border:1px solid var(--line);border-radius:8px;padding:14px;overflow:auto}
pre code{background:none;padding:0}
blockquote{margin:12px 0;padding:10px 14px;border-left:3px solid var(--acc);background:#101a30;color:var(--mut)}
.src{margin:0 0 20px;color:var(--mut);font-size:13px}
footer{color:var(--mut);font-size:12px;border-top:1px solid var(--line);padding:16px 24px;text-align:center}
</style></head><body>
<header><span class="t">Campus Career Platform · MVP2 文档</span>${nav}</header>
<main>
<p class="src">源文件：<code>${esc(src)}</code> · 生成时间：${esc(stamp)}</p>
${body}
</main>
<footer>本页正文由 <code>scripts/build-docs-site.mjs</code> 从仓库 Markdown 渲染生成，请勿手改 HTML。</footer>
</body></html>`;

const stamp = new Date().toISOString().replace('T', ' ').slice(0, 19) + ' UTC';
const nav = PAGES.map((p) => `<a href="${p.out}">${esc(p.title)}</a>`).join('');
let built = 0;
for (const page of PAGES) {
  if (!existsSync(page.src)) {
    console.warn(`[skip] ${page.src} 不存在`);
    continue;
  }
  const md = readFileSync(page.src, 'utf8');
  const html = shell(page.title, nav, render(md), page.src, stamp);
  mkdirSync(dirname(join('docs-site', page.out)), { recursive: true });
  writeFileSync(join('docs-site', page.out), html, 'utf8');
  built++;
  console.log(`[ok] docs-site/${page.out} ← ${page.src}`);
}
console.log(`完成：${built}/${PAGES.length} 页`);
