# MVP1 演示脚本（第 10 周 D4）

> 维护：颜睿卿 ｜ 更新：2026-12-01（同步 #155/#156/#169 合并后的 main）｜ 用途：D4 收口演示、第 11 周验收预演
> 原则：只演示 main 上已经合并的端点；未合并的模块单独标注，不冒充已完成。

## 一、演示前 5 分钟准备

1. **数据库**：MySQL 8 起库后，按 `db/README.md` 顺序执行 `schema.sql` → `seed.sql`。
   `seed.sql` 幂等，可重复执行；演示学生见其中 `student` 表插入的两条记录。
2. **后端**：仓库根目录 `mvn -o spring-boot:run`（默认 `http://localhost:8080`）。
   健康检查：任一端点返回 `{"code":"OK", ...}` 即视为起来了。
3. **前端**：`cd frontend && npm ci && npm run dev`（`http://127.0.0.1:5173`）。
   请求走同源 `/api`，由 vite 代理转发到 8080（后端无 CORS，开代理避开预检）。
   当前前端只有工程骨架（Issue #143 / PR #164），业务页尚未实现，演示时以浏览器 + 接口调用为主。
4. **身份头**：所有请求带 `X-Student-Id: <seed 里的演示学号>`。
   前端骨架首页可把学号写入请求层，之后自动注入。
5. **窗口**：左浏览器（前端骨架 + DevTools 的 Network）、右终端（curl）、第三屏看板。

## 二、演示主线（约 8 分钟）

### 第 1 段 · 简历上传与解析（M1，2.5 分钟）

- **操作**：`POST /api/v1/resumes`，`multipart/form-data`，字段 `file` 传一份 PDF/DOCX。
- **预期**：`201`，`data.status = PENDING_CONFIRM`，`data.parse` 四类字段齐全；
  简历里没有的类别返回空数组，不是省略（AC-4）。
- **讲解词**：上传先过格式/大小/魔数校验，再走解析；解析结果只进暂存区，正式档案一个字没动。
- **失败分支（挑一个演）**：
  - 传 `.txt` → `415 RESUME_FORMAT_UNSUPPORTED`
  - 传超限文件 → `413 RESUME_TOO_LARGE`
  - 解析超时 → `504 PARSE_TIMEOUT`，同样不写暂存、不建档

**兜底命令**：

```bash
curl -i -X POST http://localhost:8080/api/v1/resumes \
  -H "X-Student-Id: <演示学号>" \
  -F "file=@demo-resume.pdf"
```

### 第 2 段 · 确认入库与读取档案（M1，1.5 分钟）

- **操作**：把第 1 段返回的 `parse` 四类字段原样（或删掉两条）放进 `POST /api/v1/resumes/confirm`。
- **预期**：`200`，档案落库；随后 `GET /api/v1/resumes/current` 返回同一份内容。
- **空态**：换一个没上传过的学号调 `current`，返回 `200` + `"data": null`，不报错。
- **全空提交**：`confirm` 传空对象 → `422 NO_VALID_FIELD`，且校验先于任何写点。
- **讲解词**：确认页可改可删；入库是状态迁移，不是新建资源，所以是 200 不是 201。

```bash
curl -i -X POST http://localhost:8080/api/v1/resumes/confirm \
  -H "Content-Type: application/json" -H "X-Student-Id: <演示学号>" \
  -d '{"resumeId":"r_20261129_001","education":[],"skills":["Java"],"projects":[],"internships":[]}'
```

### 第 3 段 · 霍兰德问卷与画像（M2，2 分钟）

- **取题**：`GET /api/v1/holland/questions` → 30 题 + 已保存作答（续答依据）。
- **逐题保存**：`PUT /api/v1/holland/answers`，body `{"questionId":1,"option":2}`；
  题号 1–30、选项 1–4，越界是 400（契约无业务码）。
- **提交**：`POST /api/v1/holland/submissions` → `201`，返回六维分 `scores` 与 `profile`。
- **重复提交**：再提交一次 → `409 QUIZ_DUPLICATE_SUBMIT`；未答完 → `422 QUIZ_INCOMPLETE`。
- **画像读取/重生成**：`GET /api/v1/holland/profile`、`POST /api/v1/holland/profile/regenerate`。
- **讲解词**：作答逐题落库，刷新不丢；提交是一次性状态迁移，重复提交由唯一键兜住。

```bash
curl -i -X PUT http://localhost:8080/api/v1/holland/answers \
  -H "Content-Type: application/json" -H "X-Student-Id: <演示学号>" \
  -d '{"questionId":1,"option":2}'

curl -i -X POST http://localhost:8080/api/v1/holland/submissions \
  -H "X-Student-Id: <演示学号>"
```

### 第 4 段 · 岗位推荐 · 模拟面试 · 面经（M3 / M5 / M7，2.5 分钟）

**M3（#155 已合并）与 M5 三个端点（#156 `7dd278a8`、#169 `82a3f0b8`）都在 main 上，可直接演示；M7 仍未开工，只讲缺口。**

- **岗位推荐**：`GET /api/v1/jobs/recommendations`，带 `X-Student-Id`。
  `data.items[]` 每项含 `reason`（命中技能）与 `demo` 标识；无技能画像时返回空态 + 降级标记，不是 500（AC-2）。
- **外链兜底**：`GET /api/v1/jobs/{jobId}/link` 用一个失效 `jobId` → `404 JOB_LINK_INVALID`，不代表岗位不存在。
- **模拟面试开场**：`POST /api/v1/mock-interviews`，body `{"jobId":...}`；JD 不足 50 字或岗位未投递 → `400 JD_REQUIRED`（AC-4）。
  成功 `201`，`data.sessionId` + 首题（AC-1）。
- **单题作答**：`POST /api/v1/mock-interviews/{sessionId}/answers` → `200`，四维评分（专业知识/逻辑表达/项目经验/岗位匹配度）。
  极短回答 → `PARTIAL` + 低分；关键词零命中 → 该维度 0 分（AC-5，口径见 #159）。
- **归档报告**：`POST /api/v1/mock-interviews/{sessionId}/report`，幂等，重复调用返回同一份报告（AC-3，`82a3f0b8`）。
- **面经（M7）**：表结构已在 #151，实现未开 PR，不讲。

**讲解词**：评分是纯规则、不走大模型，所以可复现、可单测；超时和零命中都只降分不报错。

```bash
curl -i -X POST http://localhost:8080/api/v1/mock-interviews \
  -H "Content-Type: application/json" -H "X-Student-Id: <演示学号>" \
  -d '{"jobId":"j_001","jd":"<至少 50 字的岗位描述>"}'

curl -i -X POST http://localhost:8080/api/v1/mock-interviews/<sessionId>/answers \
  -H "Content-Type: application/json" -H "X-Student-Id: <演示学号>" \
  -d '{"questionId":1,"answer":"<一段 100 字左右的回答>"}'

curl -i -X POST http://localhost:8080/api/v1/mock-interviews/<sessionId>/report \
  -H "X-Student-Id: <演示学号>"
```

> 风险提示：第 4 段需要 `db/seed.sql` 里带 `job` 演示记录与已投递关系；没有种子数据时开场会先被 `JD_REQUIRED`/投递校验挡住，演示前必须先确认种子里有可投递岗位。

### 第 5 段 · 看板与评审闭环（1.5 分钟）

- 看板 `MVP1 开发看板`：Backlog / This Week / In Progress / Review / Done + Blocked。
- 打开 `docs/review/index.md`，展示记录 → PR → 结论的对应链。
- 强调：Done 只放有验收证据的卡；未合并的 PR 卡停在 Review；被 spec 卡住的放 Blocked。

## 三、演示口径与红线

1. 只讲 main 上存在的端点；open PR 的内容说"在评审中"。
2. 失败分支至少演一个，证明降级不是 PPT 上的字。
3. 每个模块说完停 3 秒，等评委提问，不抢话。
4. 出现环境问题（库没起、端口占用）直接说明，不现场改代码。

## 四、已知缺口（演示前必须知道）

| 缺口 | 现状 | 影响 |
|---|---|---|
| 前端业务页 | 只有脚手架（PR #164 待评审），无 M1/M2 页面 | 演示以接口 + DevTools 为主 |
| M7 面经 | #151 建表，实现未开 PR | 面经筛选、失效降级无法演示 |
| M5 AC-6 草稿保留 | 依赖前端接入，后端已备 | 断网重连场景暂不演示 |
| 演示种子数据 | `seed.sql` 是否含可投递岗位未核 | 第 4 段开场可能被校验拦住 |
