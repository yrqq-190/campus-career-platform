# MVP2 回归证据（mvp2-regression-evidence）

> 状态：定稿（2026-12-27，PR #242 / #243 合入后全量 234 例；骨架 2026-12-24 陈雪搭建，2026-12-25 贾小舒首次回填）· 对应第 14 周 PPT P13
> 规则：回归证据不是「跑过了」，是**命令 + 结果 + AC 对照**。跨模块 PR 无本文件证据，不进入人工合并。

## 1. 概述与范围

| 项 | 内容 |
|---|---|
| 回归范围 | MVP1 已通过 28 条 + MVP2 新增 16 条 |
| 触发场景 | 触碰共享文件（`ErrorCode.java`、迁移脚本）、解决跨模块冲突后、合并前 |
| 记录人 | 贾小舒 |
| 门禁关系 | T13 执行记录（`t11-migration-execution.md`）门禁结论 = 通过 后，本文件作为合并依据 |
| 本表基线 | `main`（PR #242、#243 合入后，2026-12-27）：全量 **234 例 / 39 个测试类**，0 失败 0 错误 0 跳过（2026-12-27 本地实测） |

> 计数口径：MVP1 验收基线 141 例 / 23 类（`docs/acceptance/mvp1-acceptance.md` §2）→ 现 234 = 141 + 4（既有测试类增补）+ 89（MVP2 新增 16 个测试类）。89 = 实现侧 48（M4 21、M6 12、M7 8、M8 7）+ T22 验收 37（`Mvp2M4AcceptanceTest` 11、`Mvp2M6AcceptanceTest` 10、`Mvp2M7AcceptanceTest` 9、`Mvp2M8AcceptanceTest` 7）+ 看板面试分区接线 4（`DashboardInterviewsSectionTest`）。演进：T13 执行时 168 = 141 + 27；T16 #230 后 174（+6）；T18b #239 后 186（+12）；T19 #237 后 193（+7）；PR #242 后 197（+4）；T22 PR #243 后 234（+37）。

## 2. 回归命令

```bash
# 全量（MVP1 回归 28 条与 MVP2 用例一起跑；项目无单独的 *Mvp1Regression* 测试类）
mvn -B test

# MVP2 实现侧（T14–T19；类名按 main 实际代码核对）
mvn -B test -Dtest='ApplicationCreateM4AC1Test'          # MVP2-M4-1（7 例）
mvn -B test -Dtest='ApplicationGuardM4AC2AC3Test'        # MVP2-M4-2 / M4-3（8 例）
mvn -B test -Dtest='ApplicationStatusFlowM4AC4Test'      # MVP2-M4-4 合法流转（3 例）
mvn -B test -Dtest='JobIdResolverStartupTest'            # MVP2-M4-4 JobIdResolver 启动校验（3 例）
mvn -B test -Dtest='InterviewRegisterM6AC1Test,InterviewRescheduleCancelTest,ReminderScanM6AC2Test,ReminderIdempotencyM6AC3Test'   # MVP2-M6-1 ~ M6-3（12 例）
mvn -B test -Dtest='InterviewNotePublishM7Test'          # MVP2-M7-1 ~ M7-3（8 例）
mvn -B test -Dtest='DashboardAggregationM8Test,DashboardServiceSectionIsolationTest'   # MVP2-M8-1 / M8-2（7 例）
mvn -B test -Dtest='DashboardInterviewsSectionTest'      # MVP2-M8-1 interviews 分区接线（4 例，PR #242）

# T22 验收层（12 条后端 AC，HTTP 黑盒）
mvn -B test -Dtest='Mvp2*AcceptanceTest'                 # 37 例

# 前端
cd frontend && npm run typecheck && npm run lint && npm run build
```

> 本机（Windows 中文用户名）实测命令：`JAVA_HOME=D:/tools/jdk17 /d/tools/bin/mvn -B -Dmaven.repo.local=D:/m2repo -Dfile.encoding=UTF-8 test` → surefire 汇总 `Tests run: 234, Failures: 0, Errors: 0, Skipped: 0`，进程退出 0（PR #242 与 #243 两分支合入后本地实测）。

## 3. 结果摘要

| 日期 | 触发 PR / 事件 | 命令 | 结果 | 记录人 |
|---|---|---|---|---|
| 2026-12-24 | T13 迁移执行（#209） | 见 `docs/review/t11-migration-execution.md` §2–§4（`mvn -B test`，当时全量 168 = 141 + 27） | 门禁通过：P3 闸门 8/8 符合预期、回滚验证通过（该文件 §5） | 赵蔚 |
| 2026-12-24 | T16 #212 合并（PR #230，15:27 合入；陈雪 12:45 APPROVE） | `mvn -B test`（全量） | 通过：174 例 / 28 类，0 失败 0 错误 0 跳过（+6：`ApplicationStatusFlowM4AC4Test` 3 + `JobIdResolverStartupTest` 3） | 贾小舒 |
| 2026-12-25 | `main` @ `8c19f4b` 阶段记录（非封版） | `mvn -B test`（全量） | 通过：174 例 / 28 类，0 失败 0 错误 0 跳过 | 贾小舒 |
| 2026-12-26 | T18b #215 合并（PR #239，含 T18a #214；M6 12 例） | `mvn -B test`（全量，见 PR 描述） | 通过：186 例，0 失败 0 错误 0 跳过（174 + 12） | 熊尚华 |
| 2026-12-26 | T19 #216 合并（PR #237；M8 7 例） | `mvn -B test`（全量） | 通过：193 例 / 34 类，0 失败 0 错误 0 跳过（186 + 7；2026-12-27 复核） | 贾小舒 |
| 2026-12-27 | `main` @ `e4d3261` 基线（T22 开工前） | `mvn -B test`（全量） | 通过：193 例 / 34 类，0 失败 0 错误 0 跳过 | 贾小舒 |
| 2026-12-27 | #241 修复（PR #242，看板 interviews 分区接线，+4 例） | `mvn -B test`（全量） | 通过：197 例（193 + 4），0 失败 0 错误 0 跳过 | 贾小舒 |
| 2026-12-27 | T22 #220 合并（PR #243，验收测试 37 例） | `mvn -B test`（全量） | 通过：234 例 / 39 类（193 + 4 + 37），0 失败 0 错误 0 跳过 | 贾小舒 |
| 2026-12-27 | 全量回归（封版 Tag `mvp2-final` 前） | `mvn -B test`（全量） | 通过：234 例 / 39 类，0 失败 0 错误 0 跳过；12 条后端 AC 与 MVP1 28 条通过项均无回归 | 贾小舒 |

## 4. AC 对照

### 4.1 MVP1 已通过 28 条（回归保护对象）

| 模块 | 条数 | 验证方式 | 结果 |
|---|---|---|---|
| M1 简历解析 | 9 | `docs/acceptance/mvp1-acceptance.md` §4 的 M1 9 条；自动化 `resume/*` 7 类（`ResumeParseServiceTest`、`ResumeParseSchemaTest`、`ResumeParseFallbackControllerTest`、`ResumeFileValidatorTest`、`ResumeArchiveControllerTest`、`ResumeControllerTest`、`ParseRetryPolicyTest`） | 通过（随全量 234 例复跑，0 失败） |
| M2 霍兰德画像 | 6 | `mvp1-acceptance.md` §4 的 M2 6 条；自动化 `holland/**` 8 类（`HollandScorerTest`、`QuizControllerTest`、`ProfileSynthesizerTest`、`ProfileControllerTest`、`ProfileUnknownStudentTest`、`ProfileResumeEndToEndTest`、`MybatisProfileRepositoryTest`、`ResumeProfileSourceWiringTest`） | 通过（同上） |
| M3 岗位推荐 | 5 | `mvp1-acceptance.md` §4 的 M3 5 条；自动化 `job/JobRecommendationControllerTest`（8 例） | 通过（同上） |
| M5 模拟面试 | 5 | `mvp1-acceptance.md` §4 的 M5 5 条；自动化 `mock/*` 4 类（`MockInterviewStartAC4Test` 3、`MockInterviewAnswerAC2Test` 1、`MockInterviewReportAC3Test` 5、`MockInterviewAnswerAC5Test` 2） | 通过（同上） |
| M7 面经外链 | 3 | `mvp1-acceptance.md` §4 的 M7 3 条；自动化 `notes` 的 `InterviewNoteListAC1Test`（7）、`InterviewNoteListAC3Test`（4）、`InterviewNoteNullFieldTest`（3） | 通过（同上） |
| **合计** | **28** | MVP1 基线 23 个测试类，随全量 234 例一并复跑 | 通过 |

### 4.2 MVP2 新增 16 条（本冲刺实现）

| AC | 任务 | 验证方式 | 结果 |
|---|---|---|---|
| MVP2-M4-1 登记成功 201 | T14 #210（已合，PR #221） | `ApplicationCreateM4AC1Test`（7 例）+ `Mvp2M4AcceptanceTest` | 通过 |
| MVP2-M4-2 重复登记 409 | T15 #211（已合，PR #224） | `ApplicationGuardM4AC2AC3Test`（8 例，含并发重复只成 1 条）+ `Mvp2M4AcceptanceTest` | 通过 |
| MVP2-M4-3 非法流转 409 | T15 #211（已合，PR #224） | `ApplicationGuardM4AC2AC3Test`（8 例，含 404 / 400 异常流）+ `Mvp2M4AcceptanceTest` | 通过 |
| MVP2-M4-4 合法流转链 | T16 #212（已合，PR #230） | `ApplicationStatusFlowM4AC4Test`（3 例）+ `JobIdResolverStartupTest`（3 例）+ `Mvp2M4AcceptanceTest` | 通过 |
| MVP2-M6-1 面试登记 201 与五条提醒 | T18a #214 + T18b #215（已合，PR #239） | `InterviewRegisterM6AC1Test`（3 例）+ `InterviewRescheduleCancelTest`（4 例）+ `Mvp2M6AcceptanceTest` | 通过 |
| MVP2-M6-2 到期发送 / 重试 ≤3 次 | T18b #215（已合，PR #239） | `ReminderScanM6AC2Test`（2 例）+ `Mvp2M6AcceptanceTest` | 通过 |
| MVP2-M6-3 重复扫描不重复 | T18b #215（已合，PR #239） | `ReminderIdempotencyM6AC3Test`（3 例）+ `Mvp2M6AcceptanceTest` | 通过 |
| MVP2-M7-1 发布外链 201 | T17 #213（已合，PR #222） | `InterviewNotePublishM7Test`（8 例）+ `Mvp2M7AcceptanceTest` | 通过 |
| MVP2-M7-2 列表分页 / 降级 | T17 #213（已合，PR #222） | `InterviewNotePublishM7Test`（8 例）+ `Mvp2M7AcceptanceTest` | 通过 |
| MVP2-M7-3 重复发布 409 | T17 #213（已合，PR #222） | `InterviewNotePublishM7Test`（8 例）+ `Mvp2M7AcceptanceTest` | 通过 |
| MVP2-M8-1 看板分区 | T19 #216（已合，PR #237）+ #241（PR #242） | `DashboardAggregationM8Test`（6 例）+ `DashboardServiceSectionIsolationTest`（1 例）+ `DashboardInterviewsSectionTest`（4 例）+ `Mvp2M8AcceptanceTest` | 通过 |
| MVP2-M8-2 越权 403 / 写 405 | T19 #216（已合，PR #237） | `DashboardAggregationM8Test`（6 例）+ `Mvp2M8AcceptanceTest` | 通过 |
| MVP2-FE-1 七路由可达 | T20a #217（已合，PR #226） | 逐页截图（`docs/demo/mvp2-t20a/`） | 通过 |
| MVP2-FE-2 请求层三态 | T20a #217（已合，PR #226） | 代码行 + 截图 | 通过 |
| MVP2-FE-3 真实接口数据 | T20a #217（已合，PR #226、#240） | `01-resume.png` / `02-profile-radar.png` / `03-jobs-cards.png` 已于 2026-12-26 替换为真实后端联调实测截图（`e4d3261`） | 通过 |
| MVP2-FE-4 演示页角标 | T20b #218（已合，PR #226） | `/applications`、`/posts`、`/interview` 仍挂 `DemoNotice`「演示数据」角标；`/dashboard` 已接真数据，按 12-25 收尾清单撤销角标 | 通过 |

## 5. 结论

**全部通过（截至 2026-12-27，PR #242 / #243 合入后）**，无阻塞项，可打封版 Tag `mvp2-final`：

- 后端 12 / 12 条 AC 均已实现并有测试：M4-1–4、M6-1–3、M7-1–3、M8-1–2（实现侧 48 例 + T22 验收 37 例）。
- 前端 FE-1–4 均有证据；FE-3 已补真实后端联调实测截图，演示页仍保留「演示数据」角标。
- 全量回归通过：234 例 / 39 类，0 失败 0 错误 0 跳过；MVP1 28 条通过项无回归。

### 5.1 备注（mysql profile 口径，2026-12-27 陈雪确认）

- **M4 落库口径**：M4 在 mysql profile 下为内存存储（spec 无落库 AC），M8 看板与 M4 同源读取无数据分裂；application 落库持久化（JdbcApplicationRepository）列入 MVP3 待办。
- **真库冒烟（赵蔚，2026-12-27，mysql profile）**：
  - 索引：`uk_reminder_interview_node(interview_id, node_type)`，`Non_unique = 0`；
  - 登记面试：5 个提醒节点，`baselineFallback = false`；
  - 到期扫描后：D3 / D1 为 SENT，H2_DEPARTURE / M30 / POST_REVIEW 为 PENDING（total=5、distinct_nodes=5、sent=2、pending=3）；定时日志仅 1 次 `scanned=2 sent=2 failed=0 retried=0`，后续轮次无输出；
  - 取消后：5 条全 `CANCELLED`，`oldRemindersInvalidated = true`，`newReminders = []`；
  - M4：`POST /api/v1/applications` 首次 201 / 重复 409，`application` 表 0 行（与上条内存存储口径一致）；
  - 清理：`reminder` / `interview` 均 0 行，服务已停。
- **未在真库覆盖的路径**：FAILED 与 5 分钟重试路径（默认 `LoggingReminderSender` 恒成功），由单测 `ReminderScanM6AC2Test` 覆盖。

记录人：贾小舒，2026-12-27。
