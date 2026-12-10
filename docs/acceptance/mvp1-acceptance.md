# MVP1 验收记录（mvp1-acceptance）

> 依据《11 MVP1 强评审》P5 / P16。**第 6 节只能验收人填写并署名，被验收方不可自填「通过」。**

## 1. 基本信息

| 项目 | 内容 |
|---|---|
| 被验收方 | A 组（陈雪、贾小舒、赵蔚、卢果、颜睿卿、熊尚华） |
| 验收方 | 第六组 |
| 验收人 | 第六组 **李昕彤**（`Eternity1022`），下结论并署名 |
| 记录人 | 第六组 **钱斓轩**（`Ransoo-1019`），填第 3/4/5 节执行记录 |
| 验收日期 | **2026-12-06 21:00（现场交叉验收）**，现场记录留存时间戳 2026-12-06 13:14 GMT；2026-12-04 为交付前自检实跑日期 |
| 仓库 | https://github.com/yrqq-190/campus-career-platform（main） |
| 演示基线 | 验收时远端 `main` = `0985922`；现场按 `mvp1-demo` 标签（`266b2637`）`git reset --hard` 后运行；自检材料取自 `83a9a04`。`0985922` 与 `266b2637` 之间仅 `docs/`、`spec/`、`CLAUDE.md` 提交，`src/` 无差异 |
| MVP1 范围 | 见 `spec/mvp1-scope.md` |
| 演示形态 | 纯后端 API：逐步展示 HTTP 状态码与响应体作证据（不补前端业务页面） |

> 填写责任：被验收方填组别与日期，验收方补全角色。

> **材料口径说明**：本文中《验收演示.txt》为第六组现场记录材料，属**仓库外文件、未入库**（已核 main 文件树 307 个文件，含「验收」「演示」路径 0 条、`.txt` 0 个）。第 3 节与第 6 节引用该材料处，均指此仓库外记录，不构成「引用仓库文件」的证据链。

## 2. 演示环境自检

| 检查项 | 结果 | 证据 |
|---|---|---|
| 依赖就绪（JDK / Maven 版本） | **JDK 17.0.21.1（Temurin）+ Maven 3.9.16**，已就绪 | `java -version`、`mvn -v` 输出；`mvn -B test` → `Tests run: 141, Failures: 0, Errors: 0, Skipped: 0`，`BUILD SUCCESS`（49s，23 个测试类） |
| 数据库就绪（运行方式 + 初始化） | **演示不需要数据库**：默认 profile 排除 `DataSourceAutoConfiguration` 与 MyBatis-Plus 自动配置，数据层走内存仓储；**仓库未引入 H2**，测试全部用 Mockito/mock，不连库 | `src/main/resources/application.yml`（`spring.autoconfigure.exclude`）；`pom.xml` 无 H2 依赖；`MybatisProfileRepositoryTest` 用 mock Mapper |
| 端口占用情况 | **8080**，实测已监听 | `server.port: 8080`；`curl :8080/api/v1/resumes/current` → 200 |
| 演示数据就绪（seed 结果） | **无需 seed**：岗位库（J001 可达 / J003 失效，均带 `isDemo`）、霍兰德 30 题题库、面经 6 条随启动加载 | `JobCatalog`、`InterviewNoteListAC1Test`；`GET /jobs/recommendations` 返回 `isDemo=true` |
| 演示前基线 | 现场执行 `git fetch --tags && git reset --hard mvp1-demo`（=`266b2637`）后再 `mvn spring-boot:run` | 验收记录第 3 节步骤 1（现场 TXT 记录为仓库外材料，未入库） |
| 回滚方式 | 代码回滚：`git fetch --tags && git reset --hard mvp1-demo`，实测 HEAD 回到 `266b2637`、`git status --short` 为空，约 2 秒。前端重建：`cd frontend && npm ci && npm run build`，实测 217 包、9.74 s、`dist` 8 文件 1.4 MB。数据重置：默认 profile 不连库（内存仓储，进程重启即恢复初始数据），无需执行 SQL。环境重建：`mvn -B spring-boot:run`，本机实测起在 8080（D 层「验收机环境」未验证）。 | `docs/demo/mvp1-rollback.md` 第 1、2、5 节；A（代码回滚）、B（前端重建）两层实测通过，C（数据重置，需 MySQL）、D（验收机环境重建）在该文档中标「未验证」，如实登记、不代填 |

> 填写责任：被验收方提供，验收方核实。跑不起来如实记「阻塞」，补丁列 P0，不得跳过自检。

> **验收方核实（第六组）**：依赖、端口、演示数据与回滚方式（A 代码回滚、B 前端重建）核实通过；C（数据重置，需 MySQL）与 D（验收机环境重建）按被验收方登记记「未验证」。自检未发现阻塞。

## 3. 演示脚本执行记录

| 步骤 | 操作 | 预期 | 实际 | 证据 | 结论 |
|---|---|---|---|---|---|
| 1 | 现场冷启动 `mvn spring-boot:run` | 服务启动并监听 8080 | TXT 记录先执行 `git reset --hard mvp1-demo`（`266b2637`），再启动服务；随后上传返回 201，确认服务已在 8080 运行 | 《验收演示.txt》 | 通过 |
| 2 | 上传简历 `test.pdf` | 201 + `PENDING_CONFIRM` | HTTP **201**；`requestId=d876e7c2`；`status=PENDING_CONFIRM`；education、skills、projects、internships 四类字段均返回 | TXT；requestId `d876e7c2` | 通过 |
| 3 | 确认简历 | 200 + `CONFIRMED` | HTTP **200**；`requestId=8a391cd3`；`status=CONFIRMED`；`skillCount=4` | TXT；requestId `8a391cd3` | 通过 |
| 4 | 作答 30 题 | 30 次 PUT 均完成 | 循环执行 1–30 题，终端输出「30题已答完」；逐题响应被管道丢弃，未保留每题状态码 | TXT | 部分验证 |
| 5 | 提交画像 | 返回六维分数 | HTTP **201**；`requestId=909800a6`；R/I/A/S/E/C 均为 33；返回四个方向及技能缺口；`cities=[]`、`industries=[]` | TXT；requestId `909800a6` | 通过 |
| 6 | 推荐列表 | 200 + 命中理由 + 演示标识 | HTTP **200**；`requestId=8ab582fd`；J001 命中 Java、SQL、Spring Boot；J001/J003 均 `isDemo=true`；J003 `linkStatus=INVALID` | TXT；requestId `8ab582fd` | 通过 |
| 7 | 失效外链 J003 | 404 `JOB_LINK_INVALID` + 重检信息 | HTTP **404**；`requestId=e5571ca9`；返回 `JOB_LINK_INVALID`、`retryKeyword` 与 `retryUrl` | TXT；requestId `e5571ca9` | 通过 |
| 8 | 可达外链 J001（对照） | 200 + `sourceUrl` | HTTP **200**；`requestId=bd15da84`；返回 `jobId=J001` 与 `sourceUrl` | TXT；requestId `bd15da84` | 通过 |
| 9 | TXT 格式拦截 | 415 格式不支持 | 抽查备用步骤，现场未执行、未留存截图；改以自动化证据核对（`ResumeControllerTest.java:77-102`） | 无现场截图 | 未验证（改以测试证据） |
| 10 | 空 JD 拦截 | 400 `JD_REQUIRED` | 抽查备用步骤，现场未执行、未留存截图；改以自动化证据核对（`MockInterviewStartAC4Test.java:30-48`） | 无现场截图 | 未验证（改以测试证据） |

> 现场记录：验收演示 TXT 与两张 PowerShell 结果截图，时间戳 2026-12-06 13:14 GMT。第 4 步逐题响应未留存、第 9/10 步未执行，均如实登记，不代填为通过。

> 填写责任：验收方记录人填。

## 4. AC 逐条验收

> **本表填写分工**：「演示状态」「实际 / 证据」两列由被验收方（卢果）提供，依据 54 条全局编号逐条实测或对应到测试类方法；「结论」列由验收方填写并署名，被验收方不自填。
> 「预期」列为 `spec/mvp1-scope.md` 总表原文的一行摘要，用于对照，不构成验收判断。

| AC | 演示状态 | 预期 | 实际 / 证据 | 结论 |
|---|---|---|---|---|
| M1-AC-1 | 可演示（实测） | 完整链路解析成功 | `POST /api/v1/resumes` → **201**，`data.status=PENDING_CONFIRM`，四类字段均为数组 | 通过 |
| M1-AC-2 | 可演示（实测） | 确认后写入并在下游生效 | `POST /resumes/confirm` → **200**；随后 `GET /resumes/current` → **200**，内容一致 | 通过 |
| M1-AC-3 | 可演示（实测） | 超过 10MB → 413 | 11MB PDF → **413** `RESUME_TOO_LARGE` | 通过 |
| M1-AC-4 | 可演示（测试） | 四类字段部分为空仍成功 | `ResumeParseFallbackControllerTest#ac4EmptyCategoriesReturned` | 通过 |
| M1-AC-5 | 可演示（实测） | 格式不支持 → 415 | txt 文件 → **415** `RESUME_FORMAT_UNSUPPORTED` | 通过 |
| M1-AC-6 | 可演示（测试） | 30s×3 次后 504 | `ResumeParseFallbackControllerTest#ac6Timeout`（桩提速，非真等 92 秒） | 通过 |
| M1-AC-7 | 可演示（测试） | 模型输出不合法 → 502 | `#ac7NaturalLanguage`、`#ac7MissingRequiredField` | 通过 |
| M1-AC-8 | 可演示（测试） | 未抽到有效字段 → 422 | `#ac8NoValidField` | 通过 |
| M1-AC-9 | 可演示（测试） | 失败时档案不被破坏 | `#ac9ArchiveUntouched` | 通过 |
| M2-AC-1 | 可演示（实测） | 答完 30 题得六维分数 | `POST /api/v1/holland/submissions` → **201**，`scores={"R":60,"I":40,"A":73,"S":27,"E":60,"C":40}` | 通过 |
| M2-AC-2 | 可演示（实测） | 画像四项输出齐全 | 2026-12-10 复查：`PUT /api/v1/holland/profile/intent` → **200**（`cities=["杭州","苏州"]`、`industries=["互联网"]`）→ 30 题 `PUT /holland/answers` 全 **200** → `POST /holland/submissions` → **201** → `GET /holland/profile` → **200**，`cities`/`industries` 原样返回，四项齐全（#201 `12cbad4`、#202 `3c92d6b`，main `e0d3ba5`） | 通过（2026-12-10 复查，验收人 李昕彤） |
| M2-AC-3 | 可演示（实测） | 重新生成替换旧画像 | `POST /api/v1/holland/profile/regenerate` → **200**（总表端点列写错，见附录 A.2） | 通过 |
| M2-AC-4 | 可演示（测试） | 中途退出可续答 | `QuizControllerTest#resumeFromSeventeenth` | 通过 |
| M2-AC-5 | 可演示（测试） | 技能缺失记降级标记 | `ProfileControllerTest#skillGapsIsMarkerWhenSkillsEmpty` | 通过 |
| M2-AC-6 | 可演示（实测） | 未答完提交 → 422 | 少答一题提交 → **422** `QUIZ_INCOMPLETE` | 通过 |
| M2-AC-7 | 可演示（实测） | 重复提交 → 409 | 二次提交 → **409** `QUIZ_DUPLICATE_SUBMIT`（此前无自动化用例，本次实测补上） | 通过 |
| M2-AC-8 | 可演示（测试） | 计分无法回溯 → 500 | `ProfileSynthesizerTest#untraceableScoresRejected`（构造每维 4 条 trace 断言抛 `ScoreNotTraceableException`）；链路三处校验：`QuizService` 提交前、`ProfileSynthesizer` 合成前、`ProfileExceptionAdvice` 映射 500。正常请求不可达，需构造损坏数据 | 整改（缺 HTTP 500 贯通证据） |
| M3-AC-1 | 可演示（实测） | 卡片展示命中技能理由 | `GET /api/v1/jobs/recommendations` → **200**，`reason="命中技能：Java、Spring Boot"` | 通过 |
| M3-AC-2 | 可演示（测试） | 无技能 → 空态标记 | `JobRecommendationControllerTest#noSkillsMarksProfileSkillMissing` | 通过 |
| M3-AC-3 | 可演示（实测） | 外链失效 → 404 + 重检入口 | `GET /api/v1/jobs/J003/link` → **404** `JOB_LINK_INVALID`，带 `retryKeyword`、`retryUrl` | 通过 |
| M3-AC-4 | 可演示（实测） | 演示数据带标识 | 推荐列表响应含 `isDemo=true` | 通过 |
| M3-AC-5 | 可演示（测试） | 技能完整但无命中 → 空态 | `JobRecommendationControllerTest#noMatchKeepsStatusNull` | 通过 |
| M4-AC-1 | **未实现** | 已查看 → 已约面 | 无 `application` 业务包；`application` 表已建但无代码 | 整改 |
| M4-AC-2 | **未实现** | 重复登记 → 409 | 同上 | 整改 |
| M4-AC-3 | **未实现** | 非法状态流转 → 409 | 同上 | 整改 |
| M4-AC-4 | 不演示 | 返回页面不自动变已投递 | 前端仅骨架（#164），无业务页 | 整改 |
| M4-AC-5 | **未实现** | 已投递 → 已约面 | 同 M4-AC-1 | 整改 |
| M5-AC-1 | 可演示（实测） | 成功开启面试 | `POST /api/v1/mock-interviews` → **201**，返回 `sessionId` 与首题 | 通过 |
| M5-AC-2 | 可演示（实测） | 单题作答与评分 | `POST /mock-interviews/{id}/answers` → **200**，`score=100`、`scoreStatus=COMPLETE` | 通过 |
| M5-AC-3 | 可演示（实测） | 生成报告并归档（幂等） | `POST /mock-interviews/{id}/report` → **201**；重复调用仍 **201** | 通过 |
| M5-AC-4 | 可演示（实测） | JD 为空 → 400 | 空 `{}` 请求 → **400** `JD_REQUIRED` | 通过 |
| M5-AC-5 | 可演示（实测） | 极短且零命中 → 低分 | 作答「不知道」→ **200**，`score=0`、`scoreStatus=PARTIAL` | 通过 |
| M5-AC-6 | 不演示 | 网络中断草稿保留 | 前端仅骨架 | 整改（前端仅骨架，无业务页） |
| M6-AC-1 | **未实现** | 成功登记面试 | 无 `interview` 业务包 | 整改 |
| M6-AC-2 | **未实现** | 多级提醒 5 个节点 | 无调度实现 | 整改 |
| M6-AC-3 | **未实现** | 复盘提醒 | 同上 | 整改 |
| M6-AC-4 | **未实现** | 导出 `.ics` | 同上 | 整改 |
| M6-AC-5 | **未实现** | 取消后阻断提醒 | 同上 | 整改 |
| M6-AC-6 | **未实现** | 发送失败重试 3 次 | 同上 | 整改 |
| M6-AC-7 | **未实现** | 重复触发幂等 | 同上 | 整改 |
| M6-AC-8 | **未实现** | 无出发时间降级 | 同上 | 整改 |
| M6-AC-9 | **未实现** | 改期后提醒重算 | 同上 | 整改 |
| M7-AC-1 | 可演示（实测） | 筛选实时返回、仅给外链 | `GET /api/v1/interview-notes` → **200**，`total=6`，每项只有 `url` 无正文 | 通过 |
| M7-AC-2 | **未实现** | 外链有效 → 打开原页 | 无 `/interview-notes/{id}/reachability` 端点 | 整改 |
| M7-AC-3 | 可演示（测试） | 无匹配 → 空态不崩 | `InterviewNoteListAC3Test#noMatchReturnsEmpty` | 通过 |
| M7-AC-4 | **未实现** | 外链失效 → 兜底标记 | `linkStatus` 为静态字段，无主动探测 | 整改 |
| M7-AC-5 | 可演示（实测） | 演示数据带标识 | 列表响应每项含 `isDemo` | 通过 |
| M8-AC-1 | **未实现** | 四分区聚合 | 无 `dashboard` 包；`v_dashboard` 视图无代码读取 | 整改 |
| M8-AC-2 | **未实现** | 看板不提供编辑 | 同上 | 整改 |
| M8-AC-3 | **未实现** | 部分分区空态 | 同上 | 整改 |
| M8-AC-4 | **未实现** | 突出两类滞留 | 同上 | 整改 |
| M8-AC-5 | 不演示 | 就业中心只读 | 依赖 MVP2 登录态，结论写「豁免，理由见 `spec/module-08`」 | 豁免（理由见 `spec/module-08` AC-5） |
| M8-AC-6 | **未实现** | 越权 → 403 | `ErrorCode` 无 `DASHBOARD_FORBIDDEN` | 整改 |
| M8-AC-7 | **未实现** | 分区失败可重试 | 同上 | 整改 |

**汇总（演示状态，被验收方提供）**：54 条中可演示 **30** 条（实测 19 + 测试覆盖 11）、未实现 **21** 条、不演示 **3** 条。按模块：M1 9/9、M2 8/8、M3 5/5、M4 0/5、M5 5/6、M6 0/9、M7 3/5、M8 0/7。

**汇总（验收方结论，2026-12-06 现场；2026-12-10 复查更新 M2-AC-2）**：54 条中通过 **29**、整改 **24**、未验证 **0**、豁免 **1**（29 + 24 + 1 = 54）。

- 「可演示」不等于「通过」：M2-AC-8 虽可演示，按验收方口径仍记「整改」；M2-AC-2 经 2026-12-10 复查改判「通过」（见第 6 节复查备注）。
- 「不演示」不等于「豁免」：M4-AC-4、M5-AC-6 因前端仅骨架、无业务页，按未实现计入「整改」；仅 M8-AC-5 因 `spec/mvp1-scope.md` 明文豁免（依赖 MVP2 登录态，MVP1 以 NFR-3 验收）记「豁免」，不得改记通过或未验证。
- 第 3 节中未现场执行的步骤（TXT 格式拦截、空 JD 拦截）及逐题响应未留存，对应 AC 改以自动化证据支撑：M1-AC-5 → `ResumeControllerTest.java:77-102`、`ResumeFileValidatorTest.java:51-96`；M5-AC-4 → `MockInterviewStartAC4Test.java:30-48`；M2-AC-1 → 提交端点实测 201 + 六维结果。

> 填写责任：验收方填并下结论。无证据不通过；AC 歧义记入 `spec-badpoints.md`。

## 5. PR 闭环检查

17 篇记录对应 14 个 PR（#119 / #120 / #121 各两篇）。S4-3 默认采用**严格口径**：只认独立 Agent 评审评论或会话记录；若会上采用宽松口径，则 pr-140、pr-153、pr-155、pr-156、pr-163 的 S4-3 计为通过。

| 检查项 | 通过 | 整改 | 未验证 |
|---|---|---|---|
| S4-1 关联 Issue / spec / AC | 15 | 2 | 0 |
| S4-2 测试证据可复现 | 12 | 5 | 0 |
| S4-3 Agent 评审（严格口径） | 1 | 16 | 0 |
| S4-4 人工裁决明确 | 13 | 0 | 4 |
| S4-5 整改复查完整 | 13 | 1 | 3 |
| **PR 五项整体结论（严格）** | **1** | **16** | **0** |

> 宽松口径对照：PR 五项整体通过 5 篇（pr-140、pr-153、pr-155、pr-156、pr-163），整改 12 篇。最终口径以会上确认为准，未确认前按严格口径记账。

| 记录文件 | PR | 关联 Issue / spec | S4-1 | S4-2 | S4-3 | S4-4 | S4-5 | 结论 | 终态 |
|---|---|---|---|---|---|---|---|---|---|
| pr-01.md | #119 | #103；module-01 AC-1/2/6/7/8 拆分，后续由 #127/#140 闭合 | 通过 | 通过 | 整改 | 通过 | 通过 | 整改 | 已合并 `6090b4d3` |
| pr-02.md | #120 | #105；module-02 AC-1/4/6/7 | 通过 | 通过 | 整改 | 通过 | 通过 | 整改 | 已合并 `36bdbd1d` |
| pr-03.md | #121 | #106；module-02 AC-2/3/5/8 | 通过 | 通过 | 整改 | 通过 | 通过 | 整改 | 已关闭未合并；代码经 #127 |
| pr-113.md | #113 | #110；module-03 AC-1/2/3/5 骨架 | 整改 | 整改 | 整改 | 未验证 | 未验证 | 整改 | 已合并 `35ccdeca` |
| pr-116.md | #116 | #108；module-07 AC-1/3/4/5 骨架 | 通过 | 通过 | 整改 | 通过 | 通过 | 整改 | 已合并 `1f3c547c` |
| pr-119.md | #119 | #103；公共响应体与 module-01 AC-1/5 | 通过 | 整改 | 整改 | 通过 | 通过 | 整改 | 已合并 `6090b4d3` |
| pr-120.md | #120 | #105；module-02 AC-1/4/6/7 | 通过 | 整改 | 整改 | 通过 | 未验证 | 整改 | 已合并 `36bdbd1d` |
| pr-121.md | #121 | #106；module-02 AC-2/3/5/8 | 通过 | 通过 | 整改 | 通过 | 通过 | 整改 | 已关闭未合并；代码经 #127 |
| pr-124.md | #124 | #114；module-05 契约骨架 | 整改 | 整改 | 整改 | 未验证 | 未验证 | 整改 | 已合并 `6940cdb6` |
| pr-125.md | #125 | #115；module-06 契约骨架 | 通过 | 整改 | 整改 | 未验证 | 通过 | 整改 | 已合并 `60eda732` |
| pr-127.md | #127 | #104；module-01 AC-6/7/8/9 | 通过 | 通过 | 整改 | 通过 | 通过 | 整改 | 已合并 `42e994c3` |
| pr-140.md | #140 | #103；module-01 AC-2/4/8/9 | 通过 | 通过 | **通过** | 通过 | 通过 | **通过** | 已合并 `42c3a683` |
| pr-153.md | #153 | #152；spec A0/A1/A2/A3/B1/C1 | 通过 | 通过 | 未验证（严）/ 通过（宽） | 通过 | 通过 | 整改 | 已合并 `0ce2e799` |
| pr-154.md | #154 | #142；module-02 AC-3、NFR-3 | 通过 | 通过 | 未验证（严）/ 通过（宽） | 未验证 | 整改 | 整改 | 已合并 `c1d8311b`，证据链需整改 |
| pr-155.md | #155 | #110；module-03 AC-1/2/3/5 | 通过 | 通过 | 未验证（严）/ 通过（宽） | 通过 | 通过 | 整改 | 已合并 `e126b1fa` |
| pr-156.md | #156 | #114；module-05 AC-1/2/4/5 | 通过 | 通过 | 未验证（严）/ 通过（宽） | 通过 | 通过 | 整改 | 已合并 `7dd278a8` |
| pr-163.md | #163 | #110/#142/#114/#161；module-03、module-02、module-05 契约 | 通过 | 通过 | 未验证（严）/ 通过（宽） | 通过 | 通过 | 整改 | 已合并 `5d5a79e5` |

> 采信依据：PR 页面审批事件、Agent 评论与测试证据需在会议窗口逐项打开复核；本表数值为 2026-12-06 现场核对结果，严格/宽松口径由会上确认后以此表为准。

## 6. 验收结论（仅验收人填写并署名）

> 转录说明：本节按验收人提供的《第 5 组 MVP1 验收记录（第 3–6 节）》原文转录，**结论与署名一字未改**；被验收方不参与本节定性与措辞。

结论：**整改（非阻塞）**

依据：现场演示记录《验收演示.txt》与两张 PowerShell 结果截图（均 2026-12-06 13:14 GMT）；演示基线见第 1 节。

1. **可运行、演示路径成立，故不判阻塞。** 验收时远端 `refs/heads/main = 098592244fa5bb2102928fec86a8600336796cb9`（与《验收演示.txt》记录一致，`git ls-remote` 已核对）；`mvp1-demo` 标签对象指向 `266b2637`。现场按脚本完成简历上传、确认、30 题作答、画像提交、推荐列表、外链失效/可达对照，均返回预期状态码，未出现数据破坏或启动失败。
2. **28 条 AC 有可复核证据，但覆盖不完整。** M1 简历解析 9/9、M3 推荐 5/5 现场可演示；M2 与 M5 各缺 1 条；M4 投递 5 条、M6 提醒 9 条、M8 看板 6 条（另 1 条按 spec 豁免）整模块未实现，M7 面经缺 reachability 端点（2 条）。`main@0985922` 的 `src/main/java` 下仍仅 6 个 Controller（Resume / Quiz / Profile / JobRecommendation / MockInterview / InterviewNote），无 Application / Interview / Dashboard，负向判断有扫描证据。
3. **两条现场证据使结论更明确。** M2-AC-2：画像真实响应中 `"cities":[]`、`"industries":[]`，四项输出不齐全，「整改」成立（不因返回 200 而判通过）。M3-AC-4：推荐列表真实响应含 `"isDemo":true`，现场核对通过。
4. **PR 闭环未达通过线。** 17 篇记录对应 14 个 PR；S4-3 严格口径通过 1 篇、宽松口径通过 5 篇，口径需会上先定后逐篇落结论。
5. **待补证项不改变本次结论。** M2-AC-8 仅有计分器单测与 500 映射，缺 `POST /holland/submissions` 贯通 HTTP 500 的现场证据，维持「整改」，列入会后跟踪；M5-AC-5 现场实测 `score=0`、`scoreStatus=PARTIAL`，与第 4 节判定一致，维持「通过」。

署名：**李昕彤**　　日期：**2026-12-06**

> 本节由验收方填写并署名，被验收方不得自填「通过」。第 3/4/5 节由验收方记录人（钱斓轩）提供原始记录，被验收方仅做入库转录。

### 6.1 复查备注（2026-12-10，验收人 李昕彤）

- **M2-AC-2 由「整改」改判「通过」**：整改 PR #201（契约 4.2.7，`12cbad4`）与 #202（`PUT /api/v1/holland/profile/intent`，`3c92d6b`）均已合入 main。2026-12-10 在 main `e0d3ba5` 复跑：写意向 **200** → 30 题作答全 **200** → 提交 **201** → 读画像 **200**，`cities=["杭州","苏州"]`、`industries=["互联网"]` 原样保留，四项输出齐全。证据见 `docs/acceptance/evidence/m2-ac2-recheck-20261210.md`。
- 本次仅改判第 4 节 M2-AC-2 一条；第 6 节总体结论仍以 2026-12-06 现场记录为准，不因单条复查改写。

## 7. 补丁清单

| 编号 | 现象 | 优先级（P0/P1/P2） | 怎么算修好 | 负责人 |
|---|---|---|---|---|
| P1-03 | M4 投递登记未实现，全仓无 `ApplicationController` | **P0** | 实现 `POST /api/v1/applications` 与 `PATCH /{id}`，跑通 AC-1/2/3/5 | 赵蔚 |
| P1-04 | M6 面试登记与多级提醒未实现，无 `.ics` 导出 | **P0** | 实现登记/改期/取消与导出，跑通 AC-1～9 | 卢果 |
| P1-05 | M8 看板未实现，`/api/v1/dashboard` 无映射 | **P0** | 实现四分区聚合，跑通 AC-1/2/3/4/6/7；AC-5 写豁免 | 熊尚华 |
| P1-08 | M7 面经缺 `GET /api/v1/interview-notes/{id}/reachability`，AC-2、AC-4 无法验收 | **P0** | 实现可达性探测与失效兜底标记，跑通 AC-2/AC-4 | 颜睿卿 |
| P1-01 | Mapper 层没有自动化 SQL 测试；索引第 4 节第 14 条曾称 #154 已补 | P1（**已闭合**） | 已按选项 2 如实标注并登记 MVP2，`#195`（commit `d640240`）已合入 | 贾小舒 |
| P1-02 | `seed.sql` 无 `application` 记录，mysql profile 下 M5 会被 `JD_REQUIRED` 挡住 | P1 | 补 1 条 `application`，或在演示脚本里把投递步骤前移 | 赵蔚 |
| P1-07 | 意向城市与期望行业无写入端点（Issue #136），M2-AC-2 的 Given 条件在系统里不可复现 | P1 | 新增 `PUT /api/v1/holland/profile/intent`，补 spec 写入约定 | 贾小舒 |
| P1-09 | M2-AC-8 缺 `POST /holland/submissions` 贯通 HTTP 500 的端到端证据 | P1 | 构造可回溯失败的作答数据，跑通 500 `SCORE_NOT_TRACEABLE` 并留响应体 | 贾小舒 |
| P1-10 | S4-3 / S4-4 证据链不全：17 篇记录中 16 篇无独立 Agent 评审记录，4 篇人工裁决未验证 | P1 | 逐篇在 PR 页面复核审批事件与 Agent 评论；无记录的如实标「整改」，不得以「已合并」反推批准 | 熊尚华 |
| P1-06 | `expected_industry` 用 `VARCHAR(128)`，与另三个 JSON 字段不一致（Issue #175） | P2 | 改 `JSON`，同步 mapper、仓储、测试与 architecture 4.2.4 响应体 | 贾小舒 |
| P2-01 | 自检清单第 3 节第 2 条对新学号断言 `isDemo` 不成立 | P2 | 改为断言 `items=[]` + `status=PROFILE_SKILL_MISSING` | 卢果 |

> 优先级依据验收方口径：**P0 = 模块整块未实现（M4 投递 5 条、M6 提醒 9 条、M8 看板 6 条、M7 外链 2 条）；P1 = 会后跟踪的证据链与口径缺口；P2 = 字段类型与断言类次要问题。**
> 填表责任：验收方定项与优先级，被验收方认领负责人。`P1-06` 属库表契约，若要本周内修需同步 `db/schema.sql`、mapper、仓储、测试与 `docs/architecture.md` 五处，故按 P2 处理，不在本轮引入。



> 填写责任：验收方定项与优先级，被验收方认领负责人。

---

## 附录 A. 被验收方补充材料（不属于验收结论）

### A.1 实测命令与原始输出

```
$ java -version
openjdk version "17.0.21.1" 2026-11-17
OpenJDK Runtime Environment Temurin-17.0.21.1+2 (build 17.0.21.1+2)
$ mvn -v
Apache Maven 3.9.16
Java version: 17.0.21.1, vendor: Eclipse Adoptium

$ mvn -B test
[INFO] Tests run: 141, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
[INFO] Total time:  49.3 s

$ mvn spring-boot:run
Tomcat started on port 8080 (http)
```

实测时序：2026-12-04 预检实测 `main` = `7652c47`；随后材料更新提交 `83a9a04`（12-04 16:31）；2026-12-05 17:42 远端 `main` = `0985922`（验收日 12-06 实际运行版本）。四个版本之间仅 `docs/`、`spec/`、`CLAUDE.md` 改动（`7652c47..0985922` 共 10 个提交、12 个文件），`src/` 无差异，接口行为一致；现场按 `mvp1-demo`（`266b2637`）回滚运行。学生身份统一用 `X-Student-Id: stu-w11-a01`。

### A.2 五处已知问题（含验收后补记）

| # | 现象 | 影响 | 处置 |
|---|---|---|---|
| 1 | **未实现的端点返回 500 而非 404**：`POST /api/v1/applications`、`POST /api/v1/interviews`、`GET /api/v1/dashboard`、`GET /api/v1/interview-notes/{id}/reachability` 实测均 `500 INTERNAL_ERROR`（业务层 404 正常：未知 `sessionId` 返回 404） | 验收方自行拼 URL 试 M4/M6/M8 时会看到「系统崩了」，而非「该模块未实现」 | 未修，建议进补丁：公共层把 `NoResourceFoundException` 映射为 404 `NOT_FOUND`。演示不访问这四个路径 |
| 2 | 总表 `M2-AC-3` 端点曾写成 `POST /api/v1/holland/sessions`，实际实现是 `POST /api/v1/holland/profile/regenerate` | 照旧表点会 404 | **已回写**：`spec/mvp1-scope.md` 第 71 行现为 `/holland/profile/regenerate`（提交 `7652c473`），本 PR 不再重复修改 spec |
| 3 | 文档两处写「15 篇 `pr-*.md`」，main 上实际 17 篇（对应 14 个 PR，#119/#120/#121 各两份记录） | PR 闭环自查按 15 篇会漏 2 篇 | #189 已按 17 篇执行并加说明，文档订正随该 PR 合并 |
| 4 | 画像响应 `cities`/`industries` 为空，M2-AC-2 四项不齐 | 验收判「整改」 | 已补 `PUT /api/v1/holland/profile/intent` 与 spec 4.2.7（Issue #136，main `3c92d6b`），AC-2 的 Given 现在可端到端复现 |
| 5 | M2-AC-8 缺 `POST /holland/submissions` 贯通 HTTP 500 的现场证据；另：验收记录 §6 第 5 条提 M5-AC-5 待补证，但同记录 §4 AC 表将其记「通过」，两处口径不一致 | M2-AC-8 维持「整改」；M5-AC-5 本表按 AC 表记「通过」 | 列入 P1：构造损坏 trace 走一次真实 500 并留响应体；M5-AC-5 是否降级待会上确认 |

### A.3 主链路复现序列（纯 curl，可直接照跑）

前置：服务已起在 8080；当前目录放一份任意 PDF（文件头 `%PDF`、≤10MB）命名为 `resume.pdf`；在 Git Bash / WSL / macOS 下执行（PowerShell 需把 `$S` `$B` 写成 `${S}` `${B}`）。

```bash
S='X-Student-Id: stu-w11-a01'    # 换一个新 ID，避免与既往数据冲突
B=http://localhost:8080/api/v1
JD='我们正在招聘 Java 后端开发实习生，要求熟悉 Spring Boot、MyBatis，了解 MySQL 索引优化与 Redis 缓存，能够参与订单与支付模块的接口开发，具备良好的沟通能力和团队协作意识，每周到岗四天以上，实习期六个月。'
A='我用 Spring Boot 做过订单模块，用 MyBatis 写分页查询，给订单号加了联合索引，QPS 从 200 提到 800。'

# M1 上传：multipart 只带身份头，Content-Type 交给 curl（由它带 boundary）
curl -s -o /dev/null -w 'upload        %{http_code}\n' -H "$S" -F file=@resume.pdf $B/resumes
# 201 {"status":"PENDING_CONFIRM", ...}

# M1 确认：请求体是四类内容字段（resumeId 可省略，默认取当前简历）
curl -s -w '\nconfirm       %{http_code}\n' -H "$S" -H 'Content-Type: application/json' \
  -X POST $B/resumes/confirm \
  -d '{"education":[{"school":"XX大学"}],"skills":["Java","Spring Boot"],"projects":[],"internships":[]}'
# 200 {"status":"CONFIRMED", "skillCount":2}

# M2 答满 30 题（每题一次 PUT；选项 1-4 轮换，避免六维同分）
for q in $(seq 1 30); do
  curl -s -o /dev/null -w '%{http_code}\n' -H "$S" -H 'Content-Type: application/json' \
    -X PUT $B/holland/answers -d "{\"questionId\":$q,\"option\":$(( q % 4 + 1 ))}"
done | sort | uniq -c
# 期望输出：30  200（逐题状态码留痕，不再被管道吞掉）

# M2 提交（端点不带 body）；随后重复提交
curl -s -w '\nsubmit        %{http_code}\n' -H "$S" -X POST $B/holland/submissions
# 201 {"scores":{"R":60,"I":40,"A":73,"S":27,"E":60,"C":40}, "profile":{...}}
curl -s -o /dev/null -w 'duplicate     %{http_code}\n' -H "$S" -X POST $B/holland/submissions
# 409 QUIZ_DUPLICATE_SUBMIT
curl -s -o /dev/null -w 'profile       %{http_code}\n' -H "$S" $B/holland/profile
# 200
curl -s -o /dev/null -w 'regenerate    %{http_code}\n' -H "$S" -X POST $B/holland/profile/regenerate
# 200

# M3 推荐；失效外链必须用 J003（J001 是可达的，返 200）
curl -s -o /dev/null -w 'jobs          %{http_code}\n' -H "$S" $B/jobs/recommendations
# 200 isDemo=true
curl -s -w '\nJ003          %{http_code}\n' -H "$S" $B/jobs/J003/link
# 404 JOB_LINK_INVALID + retryKeyword / retryUrl
curl -s -o /dev/null -w 'J001          %{http_code}\n' -H "$S" $B/jobs/J001/link
# 200（对照用，不要当失效链接演示）

# M5 起会话（字段名是 jdText，且 ≥50 字）→ 5 题作答 → 报告（幂等）
SID=$(curl -s -H "$S" -H 'Content-Type: application/json' -X POST $B/mock-interviews \
  -d "{\"jdText\":\"$JD\"}" | sed -n 's/.*"sessionId":"\([^"]*\)".*/\1/p')
# 201，SID 形如 mi_20261204_171122_001，totalQuestions=5
for q in 1 2 3 4 5; do
  curl -s -o /dev/null -H "$S" -H 'Content-Type: application/json' \
    -X POST $B/mock-interviews/$SID/answers -d "{\"questionId\":$q,\"answerText\":\"$A\"}"
done
# 每题 200；第 5 题返回 hasNextQuestion=false
curl -s -w '\nreport        %{http_code}\n' -H "$S" -X POST $B/mock-interviews/$SID/report
# 201 {"status":"ARCHIVED","totalScore":64,"dimensionScores":{...}}
curl -s -o /dev/null -w 'report again  %{http_code}\n' -H "$S" -X POST $B/mock-interviews/$SID/report
# 201（幂等，不重复建档案）
```

**四类常见错误写法（都实测过，出现即说明命令抄错）**

| 写法 | 实际返回 | 原因 |
|---|---|---|
| 上传带 `-H 'Content-Type: application/json'` 又用 `-F file=@` | `500 INTERNAL_ERROR` | 显式头覆盖了 multipart 的 boundary，Spring 取不到 `MultipartFile` |
| 确认传 `{"confirmed":true}` | `422 NO_VALID_FIELD` | 请求体只有 `resumeId` + `education/skills/projects/internships`，没有 `confirmed` 字段 |
| 未答题直接 `POST /holland/submissions` | `422 QUIZ_INCOMPLETE`，`missing` 列出 1–30 | 需先 30 次 `PUT /holland/answers`；提交端点本身不带 body |
| 起会话传 `{"jd":"..."}` | `400 JD_REQUIRED` | 字段名是 `jobId` / `jdText`，且 `jdText` ≥ 50 字 |

上表返回码与 A.3 注释中的返回码，均为 2026-12-04 在本机逐条实跑所得，不是预期值。
