# T20a / T20b 前端截图（第 13 周 MVP2）

截图时间：2026-12-19，对应提交 `a64c188`（分支 `feature/issue-t20a-frontend-shell`）。
其中 `01-resume.png`、`02-profile-radar.png`、`03-jobs-cards.png` 已于 **2026-12-26** 替换为真实后端联调实测截图，对应 `main @ b682fc47`；其余四张仍为 12-19 的前端演示数据截图。

## 每张图的来源（引用时必须注明）

| 文件 | 页面 | 数据来源 | 能否当实测证据 |
|---|---|---|---|
| `01-resume.png` | /resume 简历档案 | 2026-12-26 后端实测：`GET /api/v1/resumes/current` 返回 200 `CONFIRMED` 档案（经 `POST /api/v1/resumes` 上传 + `POST /api/v1/resumes/confirm` 确认） | 是，MVP2-FE-3 实测证据 |
| `02-profile-radar.png` | /profile 求职画像 + 六维雷达 | 2026-12-26 后端实测：`GET /api/v1/holland/profile` 返回 200 真实画像；六维分数来自 `POST /api/v1/holland/submissions` 响应（30 题全选「比较符合」，R/I/A/S/E/C 均 67），按前端 `stores/holland.ts` 契约写入会话缓存后渲染 | 是，MVP2-FE-3 实测证据 |
| `03-jobs-cards.png` | /jobs 推荐岗位 | 2026-12-26 后端实测：`GET /api/v1/jobs/recommendations` 返回 200，命中 `J001 Java 后端开发实习生`（命中技能：Java、SQL） | 是，MVP2-FE-3 实测证据 |
| `05-applications-timeline.png` | /applications 投递记录 | 前端演示数据 | 否，MVP2-FE-4 明确要求标注 |
| `06-posts-list.png` | /posts 面经广场 | 前端演示数据 | 否 |
| `07-dashboard-stats.png` | /dashboard 数据看板 | 前端演示数据，数字由明细现算 | 否 |
| `08-interview-reminders.png` | /interview 面试提醒 | 前端演示数据 | 否 |

## 三张实测图的后端联调方式

2026-12-26 起本地以 JDK 17 + Maven 启动 Spring Boot 默认 profile（排除 DataSource / MyBatis-Plus，走内存仓储），监听 `127.0.0.1:8080`；前端 `npm run dev` 监听 `127.0.0.1:5173`，Vite 同源代理 `/api` → `8080`。三页均经浏览器实拍，页面请求全部命中真实后端并返回 200 `code: OK`，无契约桩参与。

以下为 2026-12-19 当时的记录，现已不适用于前三张图：

> 后端在本机起不来：需要 JDK 17+ 与 Maven，仓库配置依赖 MySQL；本机是 JDK 1.8、无 `mvn`。
> 因此三张真实接口页用契约桩验证「前端按 `architecture.md` 的形状正确渲染」，**不是**后端联调。

## 复现方式

```bash
# 后端（默认 profile，内存仓储，无需 MySQL）
JAVA_HOME=<JDK17> mvn -B spring-boot:run            # 127.0.0.1:8080

# 前端
cd frontend && npm install && npm run dev           # 127.0.0.1:5173，/api 代理到 8080
node <stub>/server.mjs                             # 契约桩，仅复现 12-19 旧截图时用，STUB_MODE=OK|EMPTY|CLIENTERR|SERVERERR|SKILLMISSING
```

桩不在仓库内，属本地验证工具，不入库。
