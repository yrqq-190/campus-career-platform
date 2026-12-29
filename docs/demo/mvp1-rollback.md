# 第 11 周 · MVP1 回滚方案（实测记录）

> 维护：颜睿卿 ｜ 实测日期：2026-12-03（本机，+08:00）、2026-12-06（验收现场，第 5 组验收方执行）｜ 用途：`mvp1-demo-script.md` 的 S1、验收当天现场处置
> 原则：**只写当天真跑过的步骤**；跑不了的写明原因与在验收机上的执行方式，不写「预计」「应该」。

## 0. 基线与判定口径

演示基线 tag 已在远端创建（12-03）：

| 项 | 值 |
|---|---|
| tag | `mvp1-demo`（annotated，tag 对象 `43319a18`） |
| 指向提交 | `266b26378a4fd46967fe23e0d94d8317ec878fc7`（main，12-03 11:27 +0800） |
| 推送 | `git push origin mvp1-demo` 成功，`git ls-remote` 可见 `refs/tags/mvp1-demo` |
| 现场实证 | 2026-12-06 第 5 组验收现场，验收方在演示机执行 `git reset --hard mvp1-demo`（起点 main@`0985922`），输出 `HEAD is now at 266b2637`，随后服务正常启动 |

**回滚成功的三条判定**（缺一不算成功）：

1. `git rev-parse HEAD` = `266b26378a4fd46967fe23e0d94d8317ec878fc7`（或 `git describe --tags --exact-match` 输出 `mvp1-demo`）；
2. `git status --short` 为空；
3. 引发问题的改动在文件里搜不到（例如下面实测里追加的 `broken demo state` 行数为 0）。

## 1. 代码回滚（A 层）——**已实测通过，当场可跑**

适用：演示前有人把工作区改脏、或本地提交把接口改坏。

```bash
git fetch --tags
git reset --hard mvp1-demo
git rev-parse HEAD
git status --short
```

实测过程与输出（本机，Windows / git 2.55.0.windows.3）：

```text
# 1) 先制造一个「改坏了」的提交
$ echo 'broken demo state' >> README.md
$ git commit -aqm "demo: 模拟演示中被改坏的提交"
9b88191 demo: 模拟演示中被改坏的提交

# 2) 按上面的命令回滚
$ git fetch --tags --quiet
$ git reset --hard mvp1-demo
HEAD is now at 266b263 Merge pull request #181 from yrqq-190/docs/fix-401-identity-2

$ git rev-parse HEAD
266b26378a4fd46967fe23e0d94d8317ec878fc7

$ git status --short
（空）

$ git describe --tags --exact-match
mvp1-demo

$ grep -c "broken demo state" README.md
0
```

耗时：约 2 秒（本地仓库已 clone 的前提下；首次 `fetch` 视网络 5–20 秒）。

注意：`git reset --hard` 会丢弃未提交改动，执行前先 `git stash` 或确认工作区没有要留的东西；这是现场处置手段，不是日常开发流程。

12-06 现场第二次实证（验收方执行，不在本机）：预检所用的 main 已到 `0985922`，验收方按本节命令执行 `git reset --hard mvp1-demo`，HEAD 回到 `266b2637`、`git status --short` 无输出，接着 `mvn spring-boot:run` 起服务成功。这是本节命令第一次由**他人、在另一台机器、在 main 已真实前进若干提交之后**跑通——本机 12-03 那次是人为制造的脏提交，现场这次是真实回退。

## 2. 前端重建（B 层）——**已实测通过，当场可跑**

适用：前端依赖目录被删/装坏、`dist` 缺失或构建报错。与后端无关，可独立执行。

```bash
cd frontend
npm ci
npm run build
```

实测输出（Node v22.23.2 / npm 10.9.8）：

```text
$ npm ci --no-audit --no-fund
added 217 packages in 1m

$ npm run build
vite v6.4.6 building for production...
✓ 1626 modules transformed.
✓ built in 9.74s
```

产物核对：`dist/` 共 8 个文件、1,401.7 KB（含 `index.html`、`assets/element-plus-*.js` 815.12 kB、`assets/vendor-*.js` 250.42 kB）。

耗时：依赖安装约 60 秒 + 构建约 10 秒；总时长约 1 分 10 秒。首次在验收机跑需要能访问 npm 源。

## 3. 数据重置（C 层）——本机不可跑（无 MySQL），给出验收机命令

**先明确一件事**：默认 profile 不连数据库。`src/main/resources/application.yml` 显式排除 `DataSourceAutoConfiguration`、`DataSourceTransactionManagerAutoConfiguration`、`MybatisPlusAutoConfiguration` 等四项，仓储走内存实现；只有 `spring.profiles.active=mysql` 时才加载 `application-mysql.yml` 连真库（`DB_URL/DB_USER/DB_PASSWORD` 走环境变量）。

因此：

- 演示按默认 profile 跑时，**不需要 seed 重置**；重启进程即回到内存初态。
- 只有联调落库链路（M2 画像、M5 会话落库）用 `mysql` profile，才需要下面的重置。

验收机（已装 MySQL 8）执行：

```bash
mysql -u root -p -e "DROP DATABASE IF EXISTS campus_career; CREATE DATABASE campus_career CHARACTER SET utf8mb4;"
mysql -u root -p campus_career < db/schema.sql
mysql -u root -p campus_career < db/seed.sql
```

`db/seed.sql` 共 31 行、幂等，写入 `student`（2 条：`2023001` 张演示、`2023002` 李演示）、`job`（3 条演示岗位）、`interview_note`（3 条，其中 1 条 `is_demo=1`），三条 `INSERT` 均带 `ON DUPLICATE KEY UPDATE`，重复执行不产生重复行。

**注意（与演示脚本的差异）**：`seed.sql` 里**没有投递记录**（无 application 类插入）。M5 开场要求「岗位已投递」，因此用 `mysql` profile 演示第 4 段前，需先补一条投递记录（`db/schema.sql` 有 `application` 表，但 M4 本期无对应 Controller，没有端点可调），否则会被 `JD_REQUIRED`/投递校验挡住。这是种子数据缺口，不是回滚问题。

重置后的核对（任一条返回非 0 即成功）：

```bash
mysql -u root -p campus_career -e "SELECT COUNT(*) FROM student; SELECT COUNT(*) FROM job;"
```

本机未执行该项：`Get-Command mysql` 无结果，环境里没有 MySQL 客户端与服务端。

## 4. 运行环境重建（D 层）——本机不可跑（无 Maven / JDK 17），给出验收机命令

`pom.xml` 的父工程是 `spring-boot-starter-parent 3.3.5`，要求 **JDK 17+**；仓库**没有** `mvnw` 包装器（`git ls-files | grep mvnw` 为空），只能用系统 Maven。

验收机执行：

```bash
mvn -B spring-boot:run
```

默认端口 `8080`（`application.yml` 的 `server.port`）。启动是否成功用一条只读端点核对：

```bash
curl -s -o /dev/null -w "%{http_code}\n" \
  -H "X-Student-Id: demo-student" \
  http://localhost:8080/api/v1/holland/questions
```

期望 `200`。若返回 `000`，是端口未起或被占用；`500` 则看控制台首个异常栈，不要现场改代码。

本机未执行该项：`Get-Command mvn` 无结果；`java -version` 为 1.8.0_491，低于 Spring Boot 3.3.5 要求的 17。

12-06 现场实证：验收机执行 `mvn -B spring-boot:run` 后服务监听 `8080`，紧接着 `POST /api/v1/resumes` 返回 `201`、确认接口返回 `200`，属真实启动成功。本节命令的可用性因此由「按配置推导」升为「验收机实证」，本机仍未跑。

## 5. 汇总

| 层 | 命令 | 实测状态 | 耗时 | 演示当天可当场跑 |
|---|---|---|---|---|
| A 代码回滚 | `git fetch --tags && git reset --hard mvp1-demo` | 通过（HEAD 回到 `266b2637`，脏行 0） | ≈ 2 s | 是 |
| B 前端重建 | `cd frontend && npm ci && npm run build` | 通过（217 包，构建 9.74 s，dist 8 文件） | ≈ 1 min 10 s | 是 |
| C 数据重置 | `mysql … < db/seed.sql` | 未跑（本机无 MySQL）；默认 profile 不需要 | — | 验收机有 MySQL 时可 |
| D 环境重建 | `mvn -B spring-boot:run` | 本机未跑（JDK 1.8、无 Maven）；**12-06 验收机实证成功**（监听 8080，上传返回 201） | 首次需下载依赖 | 是（验收机 JDK 17 + Maven） |

**满足「至少两条能当场跑」：A、B 两条均在本机实测**，且都不依赖数据库与后端进程；其中 A 与 D 另在 12-06 验收现场由验收方跑通。

## 6. 演示当天的建议顺序

1. 开场前 `git status` 确认干净、`git describe --tags --exact-match` 输出 `mvp1-demo`；
2. 若演示中改坏了代码 → 走 A 层，回滚后重新 `mvn -B spring-boot:run`；
3. 若前端页面白屏/构建报错 → 走 B 层，`npm run build` 成功即可用 `npm run preview` 或 `npm run dev` 继续；
4. 若用 `mysql` profile 且数据被演示改乱 → 走 C 层（需验收机已装 MySQL）；
5. 任何一层跑不通，按 `mvp1-demo-script.md` 第三节口径当场说明，不临场改代码。

## 7. 未验证项（如实登记）

- C 层未在任何机器执行：本机无 MySQL；12-06 现场走默认 profile、未用 `mysql` profile 重置数据。命令取自仓库配置与 `db/README.md` 的顺序，至今没有一行真实输出。
- D 层本机未跑（JDK 1.8、无 Maven），12-06 验收机已实证 `mvn -B spring-boot:run` 可起服务并跑通主链路；首次执行需下载依赖，验收机若无外网需预置本地仓库（本机无法预先验证）。
- tag 12-03 新建、指向 `266b26378a4fd46967fe23e0d94d8317ec878fc7`；main 此后已前进到 `d6402400`（含 #195、#197）。12-06 现场 `git reset --hard mvp1-demo` 已核对回退生效。演示前仍须 `git fetch --tags` 后确认 `git describe --tags --exact-match` 输出 `mvp1-demo`，未确认 tag 指向不要开演。
