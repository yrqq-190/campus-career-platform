# MVP1 架构设计（校级学生求职发展平台）

> 第 8 周交付物 · 主笔：陈雪 · 版本 v0.1（D1 初稿）
> 上游依据：spec/mvp1-scope.md、spec/module-01~08（8 份）
> 说明：第 1–3 章、第 6–8 章由陈雪完成；第 4 章契约由各模块主笔按骨架补齐。

## 1. 模块边界与职责

| 模块 | 职责 | 不负责 | 对应 spec | 主笔 |
|---|---|---|---|---|
| M1 简历上传与解析 | 上传校验（类型白名单、≤10MB）、文本抽取、大模型结构化解析、结果确认后入库 | 不做岗位匹配；不生成画像；不做版式还原 | module-01 | 贾小舒 |
| M2 霍兰德问卷与画像 | 30 题问卷、计分、六维画像生成与展示 | 不推荐岗位；不算匹配度 | module-02 | 贾小舒 |
| M3 岗位推荐与外链 | 按画像返回岗位列表、匹配度排序、外链跳转与失效标记 | 不登记投递；不抓取岗位正文入库（外链只读） | module-03 | 赵蔚 |
| M4 投递状态登记 | 登记投递、状态流转（已投递→已约面→已面试→已结束）、重复提交幂等 | 不发提醒；不生成面试日程；不判断该不该投 | module-04 | 赵蔚 |
| M5 文字模拟面试 | 生成面试问题、接收回答、四维评分与反馈、归档 | 不排真实面试；不发提醒；不做语音 | module-05 | 卢果 |
| M6 面试登记与多级提醒 | 登记面试（公司/岗位/开始时间/出发时间/地点）、生成 5 次提醒、改期失效、发送失败重试 | 不记录面试结果；不算匹配度 | module-06 | 卢果 |
| M7 面经外链 | 面经链接收录、分组展示、24 小时失效探测、点击 3 秒判失效 | 不抓正文；不做全文检索；不评分 | module-07 | 熊尚华 |
| M8 求职档案看板 | 聚合展示投递漏斗、面试日程、复盘统计，只读 | 不写业务表；不判断规则；不做业务编辑 | module-08 | 熊尚华 |

## 2. 架构全景（四层）

展示层（Vue 3 + Vite + TypeScript + Pinia + Element Plus）
  ↓ HTTP / JSON
API 层（Spring Boot 3.x Controller）
  ↓ 调用 Service
服务层（Service · 业务规则唯一归属地）
  ↓ 调用 Mapper
数据层（MyBatis-Plus + MySQL 8.0 · RDS 独立部署）

| 层 | 职责 | 关键组件 |
|---|---|---|
| 展示层 | UI 交互与数据展示，只消费 API 响应 | 简历上传页、问卷页、岗位推荐页、投递看板、模拟面试页、面试登记页、面经页、档案看板 |
| API 层 | 接收请求、参数校验（Bean Validation）、学号请求头识别学生身份（MVP1 无登录态）、统一响应体与错误码、限流 | 8 个 Controller，按 M1–M8 一一对应 |
| 服务层 | 核心业务规则：10MB 校验、画像计分、匹配排序、投递状态机与幂等、5 节点提醒计算、四维评分、看板聚合 | 8 个 Service；事务边界只在这一层 |
| 数据层 | 持久化与增删改查，RDS 独立隔离，不与业务代码混部 | 8 个 Mapper + 只读视图 v_dashboard |

**四条层间约束（不可违反）**

1. 展示层只消费 API 响应，不判断业务规则（如不在页面判断「是否超过投递上限」）
2. API 层不写业务规则，只做校验、鉴权、编排
3. 服务层不渲染页面、不拼接 UI 文案结构
4. 数据层不处理 UI、不做业务判断

**依赖方向**：展示层 → API 层 → 服务层 → 数据层，单向，禁止反向与循环；展示层禁止直连数据层。

## 3. 核心数据实体

| 实体 | 说明 | 关键约束 |
|---|---|---|
| student | 学生账号 | 学号唯一 |
| resume | 简历与解析结果 | 每个学生一份有效简历 |
| holland_profile | 霍兰德六维画像 | 与 student 一对一 |
| job | 岗位外链元数据 | 外链失效标记 |
| application | 投递记录 | 唯一约束 (student_id, job_id)，防重复投递 |
| interview | 面试登记 | 含开始时间与出发时间 |
| reminder | 提醒任务 | 唯一约束 (interview_id, node_type)，防重复触发 |
| interview_note | 面经外链 | 失效探测时间戳 |

> M8 档案看板不建业务表，读取只读视图 `v_dashboard`。

## 4. 接口契约

> 每个模块必须写全 5 要素：URL / 请求 / 成功响应 / 失败响应 / 错误码。
> 只写成功不写失败的一律打回。
> **通用约定（学号不存在）**：请求头携带的学号在 `student` 表查不到对应学生时，各模块统一返回 `404`，`code` 为 `"NOT_FOUND"`。理由有三：项目已有统一的 404 越权口径，不另开第二套；请求的目标资源（这个学生的数据）确实不存在；MVP1 无登录态，回 `401` 会让前端误判成登录过期而跳登录页。**不新增 `STUDENT_NOT_FOUND` 之类的业务码。**
> **通用约定（学生身份）**：所有端点用请求头 `X-Student-Id: <学号>` 标识当前学生，不使用 `Authorization` 与 JWT —— MVP1 无登录态（`spec/mvp1-scope.md`「账号注册登录 = 否，MVP2」），没有 token 可解析。请求头缺省或空白时回落到占位学号 `demo-student`（`StudentIdentity.resolve`），保证各模块数据隔离有落点，因此本节各失败表的 `401` 在 MVP1 不触发。MVP2 接入账号体系后，由鉴权过滤器把该请求头换成 token 里的真实学生标识，各 Controller 的调用位置不变。
### 4.1 M1 简历上传与解析（主笔：贾小舒）

> 依据 `spec/module-01-resume-parse.md`。M1 不调用 M2–M8 任何模块；只被 M2 读取「已确认」的档案。
> 错误码全部取自该 spec 的 AC-3 / AC-5 / AC-6 / AC-7 / AC-8 与「边界与异常」表，**不新增表中没有的码**。
> 分层归属：扩展名白名单、文件头比对、10MB 上限、文件可读性判定属**服务层**（第 2 章「服务层」已明确含 10MB 校验）；multipart 结构合法性属 **API 层参数校验**，不承载业务规则。

**端点总览**

| # | 方法 | URL | 用途 | 对应 spec |
|---|---|---|---|---|
| 1 | POST | `/api/v1/resumes` | 上传并解析，返回暂存区结果 | AC-1、AC-3、AC-4、AC-5～AC-8 |
| 2 | POST | `/api/v1/resumes/confirm` | 学生修改后确认入库 | AC-2、AC-9 |
| 3 | GET | `/api/v1/resumes/current` | 读取当前已确认档案 | AC-2、AC-9 |

#### 4.1.1 上传并解析

**URL**：`POST /api/v1/resumes`

**请求**

- Header：`X-Student-Id: <学号>`；`Content-Type: multipart/form-data`
- Body：`file` 单文件；扩展名 ∈ {`pdf`, `doc`, `docx`}；实际文件类型须与扩展名一致；大小 ≤ `MAX_RESUME_SIZE = 10MB`

**成功响应**：`201 Created`

```json
{
  "code": "OK",
  "requestId": "6b2f8c1e",
  "data": {
    "resumeId": "r_20261112_001",
    "status": "PENDING_CONFIRM",
    "parse": {
      "education":   [{ "school": "XX大学", "major": "软件工程", "degree": "本科", "startDate": "2022-09", "endDate": "2026-06" }],
      "skills":      ["Java", "SQL"],
      "projects":    [{ "name": "校园二手交易", "role": "后端", "description": "..." }],
      "internships": []
    }
  }
}
```

- 四类字段**恒存在**，简历中没有的类别返回空数组而非省略（AC-4）。
- 本次只写暂存区，正式档案不变，`status = PENDING_CONFIRM`（AC-1）；未确认内容其他模块不得读取（FR-6）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 415 | `RESUME_FORMAT_UNSUPPORTED` | 非 PDF / Word；或扩展名 .pdf 但实际是图片、压缩包 | 不落盘、不建档 | AC-5；边界行 1、2 |
| 415 | `RESUME_UNREADABLE` | Word 设了打开密码；或文件 0 字节、已损坏 | 不落盘、不建档 | AC-5；边界行 3、4 |
| 413 | `RESUME_TOO_LARGE` | 文件 > 10MB（恰好 10MB 放行） | 不落盘、不建档 | AC-3；边界行 5 |
| 504 | `PARSE_TIMEOUT` | 大模型 30 秒超时、重试 2 次后仍失败 | 不落盘，原档案不变 | AC-6；边界行 6 |
| 502 | `MODEL_OUTPUT_INVALID` | 模型输出非合法 JSON，或未过 JSON Schema 校验 | 不展示半成品，原档案不变 | AC-7；边界行 7 |
| 422 | `NO_VALID_FIELD` | 解析流程完成但四类字段全空 | 不生成空档案 | AC-8；边界行 8 |

统一失败响应体：

```json
{ "code": "RESUME_TOO_LARGE", "message": "单份简历不超过 10MB", "requestId": "6b2f8c1e" }
```

> 上表 6 个码即 M1 的全部业务错误码，与 spec「边界与异常」表逐行一一对应，无新增码。任务要求的 415 / 413 / 504 / 502 / 422 五个状态码均在本端点覆盖。
**文件类型判定**

判断简历是不是真的 PDF 或 Word，不看扩展名，看文件开头的固定字节。这串字节通常叫「文件头」，也叫「文件签名」（file signature），英文文档里有时写作 magic number，中文译为「魔数」。扩展名谁都能改，文件开头这几个字节改不了，所以类型判定以文件头为准。

| 格式 | 开头字节（十六进制） | 说明 |
|---|---|---|
| PDF | `25 50 44 46` | 四个字节正好是可见字符 `%PDF` |
| DOCX | `50 4B 03 04` | 以 `PK` 开头，因为 DOCX 本质是 zip 包 |
| DOC | `D0 CF 11 E0` | OLE2 复合文档，没有可见字符 |

DOCX 与普通 zip 包的开头字节相同，只看开头分不出来。因此 DOCX 还要求包内同时存在 `[Content_Types].xml` 与 `word/document.xml`，缺任一即视为伪装（例如把 `.xlsx` 改名成 `.docx`），按 `RESUME_FORMAT_UNSUPPORTED` 拒绝。

**判定顺序**

一次上传可能同时命中多个条件。这里按「是否需要读文件内容」排序，不必读内容的先判，读内容才能判的后判，取第一个命中的结果，保证同一个文件只返回一个错误码。

1. 文件为 0 字节，返回 415 `RESUME_UNREADABLE`。空文件没有任何可判定内容，先于其他条件。
2. 文件超过 10MB，返回 413 `RESUME_TOO_LARGE`。这一项不读文件内容即可判定。
3. 开头字节与扩展名不匹配，返回 415 `RESUME_FORMAT_UNSUPPORTED`。例如 `.pdf` 实为图片、压缩包或可执行文件，或 `.docx` 的包内没有 `word/document.xml`。此时尚未解析正文，不落盘、不建档。这里有一处例外：设了打开密码的 `.docx` 会被包成 OLE2 容器，开头字节与 `.doc` 相同，这类文件不按格式不支持拒绝，继续进入下一步。
4. 文件打不开，返回 415 `RESUME_UNREADABLE`。含已损坏与设了打开密码两种情况。

第 3 步与第 4 步的分界是「开头字节认不认得出」。认不出的文件不再尝试打开，直接按格式不支持处理，不落到不可读分支。文件头比对与大小校验同属**服务层业务校验**，API 层只做传输层防护。

**前端交互约束**

上传接口最坏情况下要等约 92 秒（30 秒超时，首次加 2 次重试共 3 次，两次重试间隔各 1 秒，30 × 3 + 1 × 2 = 92），与 NFR-1 给出的数字一致。这段等待必须有明确反馈，否则用户会以为页面卡死，反复点击或刷新。

等待期间前端必须做到三点。

1. 持续显示加载状态（loading）与阶段文案，随重试推进依次为「解析中」「重试 1」「重试 2」，不得出现无提示白屏。
2. 提交按钮在点击瞬间置灰（`disabled`），本次请求返回前保持禁用，避免连点重复触发上传与解析。幂等本身由服务端保证：暂存区按 `student_id` 覆盖，同一学生任意时刻只有一条暂存记录（5.1「幂等与无副作用」）。
3. 收到 504 `PARSE_TIMEOUT` 或 502 `MODEL_OUTPUT_INVALID` 时，展示可读提示与重试入口，重试仍调用 `POST /api/v1/resumes`，不新增端点，也不展示任何解析字段。

超时提示文案与 AC-6 一致，为「解析超时，请稍后重试」。前端判断走哪个分支依据统一失败响应体的 `code` 字段，该响应体已在本节定义，不新增字段。

#### 4.1.2 确认入库


**URL**：`POST /api/v1/resumes/confirm`

**请求**

```json
{
  "resumeId": "r_20261112_001",
  "education":   [ ... ],
  "skills":      ["Java", "Spring Boot"],
  "projects":    [ ... ],
  "internships": []
}
```

学生可在确认页逐项修改、删除或新增条目，以提交内容为准写入（AC-2）。

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "requestId": "9a71d0f2",
  "data": { "status": "CONFIRMED", "confirmedAt": "2026-11-12T15:00:00+08:00", "skillCount": 2 }
}
```

新内容整体替换旧档案，不保存、不展示、不比对历史版本（FR-7）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 422 | `NO_VALID_FIELD` | 学生把四类字段全部删空后提交 | 不写库、不生成空档案，原档案不变 | FR-5；AC-8；边界行 8 |

> 本端点不调用大模型，故不出现 504 / 502。入库失败时原档案保持上传前状态（AC-9）。

#### 4.1.3 读取当前档案

**URL**：`GET /api/v1/resumes/current`

**请求**：Header 带 `X-Student-Id`，无 body。

**成功响应**：`200 OK`

已建档返回四类字段与 `status = CONFIRMED`；未建档返回 `"data": null`。**空态不是错误**，不返回 404。

**失败响应**：MVP1 不返回 401（身份由 `X-Student-Id` 解析，缺省回落 `demo-student`），本端点无业务失败分支。

> **越界声明**：本节不定义画像生成（M2）、岗位匹配（M3）、面试与提醒（M6）接口。M1 不向下游推送数据，由 M2 主动读取已确认档案。

### 4.2 M2 霍兰德问卷与画像（主笔：贾小舒）

> 依据 `spec/module-02-holland-profile.md`。M2 读取 M1 已确认档案，不调用 M3–M8；被 M3、M5 读取画像。
> 业务错误码仅 3 个：`QUIZ_INCOMPLETE`、`QUIZ_DUPLICATE_SUBMIT`、`SCORE_NOT_TRACEABLE`；另有 `PROFILE_SKILL_MISSING`，它是 200 响应中的**降级标记，不是错误**（AC-5）。
> 分层归属：计分、追溯校验、画像合成全部在**服务层**（第 2 章已明确「画像计分属服务层」）；API 层只做参数与鉴权。

**端点总览**

| # | 方法 | URL | 用途 | 对应 spec |
|---|---|---|---|---|
| 1 | GET | `/api/v1/holland/questions` | 取 30 题与已存作答（续答） | AC-4、FR-1、FR-2 |
| 2 | PUT | `/api/v1/holland/answers` | 单题即时保存 | FR-2、AC-4 |
| 3 | POST | `/api/v1/holland/submissions` | 提交、计分、生成画像 | AC-1、AC-2、AC-5～AC-8 |
| 4 | GET | `/api/v1/holland/profile` | 读取当前画像 | AC-2、AC-3、AC-5 |
| 5 | POST | `/api/v1/holland/profile/regenerate` | 重新生成并整体替换 | AC-3 |
| 6 | POST | `/api/v1/holland/sessions` | 开始新一轮作答会话 | FR-7、AC-7 |
| 7 | PUT | `/api/v1/holland/profile/intent` | 保存意向城市与期望行业 | AC-2、FR-6 |

#### 4.2.1 获取题目与已保存作答

**URL**：`GET /api/v1/holland/questions`

**请求**：Header 带 `X-Student-Id`，无 body。

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "data": {
    "questions": [
      { "id": 1, "text": "...", "dimension": "R", "options": ["非常不符合", "不太符合", "比较符合", "非常符合"] }
    ],
    "answers": { "1": 2, "2": 4 },
    "answeredCount": 2,
    "submitted": false
  }
}
```

题目内容与顺序固定，不随机抽题（FR-1）；`answers` 回填已保存选项，支持中途退出后从断点续答（AC-4）。

本端点只读当前轮，**不创建会话**：刷新多少次都不会多出空会话。无会话时返回空作答与 `submitted: false`。重新作答（已提交过再答一遍）必须先调 4.2.6 开新一轮。

**失败响应**：MVP1 不返回 401（身份由 `X-Student-Id` 解析，缺省回落 `demo-student`），本端点无业务失败分支。

#### 4.2.2 单题即时保存

**URL**：`PUT /api/v1/holland/answers`

**请求**

```json
{ "questionId": 18, "option": 3 }
```

`questionId` ∈ 1–30，`option` ∈ 1–4。

**成功响应**：`200 OK`

```json
{ "code": "OK", "data": { "saved": true, "answeredCount": 17 } }
```

每次选择即时保存，无需显式「保存草稿」按钮（FR-2）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 说明 |
|---|---|---|---|---|
| 400 | —（无业务码） | `questionId` 不在 1–30，或 `option` 不在 1–4 | 不写库 | API 层 Bean Validation 统一返回，不新增业务错误码 |
| 409 | `QUIZ_DUPLICATE_SUBMIT` | 同一轮问卷已提交后再次修改作答 | 不覆盖已提交版本 | AC-7；重答须先开新一轮（4.2.6） |

#### 4.2.3 提交问卷并生成画像

**URL**：`POST /api/v1/holland/submissions`

**请求**：Header 带 `X-Student-Id`，无 body（以服务端已保存作答为准，避免前端重复上传答案造成不一致）。

**成功响应**：`201 Created`

```json
{
  "code": "OK",
  "requestId": "c31e77a0",
  "data": {
    "scores": { "R": 72, "I": 85, "A": 40, "S": 63, "E": 58, "C": 49 },
    "profile": {
      "directions": [{ "name": "后端开发", "reason": "I 维度 85，命中 Java/SQL 技能" }],
      "cities": ["杭州", "苏州"],
      "industries": ["互联网"],
      "skillGaps": [{ "skill": "分布式缓存", "reason": "目标方向要求 Redis" }]
    }
  }
}
```

- 六维分数 0–100，每个维度均可回溯到具体作答（AC-1、FR-4）。
- 画像四项齐全，方向 3–5 个且各带支撑理由，短板 ≤ 5 项（AC-2、FR-6）。
- 当正式档案缺技能字段时，`skillGaps` 返回 `{ "status": "PROFILE_SKILL_MISSING" }`，**不是空数组，也不报错**，兴趣维度、城市、行业照常返回（AC-5、FR-8）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 422 | `QUIZ_INCOMPLETE` | 30 题未全部作答 | 不生成任何画像数据，已答题目保留 | AC-6；边界行 1 |
| 409 | `QUIZ_DUPLICATE_SUBMIT` | 同一轮已成功提交后再次提交 | 画像仍为一份，不产生第二份 | AC-7；边界行 2；重答须先开新一轮（4.2.6） |
| 500 | `SCORE_NOT_TRACEABLE` | 某维度得分无法回溯到任何作答（**正常请求不可达**：trace 由题库维度映射生成，30 题全答时每维必然 5 条；该分支只拦损坏数据） | 本次画像不对外提供，不展示部分错误分数 | AC-8；边界行 6 |

422 的响应体需带未答题号：

```json
{ "code": "QUIZ_INCOMPLETE", "message": "还有 20 题未作答", "requestId": "c31e77a0", "missing": [11,12,"...",30] }
```

#### 4.2.4 读取当前画像

**URL**：`GET /api/v1/holland/profile`

**请求**：Header 带 `X-Student-Id`，无 body。

**成功响应**：`200 OK`

一张画像整体返回（AC-3 保证同一时刻只有一份）；`skillGaps` 可能为 `PROFILE_SKILL_MISSING` 标记（AC-5）。尚未生成画像时返回 `"data": null`，空态不报错。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 404 | `NOT_FOUND` | 请求头学号在 `student` 表查不到对应学生 | 不返回数据 | 第 4 章通用约定 |
| 401 | —（无业务码） | MVP1 不返回此码（无登录态，缺省回落到 `demo-student`）；MVP2 接入账号体系后由鉴权层返回 | 不返回数据 | 通用约定 |

> 「尚未生成画像」不是失败：仍返 `200 OK` + `"data": null`；`404` 只用于**学号本身在 `student` 表不存在**，两者不要混。请求头未带学号（空值）回落 `demo-student`，不返回 401。

#### 4.2.5 重新生成画像

**URL**：`POST /api/v1/holland/profile/regenerate`

**请求**：Header 带 `X-Student-Id`，无 body。用于简历更新并确认后重新生成（US-3）。

**成功响应**：`200 OK`

返回新画像，旧画像整体替换、不再存在，不提供新旧对比视图（AC-3、FR-7）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 422 | `QUIZ_INCOMPLETE` | 问卷尚未提交就请求生成画像 | 不生成画像 | AC-6；边界行 8 |
| 500 | `SCORE_NOT_TRACEABLE` | 某维度得分无法回溯到任何作答（正常请求不可达，成因见 4.2.3） | 本次画像不对外提供 | AC-8；边界行 6 |

#### 4.2.6 开始新一轮作答

**URL**：`POST /api/v1/holland/sessions`

**请求**：Header 带 `X-Student-Id`，无 body。仅在学生已提交过、想重新作答 30 题时使用（FR-7）。

**成功响应**：`201 Created`（新建轮次）或 `200 OK`（复用进行中的轮次）

```json
{
  "code": "OK",
  "data": {
    "sessionId": 2,
    "roundNo": 2,
    "status": "IN_PROGRESS",
    "questions": [
      { "id": 1, "text": "...", "dimension": "R", "options": ["非常不符合", "不太符合", "比较符合", "非常符合"] }
    ],
    "answers": {},
    "answeredCount": 0,
    "submitted": false
  }
}
```

`questions` 与 4.2.1 同构，前端拿到即可直接渲染，不必再调一次取题接口。

**三种起始情形**

| 最近一轮会话状态 | 行为 | 状态码 |
|---|---|---|
| 无任何会话 | 新建第 1 轮，`roundNo = 1` | 201 |
| `IN_PROGRESS` | 不新建，直接返回该轮 | 200 |
| `SUBMITTED` | 新建一轮，`roundNo = MAX(round_no) + 1` | 201 |

- 「进行中复用」是硬要求：连点两次开轮、刷新后再调一次，都不会多出第二条 `IN_PROGRESS` 会话。`holland_quiz_session` 上的 `uk_quiz_session_student_round (student_id, round_no)` 兜底，`round_no` 必须显式取 `MAX(round_no)+1`，不依赖列默认值 1。
- 首轮也可以不调本接口：`GET /questions` 只读不建会话，无会话时返回空作答与 `submitted: false`；首次 `PUT /answers` 才建立 `round_no = 1` 的会话，与上表第一行结果一致。
- 新会话作答为空，不继承上一轮已选选项；上一轮作答保留但只读，不对外展示、不做趋势分析（FR-7）。计分与回溯只在最近一轮已提交会话内进行，不跨轮次累计（FR-7）。
- 开轮不动画像：本轮提交前，`GET /api/v1/holland/profile` 仍返回上一轮生成的画像，同一时刻仍只有一份（AC-3）。

**失败响应**：MVP1 不返回 401（身份由 `X-Student-Id` 解析，缺省回落 `demo-student`），本端点无业务失败分支 —— 三种起始情形都有确定结果，不新增业务错误码。

#### 4.2.7 保存求职意向

**URL**：`PUT /api/v1/holland/profile/intent`

**请求**：Header 带 `X-Student-Id`；body 为意向城市与期望行业，两个字段都可缺省。

```json
{ "cities": ["杭州", "苏州"], "industries": ["互联网"] }
```

**成功响应**：`200 OK`。`data` 回显存下来的值，顺序、重复项、首尾空白均原样保留。

```json
{
  "code": "OK",
  "requestId": "b1f0c3d2-...",
  "data": {
    "cities": ["杭州", "苏州"],
    "industries": ["互联网"]
  }
}
```

**为什么有第 7 个端点**：4.2.1～4.2.6 六个端点只围绕作答与画像读取，没有任何写入意向的路径。AC-2 的 Given 写着「意向城市填了杭州、苏州，期望行业填了互联网」，而画像的 `cities` / `industries` 直接把意向原样带出（4.2.3、4.2.4），没有写入路径时这两个字段在真实链路恒为空数组，AC-2 无法成立。

**三条口径**

| 情形 | 行为 | 状态码 |
|---|---|---|
| 正常写入 | 整体覆盖该学生上一次填写的值，不做增量合并 | 200 |
| 字段缺省或 body 为空 | 对应字段按空数组存，不报错（边界行「意向城市或期望行业未填写」） | 200 |
| 写入后 | 不触发重算，已生成画像保持原样；下次提交（4.2.3）或重新生成（4.2.5）才读到新值 | 200 |

- **不做归一化**：不去重、不排序、不裁空白，学生填什么就存什么（FR-6「原样保留」）。
- **不设数量上限**：spec 未规定个数上限，自造一个 422 分支等于给 M2 加第 4 个业务码，与「能不加新码就不加」冲突。
- **学号不存在**：`404 / NOT_FOUND`，与 4.2.4 走同一条通用约定，不新增业务码。
- **写入与合成解耦**：一次 PUT 不隐式改写已生成的画像，避免「只想改城市，结果画像被悄悄重算」。
- **MVP1 不落库**：意向只有内存实现（`InMemoryStudentIntentRepository`），重启回到「未填写」；意向表与画像、作答三处落库一并留到 MVP2（Issue #142），本端点不引入新表。
- **将来落库的前置条件**：`holland_profile.expected_industry` 现为 `VARCHAR(128)`（补丁 P1-06 / Issue #175），与「意向以数组写入」冲突——多行业会被静默截断。把意向落库前必须先改为 `JSON`，否则本端点会成为 P1-06 的隐藏依赖：端点按数组收、库里存不下。

> **越界声明**：M2 不返回岗位卡片、匹配度与推荐排序（属 M3），不生成面试问题与评分（属 M5）。画像以固定字段结构对外提供，其他模块按字段名取值，不依赖自然语言描述做二次解析（FR-5）。

### 4.3 M3 岗位推荐与外链（主笔：赵蔚）

> 依据 `spec/module-03-job-match.md`。M3 读取 M2 已生成的画像，不调用 M4、M5；不抓取岗位正文入库，仅做外链跳转与失效标记。
> 业务错误码仅 1 个：`JOB_LINK_INVALID`（404）；`PROFILE_SKILL_MISSING` 为 200 降级标记，不是错误码。
> 分层归属：画像读取与推荐排序在**服务层**；API 层只做参数校验与鉴权。

**端点总览**

| # | 方法 | URL | 用途 | 对应 spec |
|---|---|---|---|---|
| 1 | GET | `/api/v1/jobs/recommendations` | 获取岗位推荐列表 | AC-1、AC-2、AC-4、AC-5 |
| 2 | GET | `/api/v1/jobs/{jobId}/link` | 点击卡片时取跳转地址并校验外链 | AC-3、FR-3 |

#### 4.3.1 获取岗位推荐列表

**URL**: `GET /api/v1/jobs/recommendations`

**请求**: Header 带 `X-Student-Id`，无 body。

**成功响应**: `200 OK`

```json
{
  "code": "OK",
  "requestId": "c6d4e3f2",
  "data": {
    "items": [
      {
        "jobId": "J001",
        "title": "Java 后端开发实习生",
        "reason": "命中技能：Java、SQL",
        "sourceUrl": "https://example.com/jobs/J001",
        "isDemo": true,
        "linkStatus": "OK"
      },
      {
        "jobId": "J003",
        "title": "数据分析实习生",
        "reason": "命中技能：Python",
        "sourceUrl": "https://example.com/jobs/J003",
        "isDemo": true,
        "linkStatus": "INVALID",
        "retryKeyword": "Python 数据分析 实习生"
      }
    ]
  }
}
```

`data` 是一个对象而不是裸数组，因为要同时承载列表与降级标记（AC-2 的 `PROFILE_SKILL_MISSING` 在裸数组里没有落点）。字段口径：

| 字段 | 类型 | 说明 |
|---|---|---|
| `items` | 数组 | 岗位卡片列表，可为空数组，不会是 `null` |
| `items[].jobId` | string | 岗位标识，目录内唯一 |
| `items[].title` | string | 岗位名称，卡片标题 |
| `items[].reason` | string | 推荐理由，固定格式「命中技能：A、B」，至少一项（AC-1） |
| `items[].sourceUrl` | string | 外部招聘链接，本地不存点开的岗位正文（FR-3、FR-4） |
| `items[].isDemo` | boolean | 演示数据标识，为 `true` 时卡片必须渲染「演示数据」（AC-4） |
| `items[].linkStatus` | string | `OK` 或 `INVALID`，`INVALID` 时卡片标「失效来源」（AC-3） |
| `items[].retryKeyword` | string | 仅 `linkStatus = INVALID` 时出现，供「按关键词重新检索」；可达时不输出该字段 |
| `status` | string | 降级标记，正常时不出现；当前唯一取值 `PROFILE_SKILL_MISSING`（AC-2）。与 4.2.3 里 `skillGaps` 的写法同构，全项目只有这一种降级写法 |

**排序**：按命中技能数降序，同数量按 `jobId` 升序，保证同一份输入的结果稳定可复现。

**空态三分**（`items` 为空或降级时 `code` 仍为 `OK`、HTTP 仍为 200，都不是错误）

| 情形 | `items` | `status` | 前端表现 | 出处 |
|---|---|---|---|---|
| 画像无技能标签，或还没有已确认档案 | `[]` | `PROFILE_SKILL_MISSING` | 空态【暂无匹配岗位，请完善技能标签】 | AC-2 |
| 有技能标签但没有岗位命中 | `[]` | 字段不出现 | 空态【暂无匹配岗位】 | AC-5 |
| 有命中 | 非空 | 字段不出现 | 正常渲染卡片 | AC-1 |

> `data.status` 只管整份响应的降级，与 `items[].linkStatus`（单张卡片的外链状态）是两件事，不要混。

> 「还没有已确认档案」与「档案无技能标签」对用户而言下一步都是去完善简历，所以共用同一个标记，不另开错误码。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 404 | `NOT_FOUND` | 请求头学号在 `student` 表查不到对应学生 | 不返回数据 | 第 4 章通用约定 |
| 401 | —（无业务码） | MVP1 不返回此码（无登录态，缺省回落到 `demo-student`）；MVP2 接入账号体系后由鉴权层返回 | 不返回数据 | 通用约定 |
> 列表接口**不返回** `JOB_LINK_INVALID`：单个岗位外链失效只把该卡片的 `linkStatus` 置 `INVALID`，不拖垮整份列表。真正跳转前的校验在 4.3.2。

#### 4.3.2 点击岗位外链

**URL**：`GET /api/v1/jobs/{jobId}/link`

**请求**：Header 带 `X-Student-Id`，无 body。前端在点击卡片时调用，拿到 `sourceUrl` 后再打开新窗口。

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "requestId": "d7e5f4a3",
  "data": {
    "jobId": "J001",
    "sourceUrl": "https://example.com/jobs/J001"
  }
}
```

只回传跳转所需的 `jobId` 与 `sourceUrl`，不返回岗位正文（FR-3），本地也不落岗位详情（FR-4）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 401 | —（无业务码） | MVP1 不返回此码（无登录态，缺省回落到 `demo-student`）；MVP2 接入账号体系后由鉴权层返回 | 不跳转 | 通用约定 |
| 404 | `JOB_LINK_INVALID` | 外链已失效，或 `jobId` 在岗位目录中不存在 | 不跳转、不写库 | AC-3；边界表「外链失效」 |

失败响应**不带 `data`**，重检信息放在顶层（与 4.2.3 `QUIZ_INCOMPLETE` 的 `missing` 同理）：

```json
{
  "code": "JOB_LINK_INVALID",
  "message": "该链接可能已失效，已为您按关键词重新检索",
  "requestId": "d7e5f4a3",
  "retryKeyword": "Python 数据分析 实习生",
  "retryUrl": "https://www.zhipin.com/web/geek/job?query=Python%20%E6%95%B0%E6%8D%AE..."
}
```

- `retryKeyword` 取岗位目录里该岗位预置的检索词；`retryUrl` 是该词做 URL 编码后的检索链接。
- 岗位不存在与链接失效共用同一个码：两者都拿不到可跳转地址，且「岗位是否存在」不对学生暴露（沿用 404 越权口径）。
- 列表里的 `linkStatus` 是生成列表时的快照，点击时以本端点返回为准。

> **越界声明**：M3 不负责投递状态登记（属 M4），不负责抓取外链正文和全文检索（仅做跳转）。
> 
### 4.4 M4 投递状态登记（主笔：赵蔚）

> 依据 `spec/module-04-application-log.md`。M4 独立维护投递记录，不调用 M3、M5；状态机流转与幂等校验都在服务层。
> 业务错误码仅 2 个：`ALREADY_APPLIED`、`INVALID_STATUS_TRANSITION`，且不可合并共用。
> 分层归属：状态流转校验、幂等判断在**服务层**；API 层只做参数校验与鉴权。

**端点总览**

| # | 方法 | URL | 用途 | 对应 spec |
|---|---|---|---|---|
| 1 | POST | `/api/v1/applications` | 登记投递状态 | AC-1、AC-3、AC-4 |
| 2 | GET | `/api/v1/applications` | 查询投递记录列表 | AC-2、AC-5 |

#### 4.4.1 登记投递状态

**URL**: `POST /api/v1/applications`

**请求**

```json
{
  "jobId": "J001",
  "status": "已投递"
}
**成功响应**: `201 Created`
{
  "code": "OK",
  "data": {
    "applicationId": "A001",
    "jobId": "J001",
    "status": "已投递",
    "createdAt": "2026-11-12T10:00:00"
  }
}
```

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 400 | -（无业务码） | `jobId` 缺失或状态值非法 | 不写库 | API 层 Bean Validation |
| 409 | `ALREADY_APPLIED` | 同一学生同一岗位重复登记（唯一约束冲突） | 拦截，不产生新记录 | AC-2 |
| 409 | `INVALID_STATUS_TRANSITION` | 非法状态流转 | 拦截，原记录状态不变 | AC-3 |

#### 4.4.2 查询投递记录列表

**URL**: `GET /api/v1/applications`

**请求**: Header 带 `X-Student-Id`，无 body。

**成功响应**: `200 OK`

```json
{
  "code": "OK",
  "data": [
    {
      "applicationId": "A001",
      "jobId": "J001",
      "title": "前端开发实习生",
      "status": "已投递",
      "updatedAt": "2026-11-12T10:00:00"
    }
  ]
}
```

若无投递记录，data 返回空数组 []，不报错（AC-5）。

若无投递记录，`data` 返回空数组 `[]`，不报错（AC-5）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 400 | -（无业务码） | `jobId` 缺失或状态值非法 | 不写库 | API 层 Bean Validation |
| 409 | `ALREADY_APPLIED` | 同一学生同一岗位重复登记 | 拦截，不产生新记录 | AC-2 |
| 409 | `INVALID_STATUS_TRANSITION` | 非法状态流转 | 拦截，原记录状态不变 | AC-3 |

> **越界声明**：M4 不负责判断该不该投、不生成面试日程（属 M6）、不发送提醒。

### 4.5 M5 文字模拟面试（主笔：卢果）

> 依据 `spec/module-05-mock-interview.md`。错误码全部取自该 spec 的 AC-4 / AC-5 / AC-6 与「边界与异常」表，**不新增表中没有的码**。
> 分层归属：接口超时、四维评分缺项判定、归档写入，均属**服务层**；JD 空值校验、路径参数格式属 **API 层参数校验**，不承载业务规则。
> **错误码补充说明**：由于本模块严格遵守白名单（spec 边界表仅定义 `JD_REQUIRED`），下文失败响应表中的 `404`、`409`、`500`、`504` 均**无专属业务码**，属于**通用状态机与参数校验约束**。前端请通过 HTTP 状态码结合具体的 `触发条件` 提示语来区分。
> **无业务码时 `code` 回什么**：统一回该 HTTP 状态名（`404` → `"NOT_FOUND"`、`409` → `"CONFLICT"`），**不往 `ErrorCode` 白名单里加码**。前端仍以 HTTP 状态码分支，`code` 只用于日志与测试断言。已实现的行在下表中直接写出实际取值，尚未实现的行仍记 `-`。

**端点总览**

| # | 方法 | URL | 用途 | 对应 spec |
|---|---|---|---|---|
| 1 | POST | `/api/v1/mock-interviews` | 开始面试，生成题目 | AC-1、AC-4 |
| 2 | POST | `/api/v1/mock-interviews/{sessionId}/answers` | 提交单题作答并评分 | AC-2、AC-5 |
| 3 | POST | `/api/v1/mock-interviews/{sessionId}/report` | 生成并归档最终报告 | AC-3、AC-6 |

#### 4.5.1 开始面试

**URL**：`POST /api/v1/mock-interviews`

**请求**

- Header：`X-Student-Id: <学号>`
- Body：

```json
{
  "jobId": "j_20261112_007",
  "jdText": "负责后端服务开发，熟悉 Java / Spring Boot / MySQL ..."
}
```

- `jobId` 与 `jdText` 二选一：传 `jobId` 时优先读 M4 的投递记录；不传或 M4 无记录时，必须传 `jdText`（≥50 字）走降级路径（FR-1）。

**成功响应**：`201 Created`

```json
{
  "code": "OK",
  "requestId": "a4b2c1d0",
  "data": {
    "sessionId": "mi_20261112_001",
    "status": "IN_PROGRESS",
    "totalQuestions": 5,
    "currentQuestion": {
      "questionId": 1,
      "content": "请描述一次你解决线上故障的经历。",
      "dimension": "项目经验"
    }
  }
}
```

- 题目从预置题库按岗位类型抽取，固定 5-8 道（FR-3）。
- `dimension` 必须从 `专业知识 / 逻辑表达 / 项目经验 / 岗位匹配度` 四维中取一（FR-5）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 400 | `JD_REQUIRED` | `jobId` 未传且 `jdText` 为空或不足 50 字 | 不创建会话 | AC-4；边界表「JD 为空」 |
| 504 | - | 抽题接口请求超时（10 秒）且重试 1 次仍失败 | 不创建会话 | 边界表「接口超时与重试」 |

#### 4.5.2 提交单题作答并评分

**URL**：`POST /api/v1/mock-interviews/{sessionId}/answers`

**请求**

- Header：`X-Student-Id: <学号>`
- Body：

```json
{
  "questionId": 3,
  "answerText": "当时我们线上订单服务出现超时，我通过日志定位到 ..."
}
```

- `sessionId` 必须属于当前登录学生，且会话状态为 `IN_PROGRESS`。
- `answerText` 不能为空字符串；系统按关键词命中规则评分，不调大模型（FR-5、Non-Goals）。

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "requestId": "b5c3d2e1",
  "data": {
    "questionId": 3,
    "score": 72,
    "scoreStatus": "COMPLETE",
    "feedback": "命中关键词：日志定位、订单服务、超时恢复。",
    "hasNextQuestion": true,
    "nextQuestion": {
      "questionId": 4,
      "content": "如果让你重新设计这套方案，你会怎么做？",
      "dimension": "逻辑表达"
    }
  }
}
```

- `score` 为 0–100 整数；`scoreStatus` 取 `COMPLETE` 或 `PARTIAL`。以下两种情况标 `PARTIAL`：某维度关键词完全未命中（对应 AC-5 / 边界表「评分维度缺项」，此时 `score` 为 0）；作答有命中但篇幅过短未达建议篇幅（对应边界表「回答极短/敷衍」，此时 `score` 按公式得低分，不判 0）。
- `hasNextQuestion = false` 时，`nextQuestion` 为 `null`，前端可引导用户调用 4.5.3 生成报告。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 404 | `NOT_FOUND` | `sessionId` 不存在或不属于当前学生 | 不评分、不写库 | 通用鉴权约束（不暴露存在性） |
| 409 | `CONFLICT` | 会话已归档或已取消，仍尝试提交作答 | 不评分 | 通用鉴权约束（不暴露存在性） |
| 504 | - | 评分接口请求超时（10 秒）且重试 1 次仍失败 | 作答草稿保留在前端 `localStorage` | 边界表「接口超时与重试」 |

#### 4.5.3 生成并归档最终报告

**URL**：`POST /api/v1/mock-interviews/{sessionId}/report`

**请求**

- Header：`X-Student-Id: <学号>`
- Body：无。以服务端已保存的全部作答记录为准，不重复上传答案。

**成功响应**：`201 Created`

```json
{
  "code": "OK",
  "requestId": "c6d4e3f2",
  "data": {
    "sessionId": "mi_20261112_001",
    "status": "ARCHIVED",
    "totalScore": 68,
    "dimensionScores": {
      "专业知识": 75,
      "逻辑表达": 62,
      "项目经验": 70,
      "岗位匹配度": 65
    },
    "summary": "逻辑表达维度偏弱，建议用 STAR 结构组织回答。",
    "archivedAt": "2026-11-12T17:30:00+08:00"
  }
}
```

- 报告写入 `mock_interviews` 归档记录后，M8 档案看板才可读取（M5 只归档，M8 只读，依赖方向不反向）。
- 四维分数中任一维度缺项时，该维度记为 0 并在 `summary` 中标注「该维度能力有待提升」（AC-5 / 边界表「评分维度缺项」）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 409 | - | 仍有未作答题目的会话直接请求归档 | 不写归档，返回未答题目列表 | 通用鉴权约束（不暴露存在性） |
| 500 | - | 报告同步至 M8 看板时发生异常 | 不产生归档，前端提示“报告归档失败” | 边界表「报告归档失败」 |
| 504 | - | 归档接口请求超时（10 秒）且重试 1 次仍失败 | 不写归档，会话保持 `IN_PROGRESS` | 边界表「接口超时与重试」 |

> **越界声明**：本节不定义岗位匹配（M3）、投递登记（M4）、面试日程提醒（M6）及看板展示（M8）接口。
---

### 4.6 M6 面试登记与多级提醒（主笔：卢果）

> 依据 `spec/module-06-interview-reminder.md`。错误码全部取自该 spec 的 AC-5 / AC-6 / AC-7 / AC-8 / AC-9 与「边界与异常」表，**不新增表中没有的码**。
> 分层归属：5 节点计算、改期重算、发送失败重试，均属**服务层**；日期格式、字段必填属 **API 层参数校验**。
> **错误码补充说明**：由于本模块严格遵守白名单（spec 边界表仅定义 `REMINDER_SEND_FAILED`），下文失败响应表中的 `400`、`404`、`409` 均**无专属业务码**，属于**通用状态机与参数校验约束**。前端请通过 HTTP 状态码结合具体的 `触发条件` 提示语来区分。

**端点总览**

| # | 方法 | URL | 用途 | 对应 spec |
|---|---|---|---|---|
| 1 | POST | `/api/v1/interviews` | 登记面试，生成 5 次提醒 | AC-1、AC-2、AC-8 |
| 2 | PATCH | `/api/v1/interviews/{interviewId}` | 改期或取消，旧提醒失效并重算 | AC-5、AC-9 |
| 3 | GET | `/api/v1/interviews/{interviewId}/reminders` | 查询该面试的提醒任务状态 | AC-2、AC-6、AC-7 |
| 4 | GET | `/api/v1/interviews/{interviewId}/calendar` | 导出 `.ics` 日历文件 | AC-4 |

#### 4.6.1 登记面试

**URL**：`POST /api/v1/interviews`

**请求**

- Header：`X-Student-Id: <学号>`
- Body：

```json
{
  "company": "某科技有限公司",
  "position": "后端开发实习生",
  "startTime": "2026-11-20T14:00:00+08:00",
  "departureTime": "2026-11-20T12:30:00+08:00",
  "location": "杭州市余杭区某大厦",
  "format": "OFFLINE"
}
```

- `departureTime` 可为空；为空时前 2 小时提醒按 `startTime` 倒推，并在响应中标记 `baselineFallback = true`（AC-8 / 边界表「基准缺失」）。
- `format` 取 `ONLINE / OFFLINE`；`ONLINE` 时 `location` 填会议链接，`OFFLINE` 时填详细地址（边界表「未填面试地点」）。

**成功响应**：`201 Created`

```json
{
  "code": "OK",
  "requestId": "d7e5f4a3",
  "data": {
    "interviewId": "itv_20261112_001",
    "status": "SCHEDULED",
    "reminders": [
      { "nodeType": "D3", "triggerAt": "2026-11-17T14:00:00+08:00" },
      { "nodeType": "D1", "triggerAt": "2026-11-19T14:00:00+08:00" },
      { "nodeType": "H2_DEPARTURE", "triggerAt": "2026-11-20T10:30:00+08:00" },
      { "nodeType": "M30", "triggerAt": "2026-11-20T13:30:00+08:00" },
      { "nodeType": "POST_REVIEW", "triggerAt": "2026-11-20T16:00:00+08:00" }
    ],
    "baselineFallback": false
  }
}
```

- 提醒任务由 `@Scheduled` 扫描生成，登记时不立即推送（FR-2）。
- 5 条提醒写入 `reminder` 表，唯一约束 `(interview_id, node_type)` 防重复触发（第 3 章核心实体）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 400 | - | `startTime` 早于当前时间 | 不写库，不生成提醒 | 边界表「时间冲突」 |
| 400 | - | `ONLINE` 未填会议链接，或 `OFFLINE` 未填详细地址 | 不写库 | 边界表「未填面试地点」 |

#### 4.6.2 改期或取消

**URL**：`PATCH /api/v1/interviews/{interviewId}`

**请求**

- Header：`X-Student-Id: <学号>`
- Body（改期）：

```json
{
  "startTime": "2026-11-21T10:00:00+08:00",
  "departureTime": "2026-11-21T08:30:00+08:00"
}
```

- Body（取消）：

```json
{
  "status": "CANCELLED"
}
```

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "requestId": "e8f6a5b4",
  "data": {
    "interviewId": "itv_20261112_001",
    "status": "RESCHEDULED",
    "oldRemindersInvalidated": true,
    "newReminders": [
      { "nodeType": "H2_DEPARTURE", "triggerAt": "2026-11-21T06:30:00+08:00" },
      { "nodeType": "M30", "triggerAt": "2026-11-21T09:30:00+08:00" },
      { "nodeType": "POST_REVIEW", "triggerAt": "2026-11-21T12:00:00+08:00" }
    ],
    "skippedExpiredNodes": ["D3", "D1"]
  }
}
```

- 改期时旧 5 条提醒全部置为失效（`oldRemindersInvalidated = true`），按新时间重新计算并生成未过期节点（AC-9 / 边界表「改期或取消后旧提醒失效与重建」）。
- 取消时 `status = CANCELLED`，旧提醒全部失效，后续 `@Scheduled` 扫描直接跳过（AC-5）。
- **落库动作**：改期/取消按 `(interview_id, node_type)` UPDATE 覆盖同一行，已过期节点置 `CANCELLED`，不删除不重插（陈雪 2026-12-18 D-4 裁定；迁移口径见 `docs/architecture/T13-数据库增量变更清单-赵蔚.md` §三 D-4 与 `docs/architecture/mvp2-migration-plan.md` §1.8）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 404 | - | `interviewId` 不存在或不属于当前学生 | 不修改任何数据 | 通用鉴权约束（不暴露存在性） |
| 400 | - | 改期后的 `startTime` 早于当前时间 | 旧提醒保持不变，不重算 | 边界表「时间冲突」 |
| 409 | - | 对已取消的面试再次执行 PATCH | 不修改状态 | 通用鉴权约束（不暴露存在性） |
| 409 | - | 改期成功后，调度器仍尝试触发旧时间的任务 | 强制拦截，丢弃推送，确保“改期后旧提醒失效” | 通用鉴权约束（不暴露存在性） |

#### 4.6.3 查询提醒任务状态

**URL**：`GET /api/v1/interviews/{interviewId}/reminders`

**请求**

- Header：`X-Student-Id: <学号>`
- Body：无。

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "requestId": "f9a7b6c5",
  "data": {
    "interviewId": "itv_20261112_001",
    "reminders": [
      {
        "reminderId": "rmd_20261112_001",
        "nodeType": "D3",
        "triggerAt": "2026-11-17T14:00:00+08:00",
        "sendStatus": "SENT",
        "channel": ["IN_APP", "EMAIL"]
      },
      {
        "reminderId": "rmd_20261112_003",
        "nodeType": "H2_DEPARTURE",
        "triggerAt": "2026-11-20T10:30:00+08:00",
        "sendStatus": "FAILED",
        "retryCount": 3,
        "lastError": "REMINDER_SEND_FAILED",
        "channel": ["IN_APP", "EMAIL"]
      }
    ]
  }
}
```

- `reminderId`：提醒任务的唯一标识。前端后续若需发起“手动忽略某条提醒”或“单独重试”操作，必须依赖此主键。
- `sendStatus` 取 `PENDING / SENT / FAILED`；`FAILED` 时带 `retryCount` 和 `lastError`（AC-6）。
- 同一 `(interview_id, node_type)` 只存在一条记录，`@Scheduled` 通过唯一约束拦截重复触发（AC-7 / 边界表「重复触发」）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 404 | - | `interviewId` 不存在或不属于当前学生 | 不返回任何提醒数据 | 通用鉴权约束（不暴露存在性） |
| 409 | - | 调度器扫描周期重叠，尝试对已发送的节点发起重复推送 | 执行幂等拦截，不产生重复推送 | 通用鉴权约束（不暴露存在性） |

#### 4.6.4 导出 `.ics` 日历文件

**URL**：`GET /api/v1/interviews/{interviewId}/calendar`

**请求**

- Header：`X-Student-Id: <学号>`
- Body：无。

**成功响应**：`200 OK`

`Content-Type: text/calendar; charset=utf-8`，Body 为 `.ics` 文件流：

```text
BEGIN:VCALENDAR
VERSION:2.0
PRODID:-//Campus Career//Interview Calendar//CN
BEGIN:VEVENT
UID:itv_20261112_001@campus-career
DTSTART:20261120T060000Z
DTEND:20261120T070000Z
SUMMARY:面试 - 某科技有限公司 后端开发实习生
LOCATION:杭州市余杭区某大厦
END:VEVENT
END:VCALENDAR
```

- `.ics` 仅做导出，不参与站内提醒（FR-4 / Non-Goals）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 404 | - | `interviewId` 不存在或不属于当前学生 | 不生成文件 | 通用鉴权约束（不暴露存在性） |
| 409 | - | 面试已取消 | 不生成文件 | 通用鉴权约束（不暴露存在性） |

> **越界声明**：本节不定义投递状态流转（M4）、模拟面试（M5）、面经收录（M7）及看板聚合（M8）接口。

### 4.7 M7 面经外链（主笔：熊尚华）

> 依据 `spec/module-07-interview-notes.md`。M7 只读 M2 画像方向用于排序，不调用 M1、M3–M6、M8，也不被其他模块依赖（辅助查询环节）。
> 错误码说明：M7 spec 未定义大写业务错误码。外链失效、无匹配、画像缺失均为 200 空态或降级标记，**不是错误**；请求类拒绝由 API / 服务层校验返回，不新增 spec 之外的业务码（处理方式同 4.2.2）。
> 分层归属：列表首屏 / 筛选 / 分页 ≤1 秒由 **API 层**响应时效保证（NFR-1）；24 小时探测、点击 3 秒判定、不抓正文合规在 **服务层**；API 层只做参数校验与鉴权，不写业务规则。

**SSRF 防护（服务端对所有外链发起请求前的统一校验，服务层执行）**

- 协议白名单：仅允许 `http` / `https`；拒绝 `file`、`ftp`、`gopher`、`dict` 等非网页协议及无协议输入。
- 目标地址校验：先解析域名得到 IP，对全部解析结果逐一校验，拒绝指向以下地址的目标：
  - 环回地址 `127.0.0.0/8`、`::1`
  - 私有网段 `10.0.0.0/8`、`172.16.0.0/12`、`192.168.0.0/16`
  - 链路本地 `169.254.0.0/16`（含云元数据端点 `169.254.169.254`）、`fe80::/10`
  - 未指定 / 保留 / 多播地址 `0.0.0.0`、`224.0.0.0/4`、`240.0.0.0/4` 及对应 IPv6 保留地址
- 重定向限制：最多跟随 1 次重定向；每个跳转目标（含 Location 解析出的 IP）重新执行上述协议与地址校验，任一不通过即拒绝，不再继续跟随。
- 连接约束：连接与总超时 ≤3 秒（与 NFR-3 一致）；服务层对解析后通过校验的 IP 直接建立连接，避免解析与连接之间的地址被替换（DNS rebinding）。
- 命中任一规则即拒绝发起请求，返回 400（无业务码），不写库、不产生探测记录。

**端点总览**

| # | 方法 | URL | 用途 | 对应 spec |
|---|---|---|---|---|
| 1 | GET | `/api/v1/interview-notes` | 面经列表筛选、分页、分组展示 | AC-1、AC-3、AC-5；NFR-1、NFR-2 |
| 2 | POST | `/api/v1/interview-notes` | 收录面经外链 | AC-1；边界行 3；NFR-4 |
| 3 | GET | `/api/v1/interview-notes/{noteId}/reachability` | 点击实时校验（3 秒判失效） | AC-4；NFR-3 |

#### 4.7.1 面经列表

**URL**：`GET /api/v1/interview-notes`

**请求**

- Header：`X-Student-Id: <学号>`
- Query：`position`、`direction`、`source`（筛选条件，均可空）；`page`（默认 1）、`pageSize`（默认 10，最大 100）

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "requestId": "a1b2c3d4",
  "data": {
    "personalizationApplied": true,
    "page": 1,
    "pageSize": 10,
    "total": 2,
    "items": [
      {
        "noteId": "n_001",
        "url": "https://example.com/interview/123",
        "source": "某公开招聘社区",
        "position": "后端开发",
        "direction": "Java",
        "linkStatus": "OK",
        "lastProbedAt": "2026-11-12T08:00:00+08:00",
        "nextProbeAt": "2026-11-13T08:00:00+08:00",
        "isDemo": false
      },
      {
        "noteId": "n_002",
        "url": "https://example.com/interview/456",
        "source": "某技术论坛",
        "position": "后端开发",
        "direction": "Java",
        "linkStatus": "INVALID",
        "lastProbedAt": "2026-11-12T08:00:00+08:00",
        "nextProbeAt": "2026-11-13T08:00:00+08:00",
        "isDemo": true
      }
    ]
  }
}
```

- 每条仅含外链与来源、检索条件，**不含正文**（FR-2）。
- `linkStatus = INVALID` 表示 24 小时探测失效，记录置灰、不可点击，并带「来源已失效」标记（NFR-2）；该状态在 200 内返回，不是错误。
- `isDemo = true` 为演示数据标识，不与真实数据混用（AC-5）。
- 筛选无匹配时 `items = []`，空态不是错误（AC-3）；画像方向缺失时 `personalizationApplied = false`，不做个性化排序、返回默认列表，仍支持手动筛选（AC-3）。


**库内状态与对外 `linkStatus` 的分层映射（T1 schema 口径）**

`interview_note.status` 为库内状态，`linkStatus` 为对外枚举，字面不同、语义一一对应；映射只在 VO 层做一次，库内枚举不随对外口径改动。

| 库内 `status` | 对外 `linkStatus` | 含义 |
|---|---|---|
| VALID | OK | 最近一次探测可达 |
| UNVERIFIED | PENDING | 入库后尚未完成首次探测 |
| INVALID | INVALID | 探测失效，置灰不可点 |

`is_demo = 1` 的记录对外 `isDemo = true`，列表展示「演示数据」标识（AC-5）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 400 | —（无业务码） | `pageSize > 100`、分页参数非法，或筛选参数格式错误 | 不查询、不写库 | API 层 Bean Validation；NFR-1 分页口径 |
| 401 | —（无业务码） | MVP1 不返回此码（无登录态，缺省回落到 `demo-student`）；MVP2 接入账号体系后由鉴权层返回 | 不返回列表数据 | 通用约定 |

> 本端点无 spec 业务错误码；空态与降级均在 200 内表达，不造 404。

#### 4.7.2 收录面经外链

**URL**：`POST /api/v1/interview-notes`

**请求**

```json
{
  "url": "https://example.com/interview/123",
  "source": "某公开招聘社区",
  "position": "后端开发",
  "direction": "Java"
}
```

- 仅接受外链、来源与检索条件；不接受面经正文（`content`）字段（NFR-4）。

**成功响应**：`201 Created`

```json
{
  "code": "OK",
  "requestId": "e5f6a7b8",
  "data": {
    "noteId": "n_003",
    "linkStatus": "PENDING",
    "lastProbedAt": null,
    "nextProbeAt": "2026-11-13T15:00:00+08:00"
  }
}
```

- 新记录进入待探测状态，由后台 24 小时定时任务首次探测；收录过程不抓取、不缓存正文（FR-2、NFR-4）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 400 | —（无业务码） | `url` 非合法 http/https 链接，或请求体结构错误 | 不写库 | API 层参数校验；5.7「URL 非法」 |
| 400 | —（无业务码） | 协议非 http/https，或解析后 IP 属环回 / 私有 / 链路本地 / 保留段，或重定向超过 1 次、跳转目标未过校验（SSRF） | 不发起请求、不写库、不产生记录 | 服务层 SSRF 统一校验；本节 SSRF 防护规则 |
| 422 | —（无业务码） | `source` 来源字段缺失 | 拒绝入库并记录质量告警，不产生面经记录 | 边界行 3；AC-1 |
| 422 | —（无业务码） | 请求携带面经正文（`content` / `body`）字段 | 一律拒绝，不存储正文 | NFR-4 |
| 401 | —（无业务码） | MVP1 不返回此码（无登录态，缺省回落到 `demo-student`）；MVP2 接入账号体系后由鉴权层返回 | 不写库 | 通用约定 |

> 两个 422 触发条件与数据影响不同，分别对应来源缺失与正文合规，不共用业务码（spec 未定义业务码，故均由服务层校验拒绝）。

#### 4.7.3 点击实时校验

**URL**：`GET /api/v1/interview-notes/{noteId}/reachability`

**请求**：Header 带 `X-Student-Id`，无 body。

**成功响应**：`200 OK`

外链可达：

```json
{
  "code": "OK",
  "data": { "noteId": "n_001", "reachable": true, "linkStatus": "OK", "checkedAt": "2026-11-12T15:10:00+08:00" }
}
```

连接 3 秒无响应（降级，仍返回 200，不是错误）：

```json
{
  "code": "OK",
  "data": {
    "noteId": "n_001",
    "reachable": false,
    "linkStatus": "INVALID",
    "unreachableReason": "CONNECT_TIMEOUT_3S",
    "retryKeyword": "后端开发",
    "retryAvailable": true,
    "checkedAt": "2026-11-12T15:10:03+08:00"
  }
}
```

- 连接无响应超过 3 秒判定不可达，按 AC-4 提供同关键词重检兜底（`retryKeyword`、`retryAvailable`），不长时间无反馈（NFR-3）。
- 实时校验不修改记录，定时探测结果由后台任务更新（5.7「点击 3 秒不改库」）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 404 | —（无业务码） | `noteId` 指向不存在的记录 | 不写库 | API 层路径参数校验 |
| 400 | —（无业务码） | 实时校验目标命中 SSRF 规则（非 http/https、内网或保留段 IP、重定向超限） | 不发起探测请求、不写库 | 服务层 SSRF 统一校验；本节 SSRF 防护规则 |
| 401 | —（无业务码） | MVP1 不返回此码（无登录态，缺省回落到 `demo-student`）；MVP2 接入账号体系后由鉴权层返回 | 不返回数据 | 通用约定 |

> 此处 404 针对「不存在的具体资源 ID」；列表筛选无匹配仍按 200 空数组处理，二者不冲突。

> **越界声明**：M7 不定义岗位推荐与岗位外链（M3）、投递登记（M4）、模拟面试（M5）接口；不做全文检索、不评分。M7 只读取 M2 画像方向，不向其他模块推送数据。

### 4.8 M8 求职档案看板（主笔：熊尚华）

> 依据 `spec/module-08-dashboard.md`。M8 只读聚合 M1–M7（读只读视图 `v_dashboard` 与各源只读接口），不发起任何写操作，也不被其他模块依赖（输出出口）。
> 业务错误码仅 1 个：`DASHBOARD_FORBIDDEN`（403，AC-6）。分区失败、空数据均为 200 降级或空态标记，**不是错误**；不新增 spec 之外的码。
> 分层归属：分区聚合、首屏 3 秒、单分区 1 秒、失败重试在 **服务层**（M8 聚合属服务层，NFR-1、NFR-2）；API 层只做参数校验与鉴权，不写业务规则。

**端点总览**

| # | 方法 | URL | 用途 | 对应 spec |
|---|---|---|---|---|
| 1 | GET | `/api/v1/dashboard` | 看板全量分区聚合 | AC-1、AC-3、AC-4、AC-5；NFR-1、NFR-2 |
| 2 | GET | `/api/v1/dashboard/sections/{section}` | 单分区查询与重试 | AC-7；NFR-2 |

> 本模块不提供任何写端点。

#### 4.8.1 看板全量

**URL**：`GET /api/v1/dashboard`

**请求**：Header 带 `X-Student-Id`，无 body。

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "requestId": "c9d0e1f2",
  "data": {
    "studentId": "s_20260001",
    "sections": [
      { "section": "profile", "title": "求职画像", "status": "OK", "data": { "directions": ["后端开发"] } },
      { "section": "applications", "title": "意向清单", "status": "OK",
        "data": { "funnel": { "applied": 5, "interviewed": 2, "closed": 1 }, "highlights": ["已投递未约面：2"] } },
      { "section": "interviews", "title": "面试安排", "status": "EMPTY", "data": null },
      { "section": "reviews", "title": "复盘记录", "status": "FAILED", "retryable": true, "data": null }
    ],
    "renderedAt": "2026-11-12T15:20:00+08:00"
  }
}
```

- 四个固定分区：`profile` / `applications` / `interviews` / `reviews`。
- 无数据分区 `status = EMPTY`、`data = null`（AC-3 空态，不是错误）；源数据加载失败分区 `status = FAILED`、`retryable = true` 并带重试入口（AC-7），与 EMPTY 明确区分，其余分区照常展示。
- 突出「已投递未约面」「约面未复盘」等待办与关键状态（AC-4）。
- 就业中心账号仅只读浏览，不出现编辑、审核与导出入口（AC-5）。
- 首屏 3 秒内、单分区 1 秒内完成（NFR-1）；失败不返回编造的兜底数据（5.8）。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 403 | `DASHBOARD_FORBIDDEN` | 访问不属于自己的看板地址 | 不返回任何他人数据 | AC-6；NFR-4；边界行 5 |
| 401 | —（无业务码） | MVP1 不返回此码（无登录态，缺省回落到 `demo-student`）；MVP2 接入账号体系后由鉴权层返回 | 不返回数据 | 通用约定 |

> 分区失败在 200 内以 `status = FAILED` 降级，不返回错误码；本端点唯一业务错误码为 `DASHBOARD_FORBIDDEN`。

#### 4.8.2 单分区查询与重试

**URL**：`GET /api/v1/dashboard/sections/{section}`

**请求**

- Header：`X-Student-Id: <学号>`
- 路径参数：`section` ∈ {`profile`, `applications`, `interviews`, `reviews`}

**成功响应**：`200 OK`

```json
{
  "code": "OK",
  "data": { "section": "reviews", "status": "OK", "data": [ { "interviewId": "i_001", "summary": "..." } ] }
}
```

- 分区无数据：`status = EMPTY`、`data = null`（AC-3）。
- 分区源数据失败：`status = FAILED`、`retryable = true`，点击重试后 10 秒内返回结果或再次失败提示（AC-7、NFR-2），不阻塞其他分区。

**失败响应**

| 状态码 | 错误码 | 触发条件 | 数据影响 | 出处 |
|---|---|---|---|---|
| 400 | —（无业务码） | `section` 不在四个合法分区内 | 不查询、不写库 | API 层参数校验 |
| 403 | `DASHBOARD_FORBIDDEN` | 越权访问他人分区 | 不返回他人数据 | AC-6；NFR-4；边界行 5 |
| 401 | —（无业务码） | MVP1 不返回此码（无登录态，缺省回落到 `demo-student`）；MVP2 接入账号体系后由鉴权层返回 | 不返回数据 | 通用约定 |

#### 4.8.3 写请求拒绝（只读约束）

- 对本模块所有路径发起的写方法（`POST` / `PUT` / `PATCH` / `DELETE`）：返回 `405 Method Not Allowed`。
- 错误码：—（无业务码，API 层统一拒绝）。
- 数据影响：不产生任何数据变更；业务库对看板服务仅授予读权限（NFR-3）。
- 出处：NFR-3；AC-2（编辑跳回源模块）；边界行 2。

> **越界声明**：M8 不定义任何数据新增、修改、删除接口，编辑操作跳回对应源模块（M1–M7）完成；不提供数据导出、审核（后置 P1）与企业端管理，不引入新的数据采集。




## 5. 数据流

> 每个模块写两条路径。失败路径必须交代三件事：写不写库、已有数据动不动、能否重试且不产生重复记录。

### 5.1 M1 简历上传与解析

M1 分两步：上传进暂存区 → 学生确认后写正式档案。

**成功路径**

1. 展示层选择文件 → `POST /api/v1/resumes`
2. API 层仅做传输层防护：文件字段存在性、请求体大小硬上限（防超大请求打爆内存），不做业务判定
3. 服务层执行业务校验（扩展名白名单 + 文件头比对、≤10MB、可读性）→ 抽取纯文本 → 调大模型结构化输出 → JSON Schema 校验
4. 写暂存区，`status = PENDING_CONFIRM`，正式档案不变（AC-1）
5. 返回解析结果 → 展示层进确认页，学生逐项修改
6. 学生保存 → `POST /api/v1/resumes/confirm` → 写正式档案，`status = CONFIRMED`（AC-2）

**失败路径**

| 情形 | 返回 | 数据影响 | 可否重试 |
|---|---|---|---|
| 文件 > 10MB（恰好 10MB 放行） | 413 `RESUME_TOO_LARGE` | 不落盘、不写暂存区、不建档 | 换文件重试 |
| 非 PDF / Word，或伪装扩展名 | 415 `RESUME_FORMAT_UNSUPPORTED` | 不落盘、不写暂存区、不建档 | 换文件重试 |
| 文件有打开密码 / 0 字节 / 已损坏 | 415 `RESUME_UNREADABLE` | 不落盘、不写暂存区、不建档 | 换文件重试 |
| 大模型 30 秒超时，重试 2 次仍失败 | 504 `PARSE_TIMEOUT` | 不落盘、不写库，原档案不变 | 可重试，不产生新记录 |
| 模型输出非法 JSON 或未过 Schema | 502 `MODEL_OUTPUT_INVALID` | 不展示半成品、不写库，原档案不变 | 可重试，不产生新记录 |
| 解析完成但四类字段全空 | 422 `NO_VALID_FIELD` | 不生成空档案、不写库 | 换简历重试 |

**幂等与无副作用**（对应 AC-9、FR-7、FR-8）

- 上传失败：不落盘、不写暂存区、不写正式档案；已有档案 A 的字段与确认状态全部不变（AC-9），学生可直接换文件重试，不会变成「空档案」。
- 上传成功后再上传：写暂存区按 `student_id` 覆盖，同一学生任意时刻只有一条暂存记录，不新增第二条。
- 重复点击确认：写正式档案为按 `student_id` 的 upsert，重复提交只刷新同一份档案，不产生第二份有效档案（FR-1、FR-7）。
- 全链路失败不留下半条档案或空档案（FR-8）。

> 6 个码即 M1 全部业务错误码，与 spec「边界与异常」表逐行对应，无自造码。


### 5.2 M2 霍兰德问卷与画像

M2 有 7 个端点：取题续答、开新一轮、单题保存、保存意向、提交计分、读画像、重新生成。

**成功路径**

1. `GET /api/v1/holland/questions` 取 30 题与已存作答，支持断点续答（AC-4）
2. `PUT /api/v1/holland/answers` 单题即时保存，无需「保存草稿」按钮（FR-2）
3. `PUT /api/v1/holland/profile/intent` 保存意向城市与期望行业，整体覆盖上一次的值（4.2.7，AC-2 的 Given 来源）
4. `POST /api/v1/holland/submissions` 提交 → 服务层计分、追溯校验、合成画像 → `201 Created`
5. `GET /api/v1/holland/profile` 读取当前画像
6. 重新作答走 `POST /api/v1/holland/sessions` 开新一轮，作答从空开始、不继承上一轮（FR-7）
7. 简历更新后重算走 `POST /api/v1/holland/profile/regenerate`，整体替换旧画像（AC-3）

**失败路径**

| 情形 | 返回 | 数据影响 | 可否重试 |
|---|---|---|---|
| 30 题未全部作答 | 422 `QUIZ_INCOMPLETE` | 不写库、不生成画像；已答题目保留 | 补齐后重试 |
| 同一轮已提交后再次提交 | 409 `QUIZ_DUPLICATE_SUBMIT` | 不写库；画像数量仍为一份 | 不可重试，改走重新作答（开新一轮） |
| 评分无法追溯到作答 | 500 `SCORE_NOT_TRACEABLE` | 该次画像不落库、不对外提供 | 需重新提交问卷后重试；正常请求不可达，仅损坏数据触发 |
| 画像专业与技能缺失 | 200 + `PROFILE_SKILL_MISSING` | 正常返回，标降级标记 | 不算错误，无需重试 |

**幂等与无副作用**（对应 AC-7、AC-8、NFR-3）

- 重复提交：同一轮只接受第一次，后续请求返回 409；画像始终只有一份，不产生第二份（AC-7）。要再答一轮须先调 `POST /api/v1/holland/sessions`，新会话作答从空开始，上一轮作答只读保留（FR-7）。
- 重新生成：新画像整体替换旧画像，旧画像不再存在、不并存，任何模块读到的都是新画像（AC-3、FR-7）。
- 计分失败（500）：该次画像不落库，学生原有画像保持原状可继续使用；可重新提交问卷后重试，不产生半份或空画像（AC-8）。
- 单题保存幂等：同一题重复保存以最后一次为准，不新增作答记录（FR-2）。
- 意向保存幂等：同一学生重复提交以最后一次为准，整体覆盖，不累加（4.2.7）。
- 全程不写中间态：未提交的作答只存在于作答记录，不写入画像表（NFR-3）。

> `PROFILE_SKILL_MISSING` 是 200 响应中的降级标记，不是错误码（AC-5）。


### 5.3 M3 岗位推荐与外链

**成功路径**
1. 展示层请求推荐 → `GET /api/v1/jobs/recommendations`（4.3.1）
2. 服务层读已确认档案的技能标签 → 按命中技能数匹配岗位，生成可解释推荐理由（命中的技能）
3. 返回 `{ items, status }`（含外链、`linkStatus`、「演示数据」标识）→ 展示层渲染卡片
4. 点击卡片 → `GET /api/v1/jobs/{jobId}/link`（4.3.2）拿到 `sourceUrl` → 新窗口跳转，只记录检索条件，不落岗位详情、不改投递状态

**失败路径**

| 情形 | 返回 | 数据影响 | 可否重试 |
|---|---|---|---|
| 画像无技能标签，或还没有已确认档案 | 200，`items` 为空且 `status = PROFILE_SKILL_MISSING` | 不渲染卡片，展示【暂无匹配岗位，请完善技能标签】空态 | 不是错误，补技能后重试 |
| 无匹配岗位 | 200，`items` 为空且不带 `status` | 不写库 | 空结果是正常态，不是错误 |
| 外链已失效 | 点击时 404 `JOB_LINK_INVALID`（列表里该卡片 `linkStatus = INVALID`） | 卡片标「失效来源」，不改任何状态 | 按 `retryKeyword` 重检 |

> 业务错误码只有 `JOB_LINK_INVALID` 一个，其余两条是 200 降级标记与空态，均取自 module-03 spec（AC-2 / AC-3 / AC-5），不新增 spec 之外的码。

### 5.4 M4 投递状态登记

**成功路径**
1. 展示层提交投递 → `POST /api/v1/applications`（已与 4.4 契约一致）
2. API 层校验岗位存在
3. 服务层按唯一约束 `(student_id, job_id)` 判重 → 写 `application`，状态 = 已投递
4. 状态变更按四态流转规则校验：已投递 → 已查看 / 已约面 / 已结束；已查看 → 已约面 / 已结束；已约面 → 已结束；已结束为终态
5. 返回投递记录，同步 M8 看板投递记录区

**失败路径**

| 情形 | 返回 | 数据影响 | 可否重试 |
|---|---|---|---|
| 重复登记同一岗位 | 409 `ALREADY_APPLIED` | 不新增记录，原记录不变 | 不可重试，提示「已登记」 |
| 非法状态流转（如 已结束 → 已投递） | 409 `INVALID_STATUS_TRANSITION` | 状态字段不动 | 不可重试 |
| 并发两次登记 | 409 `ALREADY_APPLIED`，仅一条写入成功 | 唯一约束兜底，不会产生两条 | 幂等 |
| 点外链后返回平台 | 不改任何状态 | 提示【请手动确认是否已投递】 | — |

> 两个码取自 module-04 spec（AC-2 / AC-3）。M4 是本项目并发最敏感的一处，由 ADR-001 决策覆盖。

### 5.5 M5 文字模拟面试

**成功路径**
1. 展示层开始面试 → `POST /api/v1/mock-interviews`（端点名以 4.5 契约为准）
2. 岗位信息优先读 M4 投递记录；无记录则手动粘贴 JD 或输入岗位名称（FR-1 降级）
3. 按岗位类型从预置题库抽 5–8 道文字题（**本模块不调用大模型**，不接入实时题生成）
4. 学生逐题文字作答 → 关键词规则评分，四维：专业知识 / 逻辑表达 / 项目经验 / 岗位匹配度
5. 全部答完 → 生成总分与评价报告 → 归档，同步 M8 看板供回看

**失败路径**

| 情形 | 返回 | 数据影响 | 可否重试 |
|---|---|---|---|
| JD 为空 | 400 `JD_REQUIRED` | 阻断流程，不进会话 | 补 JD 后重试 |
| 粘贴 JD 少于 50 字 | 400 `JD_REQUIRED`，提示「请粘贴更详细的岗位要求」 | 阻断流程 | 补全后重试 |
| 抽题 / 评分接口超时 | 10 秒超时，自动重试 1 次；仍失败则前端中断 loading，提示「网络异常，请重试」 | 草稿存前端 localStorage，**不记 0 分** | 可重试 |
| 某维度未作答或关键词全未命中 | 200，该维度记 0 分 + 报告提示「该维度能力有待提升」 | 归档标该维度 0 分，不伪造分数 | 不重试 |
| 报告归档失败 | 提示「报告归档失败，请稍后重试」 | 不留半条归档，本地缓存报告数据 | 可重试 |

> `JD_REQUIRED` 取自 module-05 spec 边界表。超时 10 秒 + 重试 1 次是 spec NFR-1 的独立口径，不是错误码。**spec 明确「本模块不涉及大模型调用」，不得出现 `LLM_TIMEOUT`。**

### 5.6 M6 面试登记与多级提醒

**成功路径**
1. 展示层登记面试（公司 / 岗位 / 面试时间 / 形式 / 地点或会议链接）→ `POST /api/v1/interviews`（端点名以 4.6 契约为准）
2. 服务层按开始时间与出发时间计算 5 个触发点：前 3 天、前 1 天、前 2 小时（按出发时间）、前 30 分钟、结束后 2 小时复盘
3. 写 `interview` + 5 条 `reminder`（唯一约束 `(interview_id, node_type)`）
4. `@Scheduled` 定时任务扫描到点 → 站内信 + 邮件
5. 导出日历 → 生成 `.ics` 文件供外部导入（仅导出，不参与站内提醒）

**失败路径**

| 情形 | 返回 | 数据影响 | 可否重试 |
|---|---|---|---|
| 提醒时间早于当前 | 提示「设定的提醒时间已过，是否仅保留复盘提醒？」由用户确认 | 确认前不写库 | 改时间后重试 |
| 未填出发时间 | 前 2 小时提醒按面试开始时间倒推 + 提示补出发时间 | 正常生成提醒 | 不阻断 |
| 改期 | 200，清除旧定时任务，按新时间 + 出发时间重新生成 4 节点 + 复盘，已过期节点不触发 | 幂等 | — |
| 取消面试 | 200，阻断后续全部提醒推送 | 状态置「已取消」 | — |
| 同一节点重复触发 | 唯一约束拦截，同节点只发一次 | 幂等 | — |
| 发送失败 | 重试 3 次（间隔 5 分钟），仍失败返回 `REMINDER_SEND_FAILED` | 只更新发送状态，不新增 reminder | 可重试 |

> 5 次触发口径与 `REMINDER_SEND_FAILED` 均取自 module-06 spec（FR-2 / AC-6），不得退回 4 节点。改期后重算是 AC-9 的硬要求。

### 5.7 M7 面经外链

**成功路径**
1. 展示层请求列表 → `GET /api/v1/interview-notes`（筛选、分页、分组，1 秒内响应）
2. 展示层提交链接 → `POST /api/v1/interview-notes`（仅接受外链与来源，不收正文）
3. 写 `interview_note`，`linkStatus = PENDING`，由后台 24 小时定时任务首次探测
4. 用户点击链接 → `GET /api/v1/interview-notes/{noteId}/reachability` 实时校验，3 秒内返回可达性

**失败路径**

| 情形 | 返回 | 数据影响 | 可否重试 |
|---|---|---|---|
| url 非 http/https 或请求体结构错 | 400（无业务码，API 层参数校验） | 不写库 | 改链接后重试 |
| source 来源缺失 | 422（无业务码，服务层校验） | 拒绝入库并记录质量告警 | 补来源后重试 |
| 请求携带面经正文 | 422（无业务码，服务层校验） | 一律拒绝，不存储正文 | 不可重试 |
| 列表筛选无匹配 | 200 + `items = []` | 不写库 | 空态不是错误 |
| 24 小时探测失败 | 200 + `linkStatus = INVALID` | 只更新状态与探测时间，不删记录 | 次日再探测 |
| 点击 3 秒无响应 | 200 + `reachable = false`，带 `retryKeyword` | 不改库 | 可按同关键词重检 |
| noteId 不存在 | 404（无业务码） | 不写库 | 不可重试 |

> M7 spec 未定义业务错误码；失效、空态、降级一律在 200 内表达，不造业务码。

### 5.8 M8 求职档案看板

**成功路径**
1. 展示层请求 → `GET /api/v1/dashboard`
2. 服务层并行读 M1–M7 只读视图 `v_dashboard`，聚合四个固定分区：profile / applications / interviews / reviews
3. 单分区重试 → `GET /api/v1/dashboard/sections/{section}`
4. 首屏 3 秒内渲染完成

**失败路径**

| 情形 | 返回 | 数据影响 | 可否重试 |
|---|---|---|---|
| 越权访问他人看板 | 403 `DASHBOARD_FORBIDDEN` | 不返回任何他人数据 | 不可重试 |
| section 不在四个合法值内 | 400（无业务码） | 不查询、不写库 | 改参数后重试 |
| 对看板路径发写请求 | 405 Method Not Allowed | 不产生任何数据变更 | 不可重试 |
| 单分区查询超 1 秒 | 200 + 该分区 `status = FAILED`、`retryable = true` | 不写库 | 可点重试，10 秒内出结果 |
| 分区无数据 | 200 + `status = EMPTY`、`data = null` | 不写库 | 空态不是错误 |
| 首屏 3 秒未完成 | 200 + 已完成分区 + 失败分区标记 | 不写库 | 可刷新重试 |

> 全模块只读，零写库；分区失败不返回编造数据。

## 6. 非功能约束

| 约束项 | 指标 | 适用模块 |
|---|---|---|
| 简历解析超时 | 30 秒超时，间隔 1 秒重试 2 次（最坏 92 秒）；仍失败返回 504 `PARSE_TIMEOUT`（FR-4、NFR-1） | M1 |
| 岗位外链跳转 | 点击岗位外链后 1 秒内响应（NFR-1） | M3 |
| 面经列表响应 | 首屏与任意筛选条件 1 秒内返回，分页单页 1 秒内（NFR-1） | M7 |
| 外链可达性校验 | 3 秒内返回结果，超时按不可达处理 | M7 |
| 模拟面试抽题与评分 | 10 秒超时，自动重试 1 次；仍失败不记 0 分，草稿存 localStorage | M5 |
| 看板首屏与降级 | 首屏 3 秒内完成、单分区加载 1 秒内（NFR-1）；分区超 5 秒未返回判 FAILED、重试 10 秒内出结果（NFR-2） | M8 |
| 投递登记幂等 | 同一 `(student_id, job_id)` 仅产生一条记录，重复提交返回 409 `ALREADY_APPLIED` | M4 |
| 提醒推送重试 | 失败重试 3 次，间隔 5 分钟；仍失败记 `REMINDER_SEND_FAILED` | M6 |

## 7. 待验证风险

完整风险表见 `docs/dependency.md` 第 3 节，探针计划见 `docs/spike/plan.md`。四组探针与风险的对应关系：

| 探针 | 验证对象 | 对应风险 |
|---|---|---|
| S1 | M4 投递并发幂等：10 线程 × 100 轮提交同一 `(student_id, job_id)` | 并发重复写入；验证 ADR-001「乐观锁 + 唯一约束」结论 |
| S2 | 接口契约 Mock：按契约返回成功与失败响应 | 契约可执行性；前端能否按错误码正确展示 |
| S3 | 提醒基准字段与逾期数据 | 5 次触发节点计算错误；出发时间缺失时的降级 |
| S4 | 大模型超时与输出乱码降级 | M1 解析失败路径；验证 ADR-002 超时与降级结论 |

## 8. 冻结范围

| 冻结（本周内不得擅自改） | 不冻结（第 10 周迭代） |
|---|---|
| 模块边界与职责 | 内部函数、类名、变量命名 |
| 接口契约（URL/请求/响应/错误码） | UI 样式、页面布局 |
| 依赖方向（单向/禁循环） | 具体框架版本细节 |
| 关键 ADR（ADR-001 投递幂等、ADR-002 大模型输出） | 索引优化细节 |
| 核心数据实体与唯一约束 | 非关键实现细节 |

**变更规则**：接口 / 依赖 / 关键 ADR 变更 → 新增 ADR 留痕。
**冻结不是不能改，是改要留证据；实现细节留给第 10 周迭代。**
**本周冻结点（D2 23:00 生效）**

| 冻结项 | 谁提变更 | 怎么改 |
|---|---|---|
| 模块边界与职责 | 任何人 | 群里说明理由，由陈雪裁定，并记入变更记录 |
| 接口契约（URL / 请求 / 响应 / 错误码） | 契约主笔 | 新增 ADR 留痕，或在变更记录登记 |
| 依赖方向 | 熊尚华 | 出现反向或循环一律打回，不接受例外 |
| 关键 ADR（ADR-001、ADR-002） | 决策作者 | 只能追加，不能静默改写结论 |
| 核心数据实体与唯一约束 | 陈雪 | 需同步改 spec，否则不准改 |

**变更记录**

| 日期 | 变更项 | 原因 | 裁定人 |
|---|---|---|---|
| 11.13 | 初版冻结 | D2 收口 | 陈雪 |
| 11.15 | M6 提醒节点枚举映射表（nodeType 五枚举） | 4.6 契约与 5.6 数据流引用 D3/D1/H2_DEPARTURE/M30/POST_REVIEW，spec 原仅有中文语义无枚举值，补全后契约才可执行（N-12） | 卢果提请，陈雪登记 |
| 11.15 | mvp1-scope 中 M6 依赖列由「M4、M5」改为「M4」 | 删 M6→M5 无依据边：module-06 FR-1 仅录公司名与岗位文本，不读 M5 面试数据；dependency.md 同步为 14 边（commit 300b016d） | 熊尚华提请，陈雪登记 |
| 11.15 | M4 错误码统一为 ALREADY_APPLIED | 与 spec module-04 AC-2、ADR-001 决策一致；第 3 周任务分配表「冲突 3」中出现的 DUPLICATE_APPLICATION 为早期草案措辞，自 D2 起作废，全项目统一使用 ALREADY_APPLIED | 陈雪 |
| 11.29 | M3 4.3.1 响应 `data` 由裸数组改为 `{items, status}`；新增 4.3.2 `GET /jobs/{jobId}/link` | AC-2 的降级标记 `PROFILE_SKILL_MISSING` 在裸数组里没有落点，AC-2 与 AC-5 无法区分（陈雪在 #155 评审判为阻塞）；AC-3 的点击校验在契约里没有端点，而代码已先实现（#155） | 贾小舒提请（第 10 周 Spec Owner），待 #110 主笔赵蔚复核 |
| 11.29 | 第 4 章通用约定：请求头学号在 `student` 表查不到时统一返 `404` + `code = "NOT_FOUND"`，不新增业务码 | #154 当前抛 `IllegalStateException` 变 500，学生看到「服务器错误」；口径见 #161 | 贾小舒（第 10 周 Spec Owner） |
| 11.29 | M5 无业务码时 `code` 回 HTTP 状态名；4.5.2 的 `PARTIAL` 口径扩到「有命中但篇幅过短」 | #156 实现与 4.5.2 字面不一致（极短但有命中时也标 `PARTIAL`），缺口在契约不在代码 | 贾小舒（第 10 周 Spec Owner） |
| 11.30 | 第 4 章身份口径统一为 `X-Student-Id` 请求头，全部 26 处 `JWT` / `Authorization: Bearer` 表述一并改口 | 陈雪在 #163 评审判为阻塞：新增的通用约定写「MVP1 无登录态，回 401 会让前端误跳登录页」，而 4.3.2 等节仍写 JWT 鉴权，同一份文档两套口径。代码侧 `StudentIdentity` 一直读 `X-Student-Id`，缺省回落 `demo-student`，故失败表的 `401` 在 MVP1 不触发 | 贾小舒（第 10 周 Spec Owner） |
| 12.08 | M2 新增 4.2.7 `PUT /holland/profile/intent`，端点总览补第 7 行 | 第 11 周验收记录把 M2-AC-2 列为整改：AC-2 的 Given 要求「意向城市填了杭州、苏州，期望行业填了互联网」，而原 4.2 六个端点没有任何写入路径，画像的 `cities` / `industries` 在真实链路恒为空数组，该条只能靠测试直接写仓储才「通过」 | 贾小舒（M2 主笔） |
| 12.08 | 4.2.3、4.2.5 失败表与 5.2 失败路径的 `SCORE_NOT_TRACEABLE` 行补「正常请求不可达」说明 | 第 11 周验收要求「`POST /holland/submissions` 贯通 HTTP 500 的现场证据」，而 trace 由题库维度映射生成、30 题全答时每维必然 5 条，正常链路进不到该分支（Issue #199 与我方 A 方案处置） | 贾小舒（M2 主笔） |
