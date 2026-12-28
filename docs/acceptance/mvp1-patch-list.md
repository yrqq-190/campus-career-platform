# 第 11 周 · MVP1 补丁清单（被验收方骨架）

> 对应 `docs/acceptance/mvp1-acceptance.md` 第 7 节。按第 11 周红线，`spec-badpoints.md` 只放**需求文档自身**的缺陷，**代码/数据/交付物缺口**放本文件。
>
> **优先级已于 2026-12-06 由验收方在第 7 节定项**。本文件共 14 条 = 第 7 节 11 条 + 验收后据第 4 节改判新增 3 条：
>
> - 第 7 节 11 条（验收方定项，逐条对齐）：**P0 4 条** P1-03/04/05/08、**P1 5 条** P1-01/02/07/09/10、**P2 2 条** P1-06/P2-01。
> - 新增 3 条（P1-11/12/13）取自验收记录第 4 节的改判：M4-AC-4、M5-AC-6 由「不演示」改判整改，演示标识类 AC 缺自动化断言。其中 **P1-11 按第 7 节「模块整块未实现」口径暂归 P0，定项权仍在验收方**，第 7 节尚未列入，待验收方补记。
>
> 负责人为已认领人，未认领的需在组会确认。编号仅为条目序号，**不表示优先级**（如 P1-08、P1-11 现为 P0）。
>
> 表内「复查状态」列为 2026-12-08 新增，按 `待整改` → `已整改待复验` → `复查通过` 三态推进，**「复查通过」必须由验收人署名并注日期**；「已决议转 MVP2」的条目在 MVP2 代码合入后由被验收方改记「已兑现（PR 号）」——兑现不等于验收方复查通过，P0 各条仍需验收方复验。

## 条目

| 编号 | 现象 | 优先级（验收方 12-06 定项） | 怎么算修好 | 证据（可复核） | 负责人 | 复查状态 |
|---|---|---|---|---|---|---|
| P1-01 | Mapper 层没有自动化 SQL 测试。索引第 4 节第 14 条曾称 #154 整改补了 `HollandProfileMapperSqlTest`，实际仓库无此类；12-05 已按选项 2 处置（#195 把索引改写为「复查依据是手工 H2 脚本，main 上无自动化 SQL 测试」），仍欠 `HollandProfileMapperSqlTest`，转 MVP2 | P1（**已闭合**：#195 已合 `d640240`） | 新增 `HollandProfileMapperSqlTest`（H2 MySQL 模式）覆盖画像读写与整体替换，或把索引改为「手工 H2 脚本验证」并明确不进自动化 | `git ls-files \| grep HollandProfileMapperSqlTest` → 0 命中；现存 `MybatisProfileRepositoryTest.java` 类注释第 36–40 行自述「没有自动化 SQL 测试」 | 贾小舒 | **已整改待复验**（#195 已合 `d640240`，索引叙述已改为属实描述；待验收方确认该修正可接受） |
| P1-02 | `seed.sql` 只有 `student` / `job` / `interview_note` 三类插入，没有 `application` 记录；M5 开场要求「岗位已投递」，用 mysql profile 演示时会被 `JD_REQUIRED` 挡住 | P1 | `seed.sql` 补 1 条 `application`（学生 `2023001`、岗位取 seed 已插入的三条之一，自增 ID 以 `SELECT id FROM job` 为准），或在演示脚本里把投递步骤前移并说明数据来源 | `db/seed.sql` 31 行，`INSERT` 仅第 6、12、26 行三处；`db/schema.sql` 有 `application` 表 | 赵蔚 | 待整改 |
| P1-03 | M4 投递状态登记没有实现：仓库无 `ApplicationController`，`/api/v1/applications` 无任何映射，M4 的 5 条 AC 无法端到端演示 | **P0** | 至少实现 `POST /api/v1/applications` 与 `PATCH /api/v1/applications/{id}`，跑通 M4-AC-1/2/3/5，并把实测状态码写进验收表第 3 节 | 全仓 `@RequestMapping` 仅 6 个基路径：`/api/v1/resumes`、`/holland`×2、`/jobs`、`/mock-interviews`、`/interview-notes`；无 `/applications` | 赵蔚 | 已兑现（2026-12-25：PR #221 登记 + #224 重复/非法校验 + #230 状态流转 + #226 前端页，M4 全链可演示） |
| P1-04 | M6 面试登记与多级提醒没有实现：仓库无 `InterviewController`，`/api/v1/interviews` 及 `.ics` 导出无映射，M6 的 9 条 AC 无法演示 | **P0** | 实现登记、改期、取消与 `.ics` 导出端点，调度器 5 个触发点可观测（日志或测试），跑通 M6-AC-1..9 | 同上，6 个基路径中无 `/interviews`；`spec/mvp1-scope.md` 第 4 节 M6 共 9 条 AC | 卢果 | 部分兑现（2026-12-25：PR #239 登记/改期与多级提醒、定时扫描幂等已落地；`.ics` 导出与取消端点未实现，留 MVP3） |
| P1-05 | M8 求职档案看板没有实现：仓库无 `DashboardController`，`/api/v1/dashboard` 无映射，M8 的 7 条 AC（含 M8-AC-5 豁免）无法演示 | **P0** | 实现 `GET /api/v1/dashboard` 四分区聚合，跑通 M8-AC-1/2/3/4/6/7；M8-AC-5 按 spec 说明写「豁免，理由见 module-08」 | 同上，6 个基路径中无 `/dashboard`；`spec/mvp1-scope.md` 第 4 节 M8 共 7 条 AC | 熊尚华 | 已兑现（2026-12-25：PR #237 四分区聚合 + 分区隔离/越权测试，前端 /dashboard 接真数据；M8-AC-5 豁免口径不变） |
| P1-06 | `expected_industry` 用 `VARCHAR(128)`，与同表另外三个 JSON 字段不一致，多行业会被静默截断（Issue #175 已立） | P2 | `db/schema.sql` 改为 `JSON`，同步改 #154 的 mapper、仓储与测试；`docs/architecture.md` 4.2.4 画像响应体补该字段 | `db/schema.sql` 第 88 行 `expected_industry VARCHAR(128) NULL`；`spec/module-02-holland-profile.md` 第 99 行要求「与意向城市同构」 | 贾小舒 | 部分兑现（2026-12-24 T13 门禁：`002_mvp2.sql` 完成 `VARCHAR(128)`→`JSON` 迁移并通过兼容检查；mapper/仓储/测试同步项待复验） |
| P1-07 | 意向城市与期望行业只有读取口径，没有写入端点；真实链路 `cities` / `industries` 恒为空数组，M2-AC-2 只能靠测试注入验证 | P1（**复查通过**：#201 `12cbad4`、#202 `3c92d6b` 已合主干） | 新增 `PUT /api/v1/holland/profile/intent`（architecture 4.2.7）：允许空数组、**不设条数上限**（spec 未规定上限，自造 422 等于给 M2 加第 4 个业务码），spec 写入约定已补 | 整改前 `docs/architecture.md` 4.2 六个端点（取题/作答/提交/读画像/重新生成/开新一轮）均无写入端，现由 4.2.7 补上；`ProfileControllerTest#saveIntentFeedsProfile` 覆盖「写意向后提交、再读画像」；2026-12-10 真实链路复跑见 `docs/acceptance/evidence/m2-ac2-recheck-20261210.md` | 贾小舒 | **复查通过（2026-12-10，验收人 李昕彤）**：#201 `12cbad4` + #202 `3c92d6b` 已合主干；复跑 `PUT /holland/profile/intent` **200** → 30 题 **200** → 提交 **201** → 读画像 **200**，`cities`/`industries` 非空 |
| P1-08 | M7 面经没有 `GET /api/v1/interview-notes/{id}/reachability` 映射，M7-AC-2（外链有效→打开原页）与 M7-AC-4（外链失效→兜底标记）无法验收；`linkStatus` 是固定样例字段，无实时探测 | **P0** | 实现可达性探测端点，区分可达 / 失效并返回兜底标记，跑通 M7-AC-2 与 M7-AC-4 | `InterviewNoteController` 仅有类级 `@RequestMapping("/api/v1/interview-notes")` 与列表 `@GetMapping`，无 `/reachability`；`InterviewNote.java` 第 18–29 行 `linkStatus` 为静态字段 | 颜睿卿 | 部分兑现（PR #222 保留 `linkStatus` 降级与 `retryUrl`，M7-2 通过；实时探测端点 `/reachability` 未实现，留 MVP3） |
| P1-09 | M2-AC-8 只有计分器单测与 500 映射，缺 `POST /api/v1/holland/submissions` 贯通 HTTP 500 的端到端证据 | P1 | 构造可回溯失败的作答数据（每维 4 条 trace），跑通 500 `SCORE_NOT_TRACEABLE` 并留存响应体 | `ProfileSynthesizerTest.java:164-181`（`#untraceableScoresRejected`）；`ProfileExceptionAdvice.java:36-43`；正常请求不可达，需构造损坏数据 | 贾小舒 | 待整改 |
| P1-10 | S4-3 / S4-4 证据链不全：17 篇记录中严格口径下 16 篇无独立 Agent 评审记录，4 篇人工裁决未验证 | P1 | 逐篇在 PR 页面复核审批事件与 Agent 评论；无记录的如实标「整改」，不得以「已合并」反推批准 | 第 5 节汇总：S4-3 严格口径通过 1 / 整改 16；S4-4 通过 13 / 未验证 4 | 熊尚华 | 待整改 |
| P1-11 | 前端业务页缺失：验收方把 M4-AC-4（从岗位详情返回后投递状态不自动变「已投递」）由我方记的「不演示」改判**整改**——`frontend/` 只有 #164 骨架，没有投递相关业务页 | **P0** | 投递/返回路径的前端页面落地后重验 M4-AC-4；未落地前不得再记「不演示」 | 验收记录第 4 节 M4-AC-4 行；`frontend/` 仅骨架（#164，`e446d9b5`），无业务页 | 卢果 | 已兑现（2026-12-25：PR #226 前端投递页落地 + PR #230 状态接口；M4-AC-4 待 FE-3 实测后重验） |
| P1-12 | 同批被改判整改的 M5-AC-6（网络中断时草稿保留）同样只有骨架，无作答页 | P1 | 模拟面试作答页落地后重验 M5-AC-6 | 验收记录第 4 节 M5-AC-6 行 | 卢果 | 已兑现（PR #226 模拟面试作答页落地；M5-AC-6 重验待 FE-3 联调） |
| P1-13 | 演示标识类 AC 无自动化断言：`src/test` 全目录 0 命中 `isDemo`，M3-AC-4、M7-AC-5 判「通过」但唯一证据是现场响应体；另 `MockInterviewAnswerAC5Test` 第 41 行只断言 `score>=0`，表内 `score=0` 来自实测 | P1 | 推荐列表与面经列表现有用例各补一条 `isDemo` 断言；M5-AC-5 改为断言 `score==0` 且 `scoreStatus==PARTIAL` 并附复跑输出 | 验收记录第 4 节 M3-AC-4、M7-AC-5、M5-AC-5 行 | 卢果 | 待整改 |
| P2-01 | 验收前清单第三节自检第 2 条断言「推荐响应含 `isDemo`」对新学号不成立：`stu-accept-01` 无档案，返回 `items=[]` + `status=PROFILE_SKILL_MISSING`，`isDemo` 不出现 | P2 | 清单该条改为断言 `items=[]` 与 `status=PROFILE_SKILL_MISSING`；`isDemo` 的断言移到有档案的 `2023001` 用例 | 陈雪 12-04 实跑反馈（本机未复跑，验收时以现场输出为准） | 卢果 | 待整改 |

## 说明

1. **P1-03 / P1-04 / P1-05 / P1-08 是「未实现」而不是「有 bug」，验收方已定 **P0**：仓库里确实没有对应 Controller，不是端点内部算错。第 11 周已知口径是演示不点 M4 / M6 / M8 的 URL；清单里登记它们，是为了让验收方知道「不演示」的原因是未实现，而不是临时隐藏。** **P1-11 同属「未实现」的 P0**：`frontend/` 只有骨架、无投递业务页，故 M4-AC-4 不能再记「不演示」。
2. **P1-01 与 `ai-hallucination-log.md` 第 1 条同源**：那条记录的是「索引谎称已补测试」，本条记录的是「代码侧确实缺这个测试」，两处引用同一组证据，不重复计分。
3. **P1-07 复查通过（2026-12-10）**：#201 补 architecture 4.2.7 与 spec 写入约定（squash `12cbad4`），#202 补 `PUT /holland/profile/intent` 与 4 个用例（squash `3c92d6b`）。2026-12-10 在 main `e0d3ba5` 复跑通过（写意向 **200** → 30 题 **200** → 提交 **201** → 读画像 **200**，`cities`/`industries` 原样返回），验收人李昕彤已改判「复查通过」，证据见 `docs/acceptance/evidence/m2-ac2-recheck-20261210.md`。**P1-06 与 P1-07 联动**：意向落库时 `expected_industry` 必须从 `VARCHAR(128)` 改为 `JSON`，否则数组会被静默截断。
4. 本文件不含需求文档缺陷（8 个模块 AC 重号、401 口径、M5 计分规则等），那些在 `docs/acceptance/spec-badpoints.md`。
5. **复查状态分布（2026-12-25 兑现回写后，14 条）**：**复查通过 1 条**（P1-07，2026-12-10）、**已整改待复验 1 条**（P1-01）、**已兑现/部分兑现 7 条**（P1-03、P1-05、P1-11、P1-12 已兑现；P1-04、P1-06、P1-08 部分兑现）、**待整改 5 条**（P1-02、P1-09、P1-10、P1-13、P2-01）。「已兑现」指对应能力已在 MVP2 冲刺合入 main（T13 迁移 + PR #221/#222/#224/#226/#230/#237/#239），**不等于验收方「复查通过」**；P0 各条（P1-03/04/05/08/11）的验收方复验仍待第六组执行。
