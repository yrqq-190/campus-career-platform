# CLAUDE.md — Agent 协作规范

本文件是本地 AI Agent（Cursor / Claude Code）的入口规范，等同于 `agent-rules.md`；冲突时以 `agent-rules.md` 为准。

## 一、每次下发任务的输入三件套

1. `@spec/<对应模块>.md` 的 AC 条目
2. `@CLAUDE.md`（本文件）
3. 当前分支名

指令模板：

> 任务 T{编号}：实现 {端点/功能}，对应 {AC-x}。当前分支 {branch}。
> 约束：不得修改 spec/、db/ 与无关模块；不得新增未批准依赖；只改 {指定目录}。
> 请先生成 {AC-x} 的测试，断言：{逐条列出}。生成后暂停，等我确认再实现。

## 二、红线

- 不写未关联 Issue / spec / AC 的代码
- 不改测试断言让测试通过（测试自适配属评审拒绝项）
- 不越界修改 `spec/`、`docs/architecture.md`、`db/`、他人模块目录
- 不调用不存在的 API 或依赖（幻觉引用）
- 一个任务一个新会话，上下文只信 spec 与 plan

## 三、目录约定

- 后端代码 `src/main/java/com/campus/career/<模块>/`
- 后端测试 `src/test/java/com/campus/career/<模块>/`，类名带 AC 编号
- 前端 `frontend/`（Vue 3 + TS + Element Plus），测试放 `frontend/tests/`
- 不再向 `docs/skeletons/` 写新内容

## 四、提交规范

- 分支 `feature|fix|test|docs|spike|ci|chore|refactor/<issue-N>-<短描述>`（与 `.github/workflows/pr-structure-check.yml` 的正则一致）
- commit `feat(<模块>): <做了什么> (AC-x) #<Issue>`
- PR 按 `.github/PULL_REQUEST_TEMPLATE.md` 填全
- 合并方式：一律 `Squash and merge`（2026-12-03 组内决议）；标题保留 `(#PR)` 便于追溯


## 五、AI 幻觉黑名单（第 11 周登记，违反即评审打回）

详细案例与证伪过程见 `docs/acceptance/ai-hallucination-log.md`；以下七条按「出现即拦」执行。

1. **引用仓库里不存在的类 / 文件 / 测试名**。例：`HollandProfileMapperSqlTest` 被当成 #154 的整改证据，仓库里没有这个类。引用前必须 `git ls-files | grep <名称>` 命中源码，只命中文档不算。
2. **把群昵称、微信名当 GitHub login**。例：`s11ppo1t4` 是赵蔚的群昵称，`/users/s11ppo1t4` 404 被误判成「没有这个人、评审缺人」。评审人只认 `GET /pulls/{n}/reviews` 返回的 login；昵称对照不得写进终态表。
3. **拿上一版文本当 PR 终态**。例：索引把已合并的 #146、#173 记成 open。合并状态只取 API 的 `merged` 与 `merge_commit_sha`，每轮同步时重取，不改上一版的行。
4. **同一事实在两处各写一份**。例：索引记 #154 已合并、验收表写「#154 未合并」。PR 终态只认 `docs/review/index.md` 第 3 节，其他文档引用而不复制；确需同步的，同一次 PR 内改完。
5. **给无登录态项目补 401 / JWT**。MVP1 身份只认 `X-Student-Id`，缺省回落 `demo-student`，任何端点不返回 401；写「Token 失效」「从 JWT 取 studentId」一律判为幻觉。
6. **表名 / 字段名 / 约束名，必须先 grep `db/schema.sql` 再写进文档**
   - 案例：第 13 周 D1，把表名写成 `applications` / `interview_records` / `posts`，库里实际是单数 `application` / `interview` / `interview_note`。
   - 规则：文档中出现任何表名、字段名、索引名，先在 `db/schema.sql` 检索一次。schema 里没有的，要么是 T13 已登记的变更项，要么就是幻觉，不允许第三种情况。
7. **约束变更必须写清「替换」还是「并存」**
   - 案例：`interview_note` 若把新增 `uk_note_student_url` 与旧 `uk_note_source_url` 并存，更严的旧键会继续生效，导致「跨学生同链接」被拦成 409，新键形同虚设。
   - 规则：涉及唯一键、索引、外键的调整，一律写明 `DROP` 还是 `KEEP`，并说明并存后哪个约束实际生效。
8. **写「（无业务码）」等于没写**
   - 案例：MVP2 spec 第五节初稿有 7 行写「400（无业务码）」「404（无业务码）」，无法实施也无法验收。
   - 规则：任何失败响应必须落到具体错误码；通用场景新增通用码（如 `INVALID_ARGUMENT` / `RESOURCE_NOT_FOUND`），不允许留空白。
9. **用状态码代替字段值**。例：验收表 M2-AC-2 以「`GET /holland/profile` → 200」当作「画像四项输出齐全」，现场响应实为 `cities=[]`、`industries=[]`。写 AC 证据必须贴响应体关键字段，空数组照实写；`200` 只证明端点通，不证明字段有值。
10. **用整体结论盖住单项缺口**。例：索引写「S4 证据链闭环、无硬整改」，而严格口径 17 篇只有 1 篇通过。自查结论必须给逐项通过数并标明严格/宽松口径，不得用「闭环」「无硬整改」代替。
