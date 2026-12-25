# MVP2 回归证据（mvp2-regression-evidence）

> 状态：填充中（骨架 2026-12-24 陈雪搭建；2026-12-25 贾小舒按 `main` @ `8c19f4b` 回填已实现部分）· 对应第 14 周 PPT P13
> 规则：回归证据不是「跑过了」，是**命令 + 结果 + AC 对照**。跨模块 PR 无本文件证据，不进入人工合并。

## 1. 概述与范围

| 项 | 内容 |
|---|---|
| 回归范围 | MVP1 已通过 28 条 + MVP2 新增 16 条 |
| 触发场景 | 触碰共享文件（`ErrorCode.java`、迁移脚本）、解决跨模块冲突后、合并前 |
| 记录人 | 贾小舒 |
| 门禁关系 | T13 执行记录（`t11-migration-execution.md`）门禁结论 = 通过 后，本文件作为合并依据 |
| 本表基线 | `main` @ `8c19f4b`（2026-12-24 15:51 北京时间）：全量 **174 例 / 28 个测试类**，0 失败 0 错误 0 跳过（2026-12-25 实测） |

> 计数口径：MVP1 验收基线 141 例 / 23 类（`docs/acceptance/mvp1-acceptance.md` §2）→ 现 174 = 141 + 33。33 = 既有测试类增补 4 + MVP2 新增测试类 29（`ApplicationCreateM4AC1Test` 7、`ApplicationGuardM4AC2AC3Test` 8、`ApplicationStatusFlowM4AC4Test` 3、`JobIdResolverStartupTest` 3、`InterviewNotePublishM7Test` 8）。T13 执行记录写「全量 168 = MVP1 基线 141 + MVP2 新增 27」是 #230 合入前的数；#230 新增 6 例后为 174。

## 2. 回归命令

```bash
# 全量（MVP1 回归 28 条与 MVP2 用例一起跑；项目无单独的 *Mvp1Regression* 测试类）
mvn -B test

# MVP2 各任务测试（类名按 main 8c19f4b 实际代码核对）
mvn -B test -Dtest='ApplicationCreateM4AC1Test'          # MVP2-M4-1（7 例）
mvn -B test -Dtest='ApplicationGuardM4AC2AC3Test'        # MVP2-M4-2 / M4-3（8 例）
mvn -B test -Dtest='ApplicationStatusFlowM4AC4Test'      # MVP2-M4-4 合法流转（3 例）
mvn -B test -Dtest='JobIdResolverStartupTest'            # MVP2-M4-4 JobIdResolver 启动校验（3 例）
mvn -B test -Dtest='InterviewNotePublishM7Test'          # MVP2-M7-1 ~ M7-3（8 例）
# MVP2-M6 / M8 的测试类当前 main 无（等 T18a / T18b / T19 落地后补类名）

# 前端
cd frontend && npm run typecheck && npm run lint && npm run build
```

> 本机（Windows 中文用户名）实测命令：`JAVA_HOME=D:/tools/jdk17 /d/tools/bin/mvn -B -Dmaven.repo.local=D:/m2repo -Dfile.encoding=UTF-8 test` → surefire 汇总 `Tests run: 174, Failures: 0, Errors: 0, Skipped: 0`，进程退出 0。

## 3. 结果摘要

| 日期 | 触发 PR / 事件 | 命令 | 结果 | 记录人 |
|---|---|---|---|---|
| 2026-12-24 | T13 迁移执行（#209） | 见 `docs/review/t11-migration-execution.md` §2–§4（`mvn -B test`，当时全量 168 = 141 + 27） | 门禁通过：P3 闸门 8/8 符合预期、回滚验证通过（该文件 §5） | 赵蔚 |
| 2026-12-24 | T16 #212 合并（PR #230，15:27 合入；陈雪 12:45 APPROVE） | `mvn -B test`（全量） | 通过：174 例 / 28 类，0 失败 0 错误 0 跳过（较 168 增 6 例：`ApplicationStatusFlowM4AC4Test` 3 + `JobIdResolverStartupTest` 3） | 贾小舒 |
| 2026-12-25 | 当前 `main` @ `8c19f4b` 全量回归（阶段记录，非封版） | `mvn -B test`（全量） | 通过：174 例 / 28 类，0 失败 0 错误 0 跳过 | 贾小舒 |
| 待填 | T18b #215 合并前 | — | 未开始：#215 无分支、无 PR（2026-12-25 核对） | 贾小舒 |
| 待填 | T19 #216 合并前 | — | 未开始：#216 无分支、无 PR（2026-12-25 核对） | 贾小舒 |
| 待填 | 全量回归（封版 Tag `mvp2-final` 前） | — | 待 M6 / M8 合并后重跑并回填 | 贾小舒 |

## 4. AC 对照

### 4.1 MVP1 已通过 28 条（回归保护对象）

| 模块 | 条数 | 验证方式 | 结果 |
|---|---|---|---|
| M1 简历解析 | 9 | `docs/acceptance/mvp1-acceptance.md` §4 的 M1 9 条；自动化 `resume/*` 7 类（`ResumeParseServiceTest`、`ResumeParseSchemaTest`、`ResumeParseFallbackControllerTest`、`ResumeFileValidatorTest`、`ResumeArchiveControllerTest`、`ResumeControllerTest`、`ParseRetryPolicyTest`） | 通过（随全量 174 例复跑，0 失败） |
| M2 霍兰德画像 | 6 | `mvp1-acceptance.md` §4 的 M2 6 条；自动化 `holland/**` 8 类（`HollandScorerTest`、`QuizControllerTest`、`ProfileSynthesizerTest`、`ProfileControllerTest`、`ProfileUnknownStudentTest`、`ProfileResumeEndToEndTest`、`MybatisProfileRepositoryTest`、`ResumeProfileSourceWiringTest`） | 通过（同上） |
| M3 岗位推荐 | 5 | `mvp1-acceptance.md` §4 的 M3 5 条；自动化 `job/JobRecommendationControllerTest`（8 例） | 通过（同上） |
| M5 模拟面试 | 5 | `mvp1-acceptance.md` §4 的 M5 5 条；自动化 `mock/*` 4 类（`MockInterviewStartAC4Test` 3、`MockInterviewAnswerAC2Test` 1、`MockInterviewReportAC3Test` 5、`MockInterviewAnswerAC5Test` 2） | 通过（同上） |
| M7 面经外链 | 3 | `mvp1-acceptance.md` §4 的 M7 3 条；自动化 `notes` 的 `InterviewNoteListAC1Test`（7）、`InterviewNoteListAC3Test`（4）、`InterviewNoteNullFieldTest`（3） | 通过（同上） |
| **合计** | **28** | MVP1 基线 23 个测试类，随全量 174 例一并复跑 | 通过 |

### 4.2 MVP2 新增 16 条（本冲刺实现）

| AC | 任务 | 验证方式 | 结果 |
|---|---|---|---|
| MVP2-M4-1 登记成功 201 | T14 #210（已合） | `ApplicationCreateM4AC1Test`（7 例） | 已通过（#221） |
| MVP2-M4-2 重复登记 409 | T15 #211（已合） | `ApplicationGuardM4AC2AC3Test`（8 例，含并发重复只成 1 条） | 已通过（#224） |
| MVP2-M4-3 非法流转 409 | T15 #211（已合） | `ApplicationGuardM4AC2AC3Test`（8 例，含 404 / 400 异常流） | 已通过（#224） |
| MVP2-M4-4 合法流转链 | T16 #212（已合） | `ApplicationStatusFlowM4AC4Test`（3 例）+ `JobIdResolverStartupTest`（3 例） | 已通过（#230，12-24） |
| MVP2-M6-1 面试登记 201 | T18a #214 | 未实现（无分支、无 PR，2026-12-25 核对） | 未开始 |
| MVP2-M6-2 到点发送重试 | T18b #215 | 未实现（同上） | 未开始 |
| MVP2-M6-3 重复扫描不重复 | T18b #215 | 未实现（同上） | 未开始 |
| MVP2-M7-1 发布外链 201 | T17 #213（已合） | `InterviewNotePublishM7Test`（8 例） | 已通过（#222） |
| MVP2-M7-2 列表分页降级 | T17 #213（已合） | 同上 | 已通过（#222） |
| MVP2-M7-3 重复发布 409 | T17 #213（已合） | 同上 | 已通过（#222） |
| MVP2-M8-1 看板分区 | T19 #216 | 未实现（无分支、无 PR，2026-12-25 核对） | 未开始 |
| MVP2-M8-2 越权 403 / 写 405 | T19 #216 | 未实现（同上） | 未开始 |
| MVP2-FE-1 七路由可达 | T20a #226（已合） | 逐页截图 | 通过（契约桩） |
| MVP2-FE-2 请求层三态 | T20a #226（已合） | 代码行 + 截图 | 通过 |
| MVP2-FE-3 真实接口数据 | T20a #226（已合） | **契约桩渲染验证，后端未联调** → 12-25 转实测（今日未完成） | 部分通过 |
| MVP2-FE-4 mock 角标 | T20b #226（已合） | DemoNotice 代码行 + 截图 | 通过 |

## 5. 结论

**存在阻塞项（截至 2026-12-25，`main` @ `8c19f4b`）**：

- 后端 AC 已落地 7 / 12：MVP2-M4-1 ~ M4-4、M7-1 ~ M7-3（均有测试并通过）。
- 未落地 5 / 12：**MVP2-M6-1 / M6-2 / M6-3（T18a #214、T18b #215）**、**MVP2-M8-1 / M8-2（T19 #216）** —— 三张 Issue 均无分支、无 PR。
- 前端：MVP2-FE-3 仍为「部分通过」（契约桩，真实接口未联调实测）。
- 全量回归当前通过：174 例 / 28 类，0 失败 0 错误 0 跳过（MVP1 28 条通过项无回归）。

按本文件规则，封版 Tag `mvp2-final` 之前本节必须为「全部通过」；届时在 M6 / M8 合并后重跑全量并回填 §3 与本节。记录人：贾小舒，2026-12-25。
