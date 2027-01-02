# MVP2 集成回归记录（mvp2-integration-regression）

> 状态：定稿待复核（2027-01-02）· 复核人：陈雪、贾小舒
> 口径：本文件只记录可复核的实测结果；界面与日志类证据以「详见 m6-smoke 日志与 FE-3 联调截图」指代，不复制截图正文。
> 关联文件：`docs/review/mvp2-regression-evidence.md`（例数与 AC 对照）、`docs/review/t11-migration-execution.md`（T13 门禁）。

## 1. 概述

| 项 | 内容 |
|---|---|
| 回归日期 | 2027-01-02 |
| 代码基线 | `main` 最新提交 `6b053b8` |
| 封版锚点 | 标签 `mvp2-final`、`v1.0-freeze`，均指向 `c62d76b6` |
| 回归范围 | MVP2 四条后端增量（M4 投递、M6 提醒、M7 面经、M8 看板）+ MVP1 已通过 28 条 |
| 记录内容 | PR 合并清单、全链路集成走查、全量回归结果、失败定位与结论 |
| 与封版关系 | 封版提交未变（`c62d76b6`）；本记录针对封版之后的 `main` 集成状态做补充确认；封版后 `src/` 仅 #249 一处 bug fix |

## 2. PR 合并清单

| PR | 内容 | 合入提交 |
|---|---|---|
| [#242](https://github.com/yrqq-190/campus-career-platform/pull/242) | 看板 interviews 分区接入 M6 面试只读查询（T22 验收发现） | `cc7fe35` |
| [#243](https://github.com/yrqq-190/campus-career-platform/pull/243) | T22 新增 12 条后端 AC 验收测试（37 例，全量 230 例） | `5b48432` |
| [#244](https://github.com/yrqq-190/campus-career-platform/pull/244) | 回填 MVP2 回归证据定稿（234 例 / 39 类，含 mysql profile 备注） | `c62d76b` |

## 3. 全链路集成

按学生真实使用顺序走一遍，逐步记录「预期 / 实际 / 证据」。身份沿用请求头 `X-Student-Id`（无登录态，缺省 `demo-student`）。

| # | 步骤 | 预期 | 实际 | 证据 |
|---|---|---|---|---|
| 1 | 简历上传 | 类型白名单与 10MB 校验通过后入库，返回可用的简历标识 | 上传成功并返回简历标识，后续画像与推荐可继续 | FE-3 联调截图 |
| 2 | 画像生成 | 依据简历与问卷得到六维画像，并持久化 | 画像数据可查，作为推荐输入 | FE-3 联调截图 |
| 3 | 岗位推荐 | 有画像时返回推荐列表，理由为命中技能 | 列表非空且给出命中技能理由 | FE-3 联调截图 |
| 4 | 首次投递 | `POST /api/v1/applications` 返回 **201**，状态 `APPLIED` | HTTP 层返回 **201** | HTTP 响应（投递首次 201） |
| 5 | 重复投递 | 同一学生同一岗位再次投递返回 **409 `ALREADY_APPLIED`** | HTTP 层返回 **409** | HTTP 响应（重复 409） |
| 6 | 状态流转 | `APPLIED → VIEWED → INTERVIEWING` 合法；非法流转返回 409 `INVALID_STATUS_TRANSITION` | 合法流转成功，非法流转按错误码拒绝 | `ApplicationStatusFlowM4AC4Test`、`ApplicationGuardM4AC2AC3Test` |
| 7 | 面试登记 | 登记成功后一次性返回 **5 个节点** 的 `reminders`，`baselineFallback=false` | 返回 5 节点 reminders，`baselineFallback=false` | 面试登记响应（`InterviewResponse`） |
| 8 | 提醒扫描 | 同一 `(interview_id, node_type)` 只发一次；重复扫描不重复发送 | 扫描日志 `scanned=2 sent=2 failed=0 retried=0`，且该行**仅出现 1 次** | m6-smoke 日志 |
| 8a | 取消面试（补充） | 取消后 5 条提醒置 `CANCELLED`，不删行、不再推送 | 5 条全部为 `CANCELLED` | m6-smoke 日志 |
| 9 | 看板聚合 | `interviews` 分区不再是 `EMPTY`，其余三分区状态独立判定 | 分区接线后 `interviews` 非 `EMPTY` | PR #242 合入后看板响应 |

> 证据落点：以上截图与日志详见 **m6-smoke 日志** 与 **FE-3 联调截图**；AC 级用例覆盖见 `docs/review/mvp2-regression-evidence.md` §4。

## 4. 全量回归

| 项 | 内容 |
|---|---|
| 命令 | `mvn -B test` |
| 结果 | **234 例 / 39 个测试类**，Failures **0**，Errors **0**，Skipped **0** |
| 执行日期 | 2027-01-02 |
| 基线 | `main` @ `6b053b8`；封版锚点 `c62d76b6` 之后 `src/` 仅 #249 一处 bug fix，其余差异为文档、文档站与前端静态页修复（#245、`6b053b8`） |
| 冻结后增量 | 2027-01-02 后新增 1 个 bug fix（[#249](https://github.com/yrqq-190/campus-career-platform/pull/249) `fix(profile)`：`TINYINT(1)` 被映射成 `Boolean`，`asInt` 加 `Boolean` 分支），全量回归 **235 例 / 39 个测试类**，Failures **0**，Errors **0**，Skipped **0** |

实测输出（本机 JDK 17 + Maven 3.10.2，2027-01-02）：

```
[INFO] Tests run: 234, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

#249 合入后复跑（2027-01-03，`main` @ `bc563ce`，同一条命令）：

```
[INFO] Tests run: 235, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

测试类数按 `target/surefire-reports/TEST-*.xml` 计为 **39** 个（#249 的用例加在既有的 `MybatisProfileRepositoryTest` 内，不新增测试类）。

E2E 口径：本项目未搭建自动化 E2E（无 Playwright/Cypress 等框架），**以 FE-3 真机联调记录作为 E2E 证据**——即前端三页接真实后端、逐页人工走查并留存截图；这里不虚标「自动化 E2E 已覆盖」。

## 5. 失败定位与结论

- 失败项：**本次无失败**。全量 234 例（#249 合入后 235 例）0 失败 0 错误 0 跳过，无需定位与修复记录。
- 风险与口径保留：
  - 提醒发送失败与 5 分钟重试路径未在真库覆盖，仅由单元测试覆盖（`ReminderScanM6AC2Test`），沿用封版时保留的口径。
  - `mysql profile` 下 M4 投递仍走内存仓储（落库 AC 未定，已列入 MVP3）。
- 结论：四条后端增量与 MVP1 已通过项在 `main` 上集成可用，全链路走查无阻塞项；建议以本记录作为 MVP2 集成回归的收尾依据。
