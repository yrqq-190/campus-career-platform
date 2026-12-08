# MVP1 范围（范围级）

本文件只回答「第一版做到哪、由哪些模块组成、谁负责、依赖谁」。
模块细节（用户故事、AC、边界与异常、功能需求）写在各自的 module 文件中，不在本文件重复。

## 一句话演示路径

学生上传简历 → 系统解析并逐项确认 → 做霍兰德问卷得画像 → 看到匹配岗位与理由 →
跳 BOSS 投递 → 回平台登记投递状态 → 文字模拟面试 → 登记面试并按多级提醒到面 →
面后复盘 → 在档案看板看到全过程记录。

## MVP1 模块清单

| 模块 | 是否 MVP1 | 端到端角色 | 负责人 | 依赖 |
| --- | --- | --- | --- | --- |
| M1 简历上传与解析 | 是 | 输入入口 | 贾小舒 | 无 |
| M2 霍兰德问卷与画像 | 是 | 输入入口 | 贾小舒 | M1 |
| M3 岗位推荐与外链 | 是 | 核心处理 | 赵蔚 | M2 |
| M4 投递状态登记 | 是 | 核心处理 | 赵蔚 | M3 |
| M5 文字模拟面试 | 是 | 核心处理 | 卢果 | M2、M4 |
| M6 面试登记与多级提醒 | 是 | 核心处理 | 卢果 | M4 |
| M7 面经外链与筛选 | 是 | 辅助查询 | 熊尚华 | M2 |
| M8 求职档案看板 | 是 | 输出出口（MVP1 以学生视角为主；就业中心只读视图按 M8 AC-5 的 MVP2 前置说明，完整验收后置。） | 熊尚华 | M1–M7 |
| 语音作答与语音评分 | 否 | — | — | MVP2 |
| 企业端招聘管理 | 否 | — | — | MVP2 |
| 自有岗位库与站内投递 | 否 | — | — | MVP2（只做跳转） |
| 在线笔试与视频面试 | 否 | — | — | MVP2 |
| 摄像头行为与仪态分析 | 否 | — | — | MVP2 |
| 面经正文抓取与转载 | 否 | — | — | MVP2（只做外链） |
| 录用概率预测 | 否 | — | — | MVP2 |
| 社区与私信 | 否 | — | — | MVP2 |
| 账号注册登录 | 否 | — | — | MVP2 |
| 就业中心审核与导出 | 否（P1） | — | — | MVP2（只做只读看板） |

## 术语与提醒基准（口径唯一，各模块不得另造说法）

- 统一称「多级提醒」：前 3 天、前 1 天、前 2 小时、前 30 分钟四个节点，加结束后复盘，共 5 次触发。
- 计算基准：前 3 天 / 前 1 天 / 前 30 分钟按**面试开始时间**；前 2 小时按**出发时间**。
- 具体渠道（站内信 + 邮件 + .ics）、返回码与异常处理写在 module-06，不在本文件展开。
- 上传文件大小上限统一为 MAX_RESUME_SIZE = 10MB，M1 按此值校验；其他模块涉及上传时直接引用本值，不另行定义。

## 原验收要求的去向

原各模块验收要求已移交至对应模块 spec，不在范围文件重复：

- 简历解析、画像 → module-01、module-02
- 推荐外链、投递登记 → module-03、module-04
- 模拟面试、面试提醒 → module-05、module-06
- 面经外链、档案看板 → module-07、module-08

## 范围限制

完整 Non-Goals 与产品约定以 [项目上下文](../context.md) 为准。
范围变更须同步更新本文件与相关模块 spec，不通过实现细节隐式扩大边界。

## 总表

| 全局编号 | 模块 | 原编号 | 类型 | 一句话 | 对应端点 | 演示状态 |
|---|---|---|---|---|---|---|
| M1-AC-1 | M1 简历解析 | AC-1 | 正常 | 完整链路解析成功 | `POST /api/v1/resumes` | 可演示（实测） |
| M1-AC-2 | M1 | AC-2 | 正常 | 确认后写入并在下游生效 | `POST /api/v1/resumes/confirm` | 可演示（实测） |
| M1-AC-3 | M1 | AC-3 | 边界 | 文件大小上限 10MB → 413 | `POST /api/v1/resumes` | 可演示（实测） |
| M1-AC-4 | M1 | AC-4 | 边界 | 四类字段部分为空仍 201 | `POST /api/v1/resumes` | 可演示（测试） |
| M1-AC-5 | M1 | AC-5 | 异常 | 格式不支持或不可读 → 415 | `POST /api/v1/resumes` | 可演示（实测） |
| M1-AC-6 | M1 | AC-6 | 异常 | 30s×3 后 504 `PARSE_TIMEOUT` | `POST /api/v1/resumes` | 可演示（测试） |
| M1-AC-7 | M1 | AC-7 | 异常 | 模型输出不合法 → 502，不重试 | `POST /api/v1/resumes` | 可演示（测试） |
| M1-AC-8 | M1 | AC-8 | 异常 | 未抽到有效字段 → 422 | `POST /api/v1/resumes` | 可演示（测试） |
| M1-AC-9 | M1 | AC-9 | 异常 | 失败时现有档案不被破坏 | 全部 M1 端点 | 可演示（测试） |
| M2-AC-1 | M2 画像 | AC-1 | 正常 | 答完 30 题得六维分数 | `POST /api/v1/holland/submissions` | 可演示（实测） |
| M2-AC-2 | M2 | AC-2 | 正常 | 画像四项输出齐全 | `PUT /api/v1/holland/profile/intent` + `GET /api/v1/holland/profile` | 可演示（实测） |
| M2-AC-3 | M2 | AC-3 | 正常 | 重新生成后旧画像被替换 | `POST /api/v1/holland/profile/regenerate` | 可演示（实测） |
| M2-AC-4 | M2 | AC-4 | 边界 | 中途退出可续答 | `PUT /api/v1/holland/answers` | 可演示（测试） |
| M2-AC-5 | M2 | AC-5 | 边界 | 技能缺失时返回降级标记 `PROFILE_SKILL_MISSING` | `GET /api/v1/holland/profile` | 可演示（测试） |
| M2-AC-6 | M2 | AC-6 | 异常 | 未答完提交 → 422 `QUIZ_INCOMPLETE` | `POST /api/v1/holland/submissions` | 可演示（实测） |
| M2-AC-7 | M2 | AC-7 | 异常 | 重复提交 → 409 `QUIZ_DUPLICATE_SUBMIT` | `POST /api/v1/holland/submissions` | 可演示（实测） |
| M2-AC-8 | M2 | AC-8 | 异常 | 计分无法回溯 → 500 `SCORE_NOT_TRACEABLE` | `POST /api/v1/holland/submissions` | 可演示（测试） |
| M3-AC-1 | M3 推荐 | AC-1 | 正常 | 卡片展示「命中 X 技能」理由 | `GET /api/v1/jobs/recommendations` | 可演示（实测） |
| M3-AC-2 | M3 | AC-2 | 边界 | 无技能 → 200 空态 + `PROFILE_SKILL_MISSING` | `GET /api/v1/jobs/recommendations` | 可演示（测试） |
| M3-AC-3 | M3 | AC-3 | 异常 | 外链失效 → 404 `JOB_LINK_INVALID` + 重检链接 | `GET /api/v1/jobs/{jobId}/link` | 可演示（实测） |
| M3-AC-4 | M3 | AC-4 | 异常 | 演示数据带「演示数据」标识 | `GET /api/v1/jobs/recommendations` | 可演示（实测） |
| M3-AC-5 | M3 | AC-5 | 边界 | 技能完整但无命中 → 200 空态 | `GET /api/v1/jobs/recommendations` | 可演示（测试） |
| M4-AC-1 | M4 投递 | AC-1 | 正常 | 已查看 → 已约面 允许流转 | `PATCH /api/v1/applications/{id}` | 未实现 |
| M4-AC-2 | M4 | AC-2 | 边界 | 重复登记 → 409 `ALREADY_APPLIED` | `POST /api/v1/applications` | 未实现 |
| M4-AC-3 | M4 | AC-3 | 异常 | 非法流转 → 409 `INVALID_STATUS_TRANSITION` | `PATCH /api/v1/applications/{id}` | 未实现 |
| M4-AC-4 | M4 | AC-4 | 异常 | 返回页面不自动变「已投递」 | 前端 | 不演示（依赖 MVP2） |
| M4-AC-5 | M4 | AC-5 | 正常 | 已投递 → 已约面 允许流转 | `PATCH /api/v1/applications/{id}` | 未实现 |
| M5-AC-1 | M5 模拟面试 | AC-1 | 正常 | 成功开启面试 | `POST /api/v1/mock-interviews` | 可演示（实测） |
| M5-AC-2 | M5 | AC-2 | 正常 | 单题作答与评分 | `POST /api/v1/mock-interviews/{id}/answers` | 可演示（实测） |
| M5-AC-3 | M5 | AC-3 | 正常 | 生成报告并归档（幂等） | `POST /api/v1/mock-interviews/{id}/report` | 可演示（实测） |
| M5-AC-4 | M5 | AC-4 | 异常 | JD 为空 → 400 `JD_REQUIRED` | `POST /api/v1/mock-interviews` | 可演示（实测） |
| M5-AC-5 | M5 | AC-5 | 边界 | 回答极短且零命中 → 记 0 分 | `POST /api/v1/mock-interviews/{id}/answers` | 可演示（实测） |
| M5-AC-6 | M5 | AC-6 | 异常 | 网络中断 → 草稿保留、不记 0 分 | 前端 | 不演示（依赖 MVP2） |
| M6-AC-1 | M6 提醒 | AC-1 | 正常 | 成功登记面试 | `POST /api/v1/interviews` | 未实现 |
| M6-AC-2 | M6 | AC-2 | 正常 | 触发多级提醒（5 节点） | 调度器 | 未实现 |
| M6-AC-3 | M6 | AC-3 | 正常 | 触发复盘提醒 | 调度器 | 未实现 |
| M6-AC-4 | M6 | AC-4 | 正常 | 导出 `.ics` 日历文件 | `GET /api/v1/interviews/{id}/calendar` | 未实现 |
| M6-AC-5 | M6 | AC-5 | 异常 | 取消后阻断提醒 | `PATCH /api/v1/interviews/{id}` | 未实现 |
| M6-AC-6 | M6 | AC-6 | 异常 | 发送失败重试 3 次 → 500 | 调度器 | 未实现 |
| M6-AC-7 | M6 | AC-7 | 异常 | 定时任务重复触发 → 幂等拦截 | 调度器 | 未实现 |
| M6-AC-8 | M6 | AC-8 | 边界 | 基准缺失（无出发时间）降级 | `POST /api/v1/interviews` | 未实现 |
| M6-AC-9 | M6 | AC-9 | 边界 | 改期后提醒重算，旧提醒失效 | `PATCH /api/v1/interviews/{id}` | 未实现 |
| M7-AC-1 | M7 面经 | AC-1 | 正常 | 筛选实时返回，仅外链不含正文 | `GET /api/v1/interview-notes` | 可演示（实测） |
| M7-AC-2 | M7 | AC-2 | 正常 | 外链有效 → 打开原发布页 | `GET /api/v1/interview-notes/{id}/reachability` | 未实现 |
| M7-AC-3 | M7 | AC-3 | 边界 | 无匹配或画像方向缺失 → 空态不崩 | `GET /api/v1/interview-notes` | 可演示（测试） |
| M7-AC-4 | M7 | AC-4 | 异常 | 外链失效 → 兜底提示 + 标记来源 | `GET /api/v1/interview-notes/{id}/reachability` | 未实现 |
| M7-AC-5 | M7 | AC-5 | 异常 | 演示数据带标识，不与真实混用 | `GET /api/v1/interview-notes` | 可演示（实测） |
| M8-AC-1 | M8 看板 | AC-1 | 正常 | 四分区聚合完整链路 | `GET /api/v1/dashboard` | 未实现 |
| M8-AC-2 | M8 | AC-2 | 正常 | 看板不提供编辑，跳回源模块 | `GET /api/v1/dashboard` | 未实现 |
| M8-AC-3 | M8 | AC-3 | 边界 | 部分分区无数据 → 空态，其余正常 | `GET /api/v1/dashboard` | 未实现 |
| M8-AC-4 | M8 | AC-4 | 正常 | 突出「已投递未约面」「约面未复盘」 | `GET /api/v1/dashboard` | 未实现 |
| M8-AC-5 | M8 | AC-5 | 约束 | 就业中心账号只读（依赖 MVP2 登录，MVP1 以 NFR-3 验收） | — | 不演示（依赖 MVP2） |
| M8-AC-6 | M8 | AC-6 | 异常 | 访问他人看板 → 403 `DASHBOARD_FORBIDDEN` | `GET /api/v1/dashboard` | 未实现 |
| M8-AC-7 | M8 | AC-7 | 异常 | 分区加载失败 → 重试入口，与空态区分 | `GET /api/v1/dashboard` | 未实现 |

## 使用说明（写在表前）

1. **验收一律用全局编号**（`M1-AC-6`），避免 8 个模块各有 AC-1 的歧义。
2. 「演示状态」列由卢果实测后填：`可演示（实测）` / `可演示（测试）` / `未实现` / `不演示（依赖 MVP2）`。**已于 2026-12-06 现场验收后回填完毕（54/54：实测 19 + 测试 11 + 未实现 21 + 不演示 3）**；验收结论（通过 / 整改 / 豁免）在 `docs/acceptance/mvp1-acceptance.md` 第 4 节，与本表全局编号一一对应，本表不重复记结论。
3. 演示脚本（`mvp1-demo-script.md`）每一步的「对应 AC」列引用本表全局编号。
4. `M8-AC-5` 依赖 MVP2 的账号体系，MVP1 期间以 NFR-3（看板只读）验收，验收表第 4 节结论写「豁免，理由见 spec/module-08 AC-5 下方说明」。
