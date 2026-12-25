# MVP2 上下文控制规则（Agent 协作白名单与提示词模板）

> 状态：定稿（2026-12-24）· 起草 陈雪（代）· 复核 贾小舒
> 依据：第 14 周 PPT「上下文控制与 Agent 协作」（0.8 分）· `CLAUDE.md` 幻觉黑名单 · `docs/review/mvp2-task-boundaries.md` 四类边界
> 原则：每个任务只装载「必读上下文」，只允许改动「白名单文件」；越界改动一律回退并记录。

## 一、为什么需要白名单

本周实例（真实案例）：

1. T14/T15/T17 三个 PR 都触碰共享文件 `ErrorCode.java`——不做跨模块声明，回归口径就会散掉（见 `pr-mvp2-crossmodule.md`）。
2. 门禁执行首次尝试因备份时机错误作废——上下文（备份脚本依赖 `t13_backup` 且须含数据）没装载完整，Agent 与人都可能踩。
3. `db/seed.sql` 是 MVP1 受保护文件，seed 缺 `holland_profile` 数据时只能用临时数据绕过，**不允许顺手改 seed**。

结论：上下文不控制，错误会跨任务传染；白名单是红线的技术表达。

## 二、六任务上下文白名单

| 任务 | Issue | 必读上下文（启动前装载） | 可改白名单 | 禁改（MVP1 受保护） |
|---|---|---|---|---|
| T16 投递状态流转 | #212 | `spec/mvp2-scope.md` §4.1/§五、`pr-mvp2-crossmodule.md`、PR #221/#224 diff | `src/main/java/com/campus/career/application/**`、对应 `src/test/**` | `ErrorCode.java`（已定稿 8 码，只读）、`db/**`、`spec/mvp1-scope.md` |
| T18a 提醒规则与幂等键设计 | #214 | `spec/mvp2-scope.md` §4.2、`mvp2-task-boundaries.md` 边界 2、`db/schema.sql`（reminder 表结构，只读） | 设计文档（PR #215 描述「幂等设计」节） | 一切 `src/**`（设计任务不写代码） |
| T18b 定时扫描与幂等 | #215 | T18a 设计节、`mvp2-task-boundaries.md` 边界 2 | `src/main/java/com/campus/career/reminder/**`（新建）、对应测试 | `ErrorCode.java`（只读）、`interview`/`reminder` 表结构 |
| T19 看板统计聚合 | #216 | `spec/mvp2-scope.md` §4.3、`db/schema.sql`（v_dashboard，只读） | `src/main/java/com/campus/career/dashboard/**`（新建）、对应测试 | `ErrorCode.java`（只读）、MVP1 各 Controller |
| T21 并发幂等 spike | #219 | T15 乐观锁实现（#224）、`docs/review/mvp2-task-boundaries.md` 边界 4 | `docs/adr/002-*.md`（新建） | 一切 `src/**`（spike 只产结论） |
| T22 单元测试 + 回归 | #220 | `docs/review/mvp2-regression-evidence.md`、MVP1 28 条 AC 对照 | `src/test/**` 新增测试类 | `src/main/**`（测试任务不改产品代码） |

**通用禁改清单**（所有任务适用）：`db/schema.sql`、`db/seed.sql`、`db/002_mvp2.sql`、`rollback/**`、`spec/mvp1-scope.md`、`docs/acceptance/**`、`CLAUDE.md`、`frontend/` 已验收页面。

## 三、提示词模板（Agent 任务启动四件套）

每次给 Agent 下任务，提示词必须包含四段，缺一段不启动：

```
【任务】<T 编号 + 一句话目标>（关联 Issue #xxx）
【依据】@spec/mvp2-scope.md <相关节> @CLAUDE.md 第五节黑名单
【白名单】<本任务可改文件，引用第二节表格>
【验收】<绑定的 MVP2-XX-n AC + 验证方式（测试类名 / curl 命令）>
```

**实例**（T18b 真实用例）：

```
【任务】T18b 定时扫描与重复执行不重复提醒（Issue #215）
【依据】@spec/mvp2-scope.md §4.2 与 §五（幂等键 interview_id+node_type 不加 date）@CLAUDE.md 黑名单第 1 条（表名先核 schema）
【白名单】src/main/java/com/campus/career/reminder/** 新建；src/test/** 新增
【验收】MVP2-M6-2（重试 ≤3 次后 REMINDER_SEND_FAILED）、MVP2-M6-3（重复扫描不重复提醒，用例构造同 interview_id+node_type 两次扫描断言仅一条 SENT）
```

## 四、PR 描述任务模板

触碰共享文件（`ErrorCode.java`、`frontend/src/api/http.ts` 等）的 PR，描述必须含三栏，缺一退回：

```
【跨模块影响】<列出触碰的共享文件与影响面>
【回归证据】<MVP1 相关 AC 的回归命令与结果摘要>
【幂等并发】<本变更的幂等键 / 并发防护措施，无则写「不涉及」>
```

分支命名：`feature/issue-<序号>-<简述>`（Issue 建完后用真实序号，不用 T 号）；合并一律 Squash。

## 五、越界处理

1. Agent 改动落在白名单外 → **整块回退**，不接受「顺手改了更合理」；
2. 确有必要改动受保护文件 → 停下，走授权：在 Issue 里说明理由 → 范围裁判（陈雪）批准 → 单独 PR 评审；
3. 每次越界与回退记入本文件第六节台账——PPT 对「越界未授权」扣 0.8，台账是「授权与否」的唯一证据。

## 六、越界与例外台账

| 日期 | 事件 | 处置 | 授权 |
|---|---|---|---|
| 2026-12-24 | 门禁执行需临时数据（seed 缺 holland_profile），有人提议改 `db/seed.sql` | 改用临时 INSERT（未入库），seed 不动；已知限制登记 | 陈雪（否决改 seed） |
| 2026-12-24 | T16 PR #230 全部落在 application 白名单内 | 合规，无越界 | — |
| 2026-12-24 | T14/T15/T17 触碰共享 `ErrorCode.java` | 三栏声明齐全，回归已验证 | 已在合并时确认 |
