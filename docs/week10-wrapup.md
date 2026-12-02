# 第 10 周收尾复盘（11-26 ～ 11-29）

- 汇总：颜睿卿（记录人 / 看板）
- 数据时间：2026-11-30 09:30（UTC+9），口径全部来自 GitHub API 实拉，可在仓库复现
- 本周主题：MVP1 落地 + 看板收口

## 一、目标 vs 实绩

| 周产出要求 | 要求 | 实绩 | 判定 |
|---|---|---|---|
| 分支 | ≥6 | 14 个业务分支（+ main） | 达成 |
| PR | ≥6 | 20 个（#145–#171） | 达成 |
| 合并 PR | ≥4 | 10 个 | 达成 |
| 评审记录 | ≥6 | `docs/review/` 15 篇（含 TEMPLATE 与索引），本周新落 #140、#156 两篇 | 达成（#155/#163 仍缺） |
| DB 表 | 五表 | #151 新增 `holland_quiz_session` / `quiz_answer` / `mock_interview` / `mock_interview_answer` / `mock_interview_report`；`docs/db` 全库共 13 表 + `v_dashboard` 视图 | 达成 |
| 前端可运行 | 可运行 | PR #164（Vite 6 + Vue 3.5 + TS + Element Plus）本地 lint/typecheck/build 全绿，待评审 | 部分（未合并） |
| AC 验收表 + 演示脚本 | 两份 | `docs/acceptance/w10-acceptance.md`（PR #158，评审中）、`docs/demo/mvp1-demo.md`（PR #166） | 部分（均未合并） |
| 看板 Review↔PR / Done 有证据 / Blocked 有卡点 | 三项 | Review 列卡片均挂对应 PR；Done 列现为 **65** 张，而 closed issue 为 **66** 个——11-30 复查时发现 1 张落差（疑 #114 因 AC-3 未完成被移出 Done，待看板确认）；65 张里有 64 张可追溯、1 张弱证据（#26）；Blocked 0（但 #154/#136 实为阻塞，见第四节） | 部分 |

## 二、本周已合并的 10 个 PR

| PR | 分支 | 结果 |
|---|---|---|
| #145 | docs/issue-144-pr-agent-review | 合并 `826f81ab` |
| #147 | fix/issue-139-interview-note-columns | 合并 `387fc886` |
| #148 | docs/issue-141-agent-scaffold | 合并 `ad8f371f` |
| #149 | docs/issue-140-review-record | 合并 `b0a0593e` |
| #150 | docs/issue-140-index-datefix | 合并 `17a04c27` |
| #151 | feat/db-issue-122-123-m2-m5-tables | 合并 `9a5e91c1` |
| #153 | docs/issue-152-spec-align | 合并 `0ce2e799` |
| #155 | feature/issue-110-m3-job-match-impl | 合并 `e126b1fa` |
| #156 | feature/issue-114-m5-mock-session-impl | 合并 `7dd278a8` |
| #159 | docs/spec-m5-ac5-priority | 合并 `17a91744` |

## 三、12 项检查表结论（`docs/checklist-w10.md`，PR #166）

- 通过 1 项 / 部分 9 项 / 不通过 2 项
- 不通过两项：第 2 项「三件套留痕」（12 份 PR 里只有 #148 提过 `CLAUDE.md`）；第 6 项「评审清单」（0/12 份 PR 带评审清单，风险与回滚 5/12）
- 第 12 项「Done 有验收证据」由全无收窄为 1 张弱证据（#26），逐卡明细见 `docs/checklist-w10-done-audit.md`

## 四、未完成项与卡点

| 项 | 现状 | 卡在哪 | 归口 |
|---|---|---|---|
| 后端 8 端点实跑 | 未执行 | 本机 Java 1.8（pom 要求 17）、无 Maven、无 `mvnw`、无 MySQL | 环境；验收演示仍需真跑 |
| #146 CI 自检 | open，0 review，check unstable | 缺他人评审；workflow 自身尚未在 PR 上跑通 | 陈雪审 |
| #157 #156 评审记录 | 评审请求修改 | 结论「整改」与 #156 已合并（`7dd278a8`）不一致 | 陈雪 |
| #158 AC 验收表 | 评审请求修改 | 引用 3 个不存在的测试类；M2 AC-3 挂未合并的 #154；正文无 Issue | 陈雪 |
| #154 M2 画像 DB 实现 | open | 待评审合并 | 卢果 / 评审人 |
| #163 契约对齐 | open | 待评审合并 | 赵蔚 / 卢果 |
| #169 M5 归档端点 | open | 待评审，AC-3 未达成 | 卢果 |
| #171 M2 接线缺口 | open | D4 联调发现，待评审 | 提交人 |
| M7 面经实现 | 未开 PR | 骨架合了，实现未动 | 熊尚华 |
| #136 意向写入端点 | 契约缺口 | 无端点，AC 无法端到端验证 | 陈雪 / spec |
| `expected_industry` 列类型 | VARCHAR 存 JSON，与另三项不一致 | 建议单开 Issue | 卢果 |

## 五、第 11 周前置（按优先级）

1. 前端：`frontend/` 合入后补 M1–M5 页面，先跑通「上传 → 确认 → 问卷 → 画像 → 推荐 → 面试」一条链；
2. M5 AC-3 归档端点（#169）验收，AC-5 零命中规则在 #156 已改，需在验收表按实际规则改写；
3. M7 开 PR，至少落 AC-1/AC-3；
4. 评审记录补齐 `pr-155.md`、`pr-163.md`，`pr-156.md` 改结论后合并；
5. CI（#146）合入，否则 S8 上半场仍无自动化；
6. 看板：把 #154（等评审）、#136（等 spec）、#169（等评审）移到 Blocked 并写卡点，Review 列只留「有 PR 且可合并」的卡。

## 六、本文件的口径声明

- 所有 PR 数与合并 SHA 由 API 拉取后写入，未手工估算；
- 「部分 / 未达成」不做美化，缺口写得比成绩细；
- 第 11 周若与本文件描述不符，以仓库实况为准，本文件作为基线用于对照。
- 本文件数据截至 2026-11-30 09:30（KST），其后 #154 / #158 / #163 / #164 / #169 / #171 / #177 已合入，终态以 `docs/review/index.md` 第 3 节为准。
