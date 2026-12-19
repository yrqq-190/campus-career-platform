# T20a / T20b 前端截图（第 13 周 MVP2）

截图时间：2026-12-19，对应提交 `a64c188`（分支 `feature/issue-t20a-frontend-shell`）。

## 每张图的来源（引用时必须注明）

| 文件 | 页面 | 数据来源 | 能否当实测证据 |
|---|---|---|---|
| `01-resume.png` | /resume 简历档案 | 本地契约桩（按 `docs/architecture.md` 的响应形状自建） | 否，只能证明前端按契约渲染 |
| `02-profile-radar.png` | /profile 求职画像 + 六维雷达 | 同上 | 否 |
| `03-jobs-cards.png` | /jobs 推荐岗位 | 同上 | 否 |
| `05-applications-timeline.png` | /applications 投递记录 | 前端演示数据 | 否，MVP2-FE-4 明确要求标注 |
| `06-posts-list.png` | /posts 面经广场 | 前端演示数据 | 否 |
| `07-dashboard-stats.png` | /dashboard 数据看板 | 前端演示数据，数字由明细现算 | 否 |
| `08-interview-reminders.png` | /interview 面试提醒 | 前端演示数据 | 否 |

## 为什么没有真后端截图

后端在本机起不来：需要 JDK 17+ 与 Maven，仓库配置依赖 MySQL；本机是 JDK 1.8、无 `mvn`。
因此三张真实接口页用契约桩验证「前端按 `architecture.md` 的形状正确渲染」，**不是**后端联调。

## 复现方式

```bash
cd frontend && npm install && npm run dev      # 127.0.0.1:5173，/api 代理到 8080
node <stub>/server.mjs                        # 契约桩，STUB_MODE=OK|EMPTY|CLIENTERR|SERVERERR|SKILLMISSING
```

桩不在仓库内，属本地验证工具，不入库。
