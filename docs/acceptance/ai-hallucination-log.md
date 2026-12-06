# 第 11 周 · AI 幻觉复盘（被验收方初稿）

> 本文件由被验收方提供初稿，验收方核实后在原条目上补充/确认。字段按《11 MVP1 强评审》P10 / P17：原表述、问题类型、影响 AC、证伪方式、处置与回写。
>
> 幻觉定义：AI 或 AI 辅助生成的文档给出的**与仓库事实不符**的陈述——引用不存在的文件、把昵称当账号、把旧快照当终态、跨文件复制相反事实、按惯例补出不存在的契约。与 `spec-badpoints.md` 的分工：那边是需求文档自身的问题，这边是**生成/转述过程造出来的事实错误**。
>
> 取样范围：第 10 周评审与索引维护（11-28 — 12-03），每条都已在 main `266b2637` 上复核。

## 1. 不存在的测试类被写成「整改已补齐」

- **原表述**：`docs/review/index.md` 第 4 节第 14 条写「#154 的复查结论由『整改』转为通过：整改补 `HollandProfileMapperSqlTest`（H2 MySQL 模式），陈雪复查后 APPROVE，12-01 23:30（+08:00）合并」。
- **问题类型**：虚构证据（引用仓库里不存在的文件，并把复查结论挂在它上面）
- **影响 AC**：M2 AC-3（重新生成整体替换）与 #154 的落库证据链。第 11 周 `docs/acceptance/mvp1-acceptance.md` 第 4 节 M2-AC-3 现为「可演示（实测）」（第 56 行），第 10 周 `docs/acceptance/w10-acceptance.md` 第三节 AC-3 仍为「待验」，两表口径不同；但该 AC 的实测证据只有 `POST /holland/profile/regenerate → 200`，验收方若按索引第 14 条去找 SQL 测试会 0 命中。
- **证伪方式**：`git ls-files | grep HollandProfileMapperSqlTest` 在 main 上 0 命中；实际存在的是 `src/test/java/com/campus/career/holland/profile/MybatisProfileRepositoryTest.java`（10,821 B），其类注释第 36–40 行自述「本类不覆盖 SQL 本身……没有自动化 SQL 测试，真库执行留到 D4 联调」。评审原文 `docs/review/pr-154.md` 第 24 行也只是「类注释称……但 PR 内无该类」，并没有说后续补上了这个类。
- **处置与回写**：已回写（#195）。索引第 3 节 #154 行与第 4 节第 14 条均改为「整改按选项 2 删注释、如实标注 SQL 未在真实库执行；复查依据是手工 H2 脚本，main 上无自动化 SQL 测试」，并把这一行的 `KST` 误标改回 UTC；`mvp1-patch-list.md` 已登记 P1-01「补 Mapper SQL 自动化测试」。本条不阻塞合并。

## 2. 两个群昵称被并成一个 GitHub 账号

- **原表述**：12-02 索引与群消息写「『时来运转转转』在 GitHub 查无 `s11ppo1t4`（`/users/s11ppo1t4` 返回 404），#173 只有赵蔚一条 APPROVED，第二评审人待补」。
- **问题类型**：实体误认（把微信群昵称当 GitHub login，并把两个昵称当成同一个人）
- **影响 AC**：不影响功能 AC；影响 pr-gate 第 17 行与 #173 终态判定，差点把已达标的评审写成「缺人」并去催第三个人。
- **证伪方式**：`GET /users/s11ppo1t4` 返回 404 只能证明「这不是一个 GitHub 账号」，不能证明「人不存在」；`GET /pulls/173/reviews` 实有两条 APPROVED——`David66-1` 12-01 15:32:31Z、`xue408-ai` 12-01 16:42:40Z，评审人（赵蔚、陈雪）均非提交人；`s11ppo1t4` 是赵蔚的群昵称，`🐾时来运转转转` 对应 `Jiaxiaoshu-bot`（群内确认）。
- **处置与回写**：已回写。`docs/review/index.md` 第 4 节新增第 15 条（PR #186，合并提交 `0bc1ed04`）：昵称不是 login，评审人只按 login 核；第 5 节 #173 条目已改为「已闭合、两条 APPROVED」。

## 3. 把上一版快照当终态写进权威表

- **原表述**：12-03 02:11 前索引第 3 节写 `#146 ... open，CHANGES_REQUESTED`、`#173 ... open，1 条 APPROVED，第二评审人待补`（见 `caff62a7` 的删除行）。
- **问题类型**：状态过期（复用上一版文本，未回 API 重取）
- **影响 AC**：PR 闭环检查（0.8 分）；索引是验收方照查的终态表，两行 open 会被判成「两个 PR 未闭环」。
- **证伪方式**：`GET /pulls/146` → `merged: true`、`merge_commit_sha: b4cdfc18…`、`merged_at: 2026-12-02T02:50:29Z`；`GET /pulls/173` → `merged: true`、`85978413…`、`2026-12-02T02:17:45Z`。
- **处置与回写**：已回写。`caff62a7`（#183）与 `397bef6e` 已订正两行；PR #186 再把 #146 状态列统一为「已合并 `b4cdfc18`」，与全表 27 行同格式。

## 4. 跨文件事实未同步（验收表与索引相反）

- **原表述**：`docs/acceptance/w10-acceptance.md` 的 AC-3 行写「#154 未合并（陈雪 COMMENT：缺 SQL 测试），合并后再验」。
- **问题类型**：跨文件漂移（索引已记 #154 合并，验收表仍写未合并）
- **影响 AC**：M2 AC-3；验收方看验收表会以为前置 PR 未落地，从而把 AC-3 判为「不具备验收条件」。
- **证伪方式**：`GET /pulls/154` → `merged: true`、`merge_commit_sha: c1d8311b…`、12-01 23:30（+08:00）合并；`git show caff62a7 -- docs/acceptance/w10-acceptance.md` 显示该行由「#154 未合并」改为「#154 已合并（`c1d8311`）」。
- **处置与回写**：已回写（#183）。订正只改事实，结论仍是「待验」——AC-3 的端到端行为没有人在 D4 真跑过，不能借合并把结论改成「通过」。

## 5. 按「标准做法」补出不存在的鉴权路径

- **原表述**：`docs/architecture.md` 第 214、261、408 行「失败响应：仅 401 鉴权失败」，第 347、494、523 行失败表列「401 | —（无业务码）| 未登录或 Token 失效」，第 349 行「请求头未带学号（空值）按 401 处理」；`docs/dependency.md` 第 126 行「所有学生数据端点从 JWT 取 studentId」。而同一份 architecture 第 65–66 行明确：MVP1 无登录态、不使用 `Authorization` 与 JWT、缺省或空白回落 `demo-student`，401 在本周不触发。
- **问题类型**：模板性幻觉（照通用后端惯例补鉴权，未对照本项目的身份方案）
- **影响 AC**：M1–M8 的失败响应描述与身份头契约（`X-Student-Id`）；验收方按 401 造用例会得到 200，反而判我们「错误码不符」。
- **证伪方式**：`StudentIdentity.resolve()` 的实际行为是缺省回落 `demo-student`，不抛 401；12-02 的 `403fc6c0`、`f1a6a1bb`、`742987c2` 三笔提交已统一移除 401/JWT 残留；`docs/acceptance/spec-badpoints.md` 第 2 条记录的是同一处矛盾的文档侧表现。
- **处置与回写**：已回写（12-02 main 已统一为 `X-Student-Id` 口径）。`docs/skeletons/T6-m3-recommend.md` L69 已由 #188 处理；`docs/skeletons/T11-m7-notes.md` 的同类 JWT/401 残留由 #189 处理（已 Squash 合并）；`docs/skeletons/T9-m5-mock-session.md`、`docs/skeletons/T10-m6-reminder.md` 共六处由 #193 处理（`35d7813c` 合并），不在本条重复。

## 汇总

| # | 类型 | 一句话 | 状态 |
|---|---|---|---|
| 1 | 虚构证据 | 索引称补了 `HollandProfileMapperSqlTest`，仓库无此类 | 已回写（#195） |
| 2 | 实体误认 | 昵称当 login，误判 #173 缺第二评审人 | 已回写（#186） |
| 3 | 状态过期 | 索引把 #146/#173 记成 open | 已回写（#183、`397bef6e`、#186） |
| 4 | 跨文件漂移 | 验收表写「#154 未合并」 | 已回写（#183） |
| 5 | 模板性幻觉 | 无登录态项目写出 401/JWT 鉴权路径 | 已回写（12-02） |

黑名单规则已同步进 `CLAUDE.md` 第五节，供后续任务下发时直接引用。
