# 第 11 周 · MVP1 补丁清单（被验收方骨架）

> 对应 `docs/acceptance/mvp1-acceptance.md` 第 7 节。按第 11 周红线，`spec-badpoints.md` 只放**需求文档自身**的缺陷，**代码/数据/交付物缺口**放本文件。
>
> 优先级为被验收方建议值，最终由验收方在第 7 节定项并确认；负责人为建议认领人。每条都附可复核的证据，未在本机跑通的不写「预计」。

## 条目

| 编号 | 现象 | 建议优先级 | 怎么算修好 | 证据（可复核） | 建议负责人 |
|---|---|---|---|---|---|
| P1-01 | Mapper 层没有自动化 SQL 测试。索引第 4 节第 14 条曾称 #154 整改补了 `HollandProfileMapperSqlTest`，实际仓库无此类；12-05 已按选项 2 处置（#195 把索引改写为「复查依据是手工 H2 脚本，main 上无自动化 SQL 测试」），仍欠 `HollandProfileMapperSqlTest`，转 MVP2 | P1 | 新增 `HollandProfileMapperSqlTest`（H2 MySQL 模式）覆盖画像读写与整体替换，或把索引改为「手工 H2 脚本验证」并明确不进自动化 | `git ls-files \| grep HollandProfileMapperSqlTest` → 0 命中；现存 `MybatisProfileRepositoryTest.java` 类注释第 36–40 行自述「没有自动化 SQL 测试」 | 贾小舒 |
| P1-02 | `seed.sql` 只有 `student` / `job` / `interview_note` 三类插入，没有 `application` 记录；M5 开场要求「岗位已投递」，用 mysql profile 演示时会被 `JD_REQUIRED` 挡住 | P1 | `seed.sql` 补 1 条 `application`（学生 `2023001`、岗位取 seed 已插入的三条之一，自增 ID 以 `SELECT id FROM job` 为准），或在演示脚本里把投递步骤前移并说明数据来源 | `db/seed.sql` 31 行，`INSERT` 仅第 6、12、26 行三处；`db/schema.sql` 有 `application` 表 | 赵蔚 |
| P1-03 | M4 投递状态登记没有实现：仓库无 `ApplicationController`，`/api/v1/applications` 无任何映射，M4 的 5 条 AC 无法端到端演示 | P1 | 至少实现 `POST /api/v1/applications` 与 `PATCH /api/v1/applications/{id}`，跑通 M4-AC-1/2/3/5，并把实测状态码写进验收表第 3 节 | 全仓 `@RequestMapping` 仅 6 个基路径：`/api/v1/resumes`、`/holland`×2、`/jobs`、`/mock-interviews`、`/interview-notes`；无 `/applications` | 赵蔚 |
| P1-04 | M6 面试登记与多级提醒没有实现：仓库无 `InterviewController`，`/api/v1/interviews` 及 `.ics` 导出无映射，M6 的 9 条 AC 无法演示 | P1 | 实现登记、改期、取消与 `.ics` 导出端点，调度器 5 个触发点可观测（日志或测试），跑通 M6-AC-1..9 | 同上，6 个基路径中无 `/interviews`；`spec/mvp1-scope.md` 第 4 节 M6 共 9 条 AC | 卢果 |
| P1-05 | M8 求职档案看板没有实现：仓库无 `DashboardController`，`/api/v1/dashboard` 无映射，M8 的 7 条 AC（含 M8-AC-5 豁免）无法演示 | P1 | 实现 `GET /api/v1/dashboard` 四分区聚合，跑通 M8-AC-1/2/3/4/6/7；M8-AC-5 按 spec 说明写「豁免，理由见 module-08」 | 同上，6 个基路径中无 `/dashboard`；`spec/mvp1-scope.md` 第 4 节 M8 共 7 条 AC | 熊尚华 |
| P1-06 | `expected_industry` 用 `VARCHAR(128)`，与同表另外三个 JSON 字段不一致，多行业会被静默截断（Issue #175 已立） | P1 | `db/schema.sql` 改为 `JSON`，同步改 #154 的 mapper、仓储与测试；`docs/architecture.md` 4.2.4 画像响应体补该字段 | `db/schema.sql` 第 88 行 `expected_industry VARCHAR(128) NULL`；`spec/module-02-holland-profile.md` 第 99 行要求「与意向城市同构」 | 贾小舒 |
| P1-07 | 意向城市与期望行业只有读取口径，没有写入端点；真实链路 `cities` / `industries` 恒为空数组，M2-AC-2 只能靠测试注入验证 | P1 | 按 Issue #136 新增 `PUT /api/v1/holland/profile/intent`，允许空数组、上限各 ≤ 5 条，并补 spec 写入约定 | `docs/architecture.md` 4.2 五个端点均为取题/作答/提交/读画像/重新生成，无写入端；`InMemoryStudentIntentRepository` 类注释自述「T1 合并前的占位」 | 贾小舒 |
| P2-01 | 验收前清单第三节自检第 2 条断言「推荐响应含 `isDemo`」对新学号不成立：`stu-accept-01` 无档案，返回 `items=[]` + `status=PROFILE_SKILL_MISSING`，`isDemo` 不出现 | P2 | 清单该条改为断言 `items=[]` 与 `status=PROFILE_SKILL_MISSING`；`isDemo` 的断言移到有档案的 `2023001` 用例 | 陈雪 12-04 实跑反馈（本机未复跑，验收时以现场输出为准） | 卢果 |

## 说明

1. **P1-03 / P1-04 / P1-05 是「未实现」而不是「有 bug」**：仓库里确实没有对应 Controller，不是端点内部算错。第 11 周已知口径是演示不点 M4 / M6 / M8 的 URL；清单里登记它们，是为了让验收方知道「不演示」的原因是未实现，而不是临时隐藏。
2. **P1-01 与 `ai-hallucination-log.md` 第 1 条同源**：那条记录的是「索引谎称已补测试」，本条记录的是「代码侧确实缺这个测试」，两处引用同一组证据，不重复计分。
3. **P1-06 / P1-07 有对应 Issue（#175 / #136）**，排在 MVP2 前；本周不修则验收表第 4 节 M2-AC-2 只能写「部分通过 / 依赖注入数据」。
4. 本文件不含需求文档缺陷（8 个模块 AC 重号、401 口径、M5 计分规则等），那些在 `docs/acceptance/spec-badpoints.md`。
