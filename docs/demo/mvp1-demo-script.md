# MVP1 纯后端 API 演示脚本（第 11 周验收）

> 维护：赵蔚 ｜ 更新：2026-12-03 ｜ 依据：陈雪第 11 周验收结论「采用纯后端 API 演示」
> 口径：本文所有「预期」列的值均为实测结果，实测时间 2026-12-03 09:25–09:27（+08:00），
> 环境 `main@266b263` + JDK 17.0.12 + Maven 3.10.2，Response 原文见第四节。
> 演示范围：M1 上传→确认 → M2 问卷→画像 → M3 推荐列表 + 外链失效 404。

## 一、S1 回滚方案

演示前先锚定基线，现场出问题按下面任一条回退。

### 1.1 代码回滚（tag）

基线 tag 已建好并推到远端：`mvp1-demo` → `main@266b263`（"MVP1 验收演示基线（第11周 12.03）"）。

```bash
# 演示前：在本地再打一个当次标记，便于回退到演示前一刻
git tag demo-rehearsal-1203

# 出问题：回到验收基线（只回退代码，不动未提交文件）
git fetch --tags
git reset --hard mvp1-demo

# 回退后核对
git log --oneline -1        # 应为 266b263
git status -s               # 应为空
```

### 1.2 数据回滚（删数据重建）

**默认 profile（本演示使用，不连数据库）**：仓储全在进程内存
（`InMemoryResumeStagingRepository`、`InMemoryConfirmedResumeRepository`），
`Ctrl+C` 停进程即清空，重新启动就是干净的初始态，不需要执行任何 SQL。

**mysql profile（需要落库演示时）**：按外键关闭→清空→重建→重灌种子。

```bash
mysql -u root -p campus_career <<'SQL'
SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE quiz_answer;
TRUNCATE TABLE mock_interview_answer;
TRUNCATE TABLE mock_interview_report;
TRUNCATE TABLE holland_quiz_session;
TRUNCATE TABLE reminder;
TRUNCATE TABLE interview;
TRUNCATE TABLE application;
TRUNCATE TABLE mock_interview;
TRUNCATE TABLE holland_profile;
TRUNCATE TABLE resume;
TRUNCATE TABLE interview_note;
TRUNCATE TABLE job;
TRUNCATE TABLE student;
SET FOREIGN_KEY_CHECKS = 1;
SQL

mysql -u root -p < db/schema.sql
mysql -u root -p < db/seed.sql

# 核对：学生与岗位回到种子状态
mysql -u root -p -e "SELECT COUNT(*) AS students FROM campus_career.student;"
```

## 二、S2 演示步骤表

### 2.0 前置（1 分钟）

1. 起服务（默认 profile，不依赖 MySQL）：

```bash
mvn spring-boot:run
```

2. 准备演示文件：一个文件头为 `%PDF` 的 `demo-resume.pdf`（15 字节即可，走 Mock 解析器）。
3. 约定演示学号 `2021001`；另准备 `demo-empty` 作为「无档案」对照学号。
4. 所有请求带 `X-Student-Id: <学号>`；缺省时回落 `demo-student`。

### 2.1 主链路步骤

| # | 操作 | 预期（HTTP 状态码 + Body 关键字段） | 对应 AC |
|---|---|---|---|
| 1 | `POST /api/v1/resumes`，multipart 传 `demo-resume.pdf` | **201**；`code=OK`；`data.status=PENDING_CONFIRM`；`data.parse` 四类字段齐全：`education` 1 条（含 `school/major/degree/startDate/endDate`）、`skills=["Java","SQL"]`、`projects` 1 条、`internships` 1 条 | AC-1 |
| 2 | `POST /api/v1/resumes/confirm`，提交 `skills=["Java","SQL","Spring Boot","Python"]` | **200**；`code=OK`；`data.status=CONFIRMED`；`data.skillCount=4`；`data.confirmedAt` 非空 | AC-2 |
| 3 | `GET /api/v1/resumes/current` | **200**；`data` 为第 2 步确认的内容，`skills` 4 项 | AC-2 |
| 4 | `GET /api/v1/holland/questions` | **200**；`data.questions` 30 条，每条含 `id/text/dimension/options`；`data.answeredCount=0`、`data.submitted=false` | AC-4 |
| 5 | `PUT /api/v1/holland/answers`，循环 30 次，每次 `{"questionId":n,"option":2}`（n=1..30） | **200**（每次）；`data.saved=true`；`data.answeredCount` 随提交递增至 30 | AC-4 |
| 6 | `POST /api/v1/holland/submissions` | **201**；`data.scores` 六维齐全 `{"R":33,"I":33,"A":33,"S":33,"E":33,"C":33}`；`data.profile.directions` 4 条（含 `name`、`reason`）；`data.profile.skillGaps` 5 条 | AC-1、AC-2 |
| 7 | `GET /api/v1/holland/profile` | **200**；`data` 与第 6 步返回的 `profile` 完全一致（`directions`/`cities`/`industries`/`skillGaps`） | AC-2、AC-3 |
| 8 | `GET /api/v1/jobs/recommendations`，学号 `2021001` | **200**；`data.items` 2 条：`J001` 的 `reason="命中技能：Java、SQL、Spring Boot"`、`linkStatus="OK"`、`isDemo=true`；`J003` 的 `reason="命中技能：Python"`、`linkStatus="INVALID"`、`retryKeyword="Python 数据分析 实习生"`；`data.status` 不出现 | AC-1、AC-3、AC-4 |
| 9 | `GET /api/v1/jobs/J003/link` | **404**；`code=JOB_LINK_INVALID`；`message="该链接可能已失效，已为您按关键词重新检索"`；`retryKeyword="Python 数据分析 实习生"`；`retryUrl` 非空且以 `https://www.zhipin.com/web/geek/job?query=` 开头 | AC-3 |
| 10 | `GET /api/v1/jobs/J001/link`（对照，证明降级不误伤可达外链） | **200**；`data.jobId=J001`；`data.sourceUrl="https://example.com/jobs/J001"` | AC-3 |
| 11 | `GET /api/v1/jobs/recommendations`，学号 `demo-empty`（无档案） | **200**；`data.items=[]`；`data.status="PROFILE_SKILL_MISSING"`；`code` 仍为 `OK` | AC-2 |

### 2.2 失败分支（现场挑 3 个演，均为实测）

| # | 操作 | 预期（HTTP 状态码 + Body 关键字段） | 对应 AC |
|---|---|---|---|
| F1 | `POST /api/v1/resumes` 传 `.txt` | **415**；`code=RESUME_FORMAT_UNSUPPORTED`；`message="仅支持 PDF 与 Word 格式的简历"`；不落暂存区、不建档 | AC-5 |
| F2 | `POST /api/v1/resumes/confirm` 传 `{}` | **422**；`code=NO_VALID_FIELD`；不写正式档案 | AC-8 |
| F3 | 同一学号再次 `POST /api/v1/holland/submissions` | **409**；`code=QUIZ_DUPLICATE_SUBMIT`；`message="问卷已提交，请勿重复提交"`；画像仍为一份 | AC-7 |

### 2.3 讲解要点（每段 30 秒以内）

- **M1**：上传只进暂存区，正式档案一个字没动；确认是状态迁移（200），不是新建资源（201）。
- **M2**：作答逐题落库，刷新不丢；提交一次性生效，重复提交由唯一约束兜住并返回 409。
- **M3**：推荐理由由命中技能生成，可解释；外链失效在列表里只标卡片，点击时才 404，不拖垮整份列表。

## 三、演示命令（可直接粘贴）

```bash
BASE=http://localhost:8080
S=2021001
J='Content-Type: application/json'

# 1. M1 上传
curl -i -X POST $BASE/api/v1/resumes -H "X-Student-Id: $S" -F "file=@demo-resume.pdf"

# 2. M1 确认（skills 决定 M3 的推荐结果，四项都要）
curl -i -X POST $BASE/api/v1/resumes/confirm -H "$J" -H "X-Student-Id: $S" \
  -d '{"resumeId":"r_20261203_252","education":[{"school":"XX大学","major":"软件工程","degree":"本科","startDate":"2022-09","endDate":"2026-06"}],"skills":["Java","SQL","Spring Boot","Python"],"projects":[{"name":"校园二手交易","role":"后端","description":"负责订单与支付模块"}],"internships":[]}'

# 3. M1 读取当前档案
curl -i $BASE/api/v1/resumes/current -H "X-Student-Id: $S"

# 4. M2 取题
curl -i $BASE/api/v1/holland/questions -H "X-Student-Id: $S"

# 5. M2 逐题保存（30 次）
for q in $(seq 1 30); do
  curl -s -X PUT $BASE/api/v1/holland/answers -H "$J" -H "X-Student-Id: $S" \
    -d "{\"questionId\":$q,\"option\":2}"
done

# 6. M2 提交并出画像
curl -i -X POST $BASE/api/v1/holland/submissions -H "X-Student-Id: $S"

# 7. M2 读取画像
curl -i $BASE/api/v1/holland/profile -H "X-Student-Id: $S"

# 8. M3 推荐列表
curl -i $BASE/api/v1/jobs/recommendations -H "X-Student-Id: $S"

# 9. M3 点击失效外链（404）
curl -i $BASE/api/v1/jobs/J003/link -H "X-Student-Id: $S"

# 10. M3 点击可达外链（对照 200）
curl -i $BASE/api/v1/jobs/J001/link -H "X-Student-Id: $S"

# 11. 无档案空态
curl -i $BASE/api/v1/jobs/recommendations -H "X-Student-Id: demo-empty"

# F1 格式不支持
curl -i -X POST $BASE/api/v1/resumes -H "X-Student-Id: $S" -F "file=@demo.txt"

# F2 全空确认
curl -i -X POST $BASE/api/v1/resumes/confirm -H "$J" -H "X-Student-Id: $S" -d '{}'

# F3 重复提交
curl -i -X POST $BASE/api/v1/holland/submissions -H "X-Student-Id: $S"
```

## 四、实测记录

### 4.1 关键响应原文

第 1 步（201）：

```json
{"code":"OK","requestId":"7ee90442","data":{"resumeId":"r_20261203_252","status":"PENDING_CONFIRM","parse":{"education":[{"school":"XX大学","major":"软件工程","degree":"本科","startDate":"2022-09","endDate":"2026-06"}],"skills":["Java","SQL"],"projects":[{"name":"校园二手交易","role":"后端","description":"负责订单与支付模块"}],"internships":[{"company":"某科技有限公司","role":"后端实习生","description":"参与接口开发"}]}}}
```

第 2 步（200）：

```json
{"code":"OK","requestId":"4d690945","data":{"status":"CONFIRMED","confirmedAt":"2026-12-03T09:26:00.264937900Z","skillCount":4}}
```

第 6 步（201）：

```json
{"code":"OK","requestId":"9afa7237","data":{"scores":{"R":33,"I":33,"A":33,"S":33,"E":33,"C":33},"profile":{"directions":[{"name":"后端开发","reason":"I 维度 33 分，已具备 Java、SQL、Spring Boot 技能"},{"name":"前端开发","reason":"A 维度 33 分，档案中暂无该方向所需技能"},{"name":"产品经理","reason":"E 维度 33 分，档案中暂无该方向所需技能"},{"name":"人力资源","reason":"S 维度 33 分，档案中暂无该方向所需技能"}],"cities":[],"industries":[],"skillGaps":[{"skill":"Redis","reason":"后端开发方向要求该技能，简历中未体现"},{"skill":"JavaScript","reason":"前端开发方向要求该技能，简历中未体现"},{"skill":"HTML/CSS","reason":"前端开发方向要求该技能，简历中未体现"},{"skill":"Vue","reason":"前端开发方向要求该技能，简历中未体现"},{"skill":"React","reason":"前端开发方向要求该技能，简历中未体现"}]}}}
```

第 8 步（200）：

```json
{"code":"OK","requestId":"757596be","data":{"items":[{"jobId":"J001","title":"Java 后端开发实习生","reason":"命中技能：Java、SQL、Spring Boot","sourceUrl":"https://example.com/jobs/J001","isDemo":true,"linkStatus":"OK"},{"jobId":"J003","title":"数据分析实习生","reason":"命中技能：Python","sourceUrl":"https://example.com/jobs/J003","isDemo":true,"linkStatus":"INVALID","retryKeyword":"Python 数据分析 实习生"}]}}
```

第 9 步（404）：

```json
{"code":"JOB_LINK_INVALID","message":"该链接可能已失效，已为您按关键词重新检索","requestId":"f2c9ccbd","retryKeyword":"Python 数据分析 实习生","retryUrl":"https://www.zhipin.com/web/geek/job?query=Python+%E6%95%B0%E6%8D%AE%E5%88%86%E6%9E%90+%E5%AE%9E%E4%B9%A0%E7%94%9F"}
```

第 10 步（200）：

```json
{"code":"OK","requestId":"5cfe7e91","data":{"jobId":"J001","sourceUrl":"https://example.com/jobs/J001"}}
```

第 11 步（200）：

```json
{"code":"OK","requestId":"ae1d723d","data":{"items":[],"status":"PROFILE_SKILL_MISSING"}}
```

失败分支：

```json
{"code":"RESUME_FORMAT_UNSUPPORTED","message":"仅支持 PDF 与 Word 格式的简历","requestId":"911be194"}
{"code":"NO_VALID_FIELD","message":"未能从简历中识别出有效内容，请更换文件重试","requestId":"3c3ec7c9"}
{"code":"QUIZ_DUPLICATE_SUBMIT","message":"问卷已提交，请勿重复提交","requestId":"99b9576f"}
```

### 4.2 自动化回归

```bash
mvn test -Dtest=ResumeControllerTest,QuizControllerTest,ProfileControllerTest,JobRecommendationControllerTest
```

```
Tests run: 32, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

其中 `JobRecommendationControllerTest` 8 个用例，覆盖 AC-1、AC-2、AC-3、AC-5。

## 五、已知缺口与边界

| 项 | 现状 | 对演示的影响 |
|---|---|---|
| M7 面经 | 只建表（#151），实现未开 PR | 不演；被问到答「未开工」 |
| M4 投递、M5 模拟面试、M6 提醒 | 均不在本次验收链路 | 不演，不做口头承诺 |
| 前端业务页 | 只有脚手架 | 本脚本不依赖前端，全部 curl |
| M3 岗位数据 | 进程内常量 `JobCatalog`（J001/J002/J003），不读 `db/job` 表 | `db/seed.sql` 的 3 条 job 记录不参与本链路 |
| 外链失效判定 | 演示数据直接标注（J003），不做实时抓取 | 现场通过 J003 演示 404 |
| 解析模型 | Mock 解析器（`MockResumeParseModel`） | 上传任意 `%PDF` 文件都返回同一份解析结果 |
