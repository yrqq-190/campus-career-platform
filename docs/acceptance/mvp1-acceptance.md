# MVP1 验收记录（mvp1-acceptance）

> 依据《11 MVP1 强评审》P5 / P16。**第 6 节只能验收人填写并署名，被验收方不可自填「通过」。**

## 1. 基本信息

| 项目 | 内容 |
|---|---|
| 被验收方 | A 组（陈雪、贾小舒、赵蔚、卢果、颜睿卿、熊尚华） |
| 验收方 | 第六组 |
| 验收日期 | 2026-12-04，交付前逐条实跑校验；正式交叉验收日由课程助教排班确定（主干暂无 `week11-roles.md`，落档后补） |
| 仓库 | https://github.com/yrqq-190/campus-career-platform（main） |
| MVP1 范围 | 见 `spec/mvp1-scope.md` |
| 演示形态 | 纯后端 API：逐步展示 HTTP 状态码与响应体作证据（不补前端业务页面） |

> 填写责任：被验收方填组别与日期，验收方补全角色。

## 2. 演示环境自检

| 检查项 | 结果 | 证据 |
|---|---|---|
| 依赖就绪（JDK / Maven 版本） | **JDK 17.0.21.1（Temurin）+ Maven 3.9.16**，已就绪 | `java -version`、`mvn -v` 输出；`mvn -B test` → `Tests run: 141, Failures: 0, Errors: 0, Skipped: 0`，`BUILD SUCCESS`（49s，23 个测试类） |
| 数据库就绪（运行方式 + 初始化） | **演示不需要数据库**：默认 profile 排除 `DataSourceAutoConfiguration` 与 MyBatis-Plus 自动配置，数据层走内存仓储；**仓库未引入 H2**，测试全部用 Mockito/mock，不连库 | `src/main/resources/application.yml`（`spring.autoconfigure.exclude`）；`pom.xml` 无 H2 依赖；`MybatisProfileRepositoryTest` 用 mock Mapper |
| 端口占用情况 | **8080**，实测已监听 | `server.port: 8080`；`curl :8080/api/v1/resumes/current` → 200 |
| 演示数据就绪（seed 结果） | **无需 seed**：岗位库（J001 可达 / J003 失效，均带 `isDemo`）、霍兰德 30 题题库、面经 6 条随启动加载 | `JobCatalog`、`InterviewNoteListAC1Test`；`GET /jobs/recommendations` 返回 `isDemo=true` |
| 回滚方式 | 代码回滚：`git fetch --tags && git reset --hard mvp1-demo`，实测 HEAD 回到 `266b2637`、`git status --short` 为空，约 2 秒。前端重建：`cd frontend && npm ci && npm run build`，实测 217 包、9.74 s、`dist` 8 文件 1.4 MB。数据重置：默认 profile 不连库（内存仓储，进程重启即恢复初始数据），无需执行 SQL。环境重建：`mvn -B spring-boot:run`，本机实测起在 8080（D 层「验收机环境」未验证）。 | `docs/demo/mvp1-rollback.md` 第 1、2、5 节；A（代码回滚）、B（前端重建）两层实测通过，C（数据重置，需 MySQL）、D（验收机环境重建）在该文档中标「未验证」，如实登记、不代填 |

> 填写责任：被验收方提供，验收方核实。跑不起来如实记「阻塞」，补丁列 P0，不得跳过自检。

## 3. 演示脚本执行记录

| 步骤 | 操作 | 预期 | 实际 | 证据 | 结论 |
|---|---|---|---|---|---|
| 1 | 待填 | 待填 | 待填 | 待填 | 待填 |

> 填写责任：验收方记录人填。

## 4. AC 逐条验收

> **本表填写分工**：「演示状态」「实际 / 证据」两列由被验收方（卢果）提供，依据 54 条全局编号逐条实测或对应到测试类方法；「结论」列由验收方填写并署名，被验收方不自填。
> 「预期」列为 `spec/mvp1-scope.md` 总表原文的一行摘要，用于对照，不构成验收判断。

| AC | 演示状态 | 预期 | 实际 / 证据 | 结论 |
|---|---|---|---|---|
| M1-AC-1 | 可演示（实测） | 完整链路解析成功 | `POST /api/v1/resumes` → **201**，`data.status=PENDING_CONFIRM`，四类字段均为数组 | 待验收方 |
| M1-AC-2 | 可演示（实测） | 确认后写入并在下游生效 | `POST /resumes/confirm` → **200**；随后 `GET /resumes/current` → **200**，内容一致 | 待验收方 |
| M1-AC-3 | 可演示（实测） | 超过 10MB → 413 | 11MB PDF → **413** `RESUME_TOO_LARGE` | 待验收方 |
| M1-AC-4 | 可演示（测试） | 四类字段部分为空仍成功 | `ResumeParseFallbackControllerTest#ac4EmptyCategoriesReturned` | 待验收方 |
| M1-AC-5 | 可演示（实测） | 格式不支持 → 415 | txt 文件 → **415** `RESUME_FORMAT_UNSUPPORTED` | 待验收方 |
| M1-AC-6 | 可演示（测试） | 30s×3 次后 504 | `ResumeParseFallbackControllerTest#ac6Timeout`（桩提速，非真等 92 秒） | 待验收方 |
| M1-AC-7 | 可演示（测试） | 模型输出不合法 → 502 | `#ac7NaturalLanguage`、`#ac7MissingRequiredField` | 待验收方 |
| M1-AC-8 | 可演示（测试） | 未抽到有效字段 → 422 | `#ac8NoValidField` | 待验收方 |
| M1-AC-9 | 可演示（测试） | 失败时档案不被破坏 | `#ac9ArchiveUntouched` | 待验收方 |
| M2-AC-1 | 可演示（实测） | 答完 30 题得六维分数 | `POST /api/v1/holland/submissions` → **201**，`scores={"R":60,"I":40,"A":73,"S":27,"E":60,"C":40}` | 待验收方 |
| M2-AC-2 | 可演示（实测） | 画像四项输出齐全 | `GET /api/v1/holland/profile` → **200** | 待验收方 |
| M2-AC-3 | 可演示（实测） | 重新生成替换旧画像 | `POST /api/v1/holland/profile/regenerate` → **200**（总表端点列写错，见附录 A.2） | 待验收方 |
| M2-AC-4 | 可演示（测试） | 中途退出可续答 | `QuizControllerTest#resumeFromSeventeenth` | 待验收方 |
| M2-AC-5 | 可演示（测试） | 技能缺失记降级标记 | `ProfileControllerTest#skillGapsIsMarkerWhenSkillsEmpty` | 待验收方 |
| M2-AC-6 | 可演示（实测） | 未答完提交 → 422 | 少答一题提交 → **422** `QUIZ_INCOMPLETE` | 待验收方 |
| M2-AC-7 | 可演示（实测） | 重复提交 → 409 | 二次提交 → **409** `QUIZ_DUPLICATE_SUBMIT`（此前无自动化用例，本次实测补上） | 待验收方 |
| M2-AC-8 | 可演示（测试） | 计分无法回溯 → 500 | `ProfileSynthesizerTest#untraceableScoresRejected`（构造每维 4 条 trace 断言抛 `ScoreNotTraceableException`）；链路三处校验：`QuizService` 提交前、`ProfileSynthesizer` 合成前、`ProfileExceptionAdvice` 映射 500。正常请求不可达，需构造损坏数据 | 待验收方 |
| M3-AC-1 | 可演示（实测） | 卡片展示命中技能理由 | `GET /api/v1/jobs/recommendations` → **200**，`reason="命中技能：Java、Spring Boot"` | 待验收方 |
| M3-AC-2 | 可演示（测试） | 无技能 → 空态标记 | `JobRecommendationControllerTest#noSkillsMarksProfileSkillMissing` | 待验收方 |
| M3-AC-3 | 可演示（实测） | 外链失效 → 404 + 重检入口 | `GET /api/v1/jobs/J003/link` → **404** `JOB_LINK_INVALID`，带 `retryKeyword`、`retryUrl` | 待验收方 |
| M3-AC-4 | 可演示（实测） | 演示数据带标识 | 推荐列表响应含 `isDemo=true` | 待验收方 |
| M3-AC-5 | 可演示（测试） | 技能完整但无命中 → 空态 | `JobRecommendationControllerTest#noMatchKeepsStatusNull` | 待验收方 |
| M4-AC-1 | **未实现** | 已查看 → 已约面 | 无 `application` 业务包；`application` 表已建但无代码 | 待验收方 |
| M4-AC-2 | **未实现** | 重复登记 → 409 | 同上 | 待验收方 |
| M4-AC-3 | **未实现** | 非法状态流转 → 409 | 同上 | 待验收方 |
| M4-AC-4 | 不演示 | 返回页面不自动变已投递 | 前端仅骨架（#164），无业务页 | 待验收方 |
| M4-AC-5 | **未实现** | 已投递 → 已约面 | 同 M4-AC-1 | 待验收方 |
| M5-AC-1 | 可演示（实测） | 成功开启面试 | `POST /api/v1/mock-interviews` → **201**，返回 `sessionId` 与首题 | 待验收方 |
| M5-AC-2 | 可演示（实测） | 单题作答与评分 | `POST /mock-interviews/{id}/answers` → **200**，`score=100`、`scoreStatus=COMPLETE` | 待验收方 |
| M5-AC-3 | 可演示（实测） | 生成报告并归档（幂等） | `POST /mock-interviews/{id}/report` → **201**；重复调用仍 **201** | 待验收方 |
| M5-AC-4 | 可演示（实测） | JD 为空 → 400 | 空 `{}` 请求 → **400** `JD_REQUIRED` | 待验收方 |
| M5-AC-5 | 可演示（实测） | 极短且零命中 → 低分 | 作答「不知道」→ **200**，`score=0`、`scoreStatus=PARTIAL` | 待验收方 |
| M5-AC-6 | 不演示 | 网络中断草稿保留 | 前端仅骨架 | 待验收方 |
| M6-AC-1 | **未实现** | 成功登记面试 | 无 `interview` 业务包 | 待验收方 |
| M6-AC-2 | **未实现** | 多级提醒 5 个节点 | 无调度实现 | 待验收方 |
| M6-AC-3 | **未实现** | 复盘提醒 | 同上 | 待验收方 |
| M6-AC-4 | **未实现** | 导出 `.ics` | 同上 | 待验收方 |
| M6-AC-5 | **未实现** | 取消后阻断提醒 | 同上 | 待验收方 |
| M6-AC-6 | **未实现** | 发送失败重试 3 次 | 同上 | 待验收方 |
| M6-AC-7 | **未实现** | 重复触发幂等 | 同上 | 待验收方 |
| M6-AC-8 | **未实现** | 无出发时间降级 | 同上 | 待验收方 |
| M6-AC-9 | **未实现** | 改期后提醒重算 | 同上 | 待验收方 |
| M7-AC-1 | 可演示（实测） | 筛选实时返回、仅给外链 | `GET /api/v1/interview-notes` → **200**，`total=6`，每项只有 `url` 无正文 | 待验收方 |
| M7-AC-2 | **未实现** | 外链有效 → 打开原页 | 无 `/interview-notes/{id}/reachability` 端点 | 待验收方 |
| M7-AC-3 | 可演示（测试） | 无匹配 → 空态不崩 | `InterviewNoteListAC3Test#noMatchReturnsEmpty` | 待验收方 |
| M7-AC-4 | **未实现** | 外链失效 → 兜底标记 | `linkStatus` 为静态字段，无主动探测 | 待验收方 |
| M7-AC-5 | 可演示（实测） | 演示数据带标识 | 列表响应每项含 `isDemo` | 待验收方 |
| M8-AC-1 | **未实现** | 四分区聚合 | 无 `dashboard` 包；`v_dashboard` 视图无代码读取 | 待验收方 |
| M8-AC-2 | **未实现** | 看板不提供编辑 | 同上 | 待验收方 |
| M8-AC-3 | **未实现** | 部分分区空态 | 同上 | 待验收方 |
| M8-AC-4 | **未实现** | 突出两类滞留 | 同上 | 待验收方 |
| M8-AC-5 | 不演示 | 就业中心只读 | 依赖 MVP2 登录态，结论写「豁免，理由见 `spec/module-08`」 | 待验收方 |
| M8-AC-6 | **未实现** | 越权 → 403 | `ErrorCode` 无 `DASHBOARD_FORBIDDEN` | 待验收方 |
| M8-AC-7 | **未实现** | 分区失败可重试 | 同上 | 待验收方 |

**汇总**：54 条中可演示 **30** 条（实测 19 + 测试覆盖 11）、未实现 **21** 条、不演示 **3** 条。按模块：M1 9/9、M2 8/8、M3 5/5、M4 0/5、M5 5/6、M6 0/9、M7 3/5、M8 0/7。

> 填写责任：验收方填并下结论。无证据不通过；AC 歧义记入 `spec-badpoints.md`。

## 5. PR 闭环检查


| 检查项 | 结果 | 证据（PR 号 / 记录文件） |
|---|---|---|
| 关联 Issue 和 spec/AC | 待填 | 待填 |
| 测试证据可复现 | 待填 | 待填 |
| Agent 评审记录存在 | 待填 | 待填 |
| 人工裁决明确 | 待填 | 待填 |
| 整改复查记录完整 | 待填 | 待填 |

> 填写责任：验收方填，查 GitHub PR 页面，不靠口述；缺记录标「整改」。

## 6. 验收结论（仅验收人填写并署名）

结论：待验收人填写（通过 / 整改 / 阻塞）

署名：____________　　日期：____________

> 本节由验收方填写。被验收方不得自填。

## 7. 补丁清单

| 编号 | 现象 | 优先级（P0/P1/P2） | 怎么算修好 | 负责人 |
|---|---|---|---|---|
| P1-01 | Mapper 层没有自动化 SQL 测试；索引第 4 节第 14 条曾称 #154 已补 | 待验收方定 | 补 `HollandProfileMapperSqlTest`；或按选项 2 如实标注（#195 已做）并登记 MVP2 | 贾小舒 |
| P1-02 | `seed.sql` 无 `application` 记录，mysql profile 下 M5 会被 `JD_REQUIRED` 挡住 | 待验收方定 | 补 1 条 `application`，或在演示脚本里把投递步骤前移 | 赵蔚 |
| P1-03 | M4 投递登记未实现，全仓无 `ApplicationController` | 待验收方定 | 实现 `POST /api/v1/applications` 与 `PATCH /{id}`，跑通 AC-1/2/3/5 | 赵蔚 |
| P1-04 | M6 面试登记与多级提醒未实现，无 `.ics` 导出 | 待验收方定 | 实现登记/改期/取消与导出，跑通 AC-1～9 | 卢果 |
| P1-05 | M8 看板未实现，`/api/v1/dashboard` 无映射 | 待验收方定 | 实现四分区聚合，跑通 AC-1/2/3/4/6/7；AC-5 写豁免 | 熊尚华 |
| P1-06 | `expected_industry` 用 `VARCHAR(128)`，与另三个 JSON 字段不一致（Issue #175） | 待验收方定 | 改 `JSON`，同步 mapper、仓储、测试与 architecture 4.2.4 响应体 | 贾小舒 |
| P1-07 | 意向城市与期望行业无写入端点（Issue #136） | 待验收方定 | 新增 `PUT /api/v1/holland/profile/intent`，补 spec 写入约定 | 贾小舒 |
| P2-01 | 自检清单第 3 节第 2 条对新学号断言 `isDemo` 不成立 | 待验收方定 | 改为断言 `items=[]` + `status=PROFILE_SKILL_MISSING` | 卢果 |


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

实测时间 2026-12-04；代码版本 main @ `7652c47`（自 `266b263` 起 9 笔提交均只改 `docs/`、`spec/`、`CLAUDE.md`，`src/` 无改动，故测试与接口行为与 `266b263` 一致）。学生身份统一用 `X-Student-Id: stu-w11-a01`。

### A.2 三处已知问题（供验收方定项参考，不预设优先级）

| # | 现象 | 影响 | 处置 |
|---|---|---|---|
| 1 | **未实现的端点返回 500 而非 404**：`POST /api/v1/applications`、`POST /api/v1/interviews`、`GET /api/v1/dashboard`、`GET /api/v1/interview-notes/{id}/reachability` 实测均 `500 INTERNAL_ERROR`（业务层 404 正常：未知 `sessionId` 返回 404） | 验收方自行拼 URL 试 M4/M6/M8 时会看到「系统崩了」，而非「该模块未实现」 | 未修，建议进补丁：公共层把 `NoResourceFoundException` 映射为 404 `NOT_FOUND`。演示不访问这四个路径 |
| 2 | 总表 `M2-AC-3` 端点曾写成 `POST /api/v1/holland/sessions`，实际实现是 `POST /api/v1/holland/profile/regenerate` | 照旧表点会 404 | **已回写**：`spec/mvp1-scope.md` 第 71 行现为 `/holland/profile/regenerate`（提交 `7652c473`），本 PR 不再重复修改 spec |
| 3 | 文档两处写「15 篇 `pr-*.md`」，main 上实际 17 篇（对应 14 个 PR，#119/#120/#121 各两份记录） | PR 闭环自查按 15 篇会漏 2 篇 | #189 已按 17 篇执行并加说明，文档订正随该 PR 合并 |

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
  curl -s -o /dev/null -H "$S" -H 'Content-Type: application/json' \
    -X PUT $B/holland/answers -d "{\"questionId\":$q,\"option\":$(( q % 4 + 1 ))}"
done
# 每题 200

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
