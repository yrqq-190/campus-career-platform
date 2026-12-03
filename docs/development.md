# 开发说明

## 仓库内容

仓库分三层：

- **规定**：`spec/`（8 个模块功能规格 + MVP 范围 + AC 总表）、`adr/`（架构决策记录）、`plans/`（任务拆解）、`context.md`（项目定位与术语）、`CLAUDE.md` / `agent-rules.md`（AI 协作约束）。
- **实现**：`src/main/java/com/campus/career/`（后端，按模块分包 `resume` / `holland` / `job` / `mock` / `notes` / `common`）、`src/test/java/`（23 个测试类、141 个用例）、`db/schema.sql`（13 张表 + 1 个视图）、`frontend/`（Vue 3 前端骨架，目前只有首页与请求层）。
- **证据**：`docs/review/`（评审记录与索引）、`docs/architecture.md`（端点、错误码、边界条件）、`docs/acceptance/`（验收表）、`docs/demo/`（演示脚本）。

## 技术方案

| 层 | 选型 | 说明 |
|---|---|---|
| 后端 | Spring Boot 3.3.5 / Java 17 / Maven 3.9.16 | `pom.xml` 锁定版本 |
| 数据访问 | MyBatis-Plus 3.5.9 + MySQL 8.0 | 表结构以 `db/schema.sql` 为准 |
| 演示期存储 | 内存仓储（默认 profile） | 不连数据库，进程结束数据清空 |
| 前端 | Vue 3 + Vite 6 + TypeScript + Element Plus | `frontend/`，MVP1 仅骨架，不含业务页面 |
| 持续集成 | GitHub Actions | `.github/workflows/m5-test.yml` 跑测试；`pr-structure-check.yml` 查 PR 描述完整性 |

## 本地运行

**前置条件**：JDK 17、Maven 3.9+。不需要安装 MySQL（见下）。

```bash
# 1. 跑测试：23 个测试类、141 个用例，约 50 秒
mvn -B test
# 期望输出：Tests run: 141, Failures: 0, Errors: 0, Skipped: 0
#           BUILD SUCCESS

# 2. 启动服务：默认内存 profile，端口 8080
mvn spring-boot:run
# 期望输出：Tomcat started on port 8080 (http)
```

**运行模式**

- **默认 profile（不连库）**：`application.yml` 的 `spring.autoconfigure.exclude` 显式排除 `DataSourceAutoConfiguration` 与 MyBatis-Plus 自动配置，数据层走内存仓储。演示与本地开发用这个模式，**无需数据库、无需建库脚本、无需 seed**。
- **mysql profile（连真库）**：`SPRING_PROFILES_ACTIVE=mysql`，从 `application-mysql.yml` 读取连接信息，全部走环境变量 `DB_URL` / `DB_USER` / `DB_PASSWORD`，口令不写进仓库。
- **测试**：不依赖任何外部数据库，也不使用 H2；`MybatisProfileRepositoryTest` 以 mock Mapper 验证「对象 → 行」与「行 → 对象」两个方向的映射，覆盖 JSON 列序列化与空值取值。

**内置演示数据**：随启动加载，无需 seed —— 岗位库（J001 可达、J003 失效，均带 `isDemo` 标识）、霍兰德 30 题题库、面经 6 条。

**接口约定**：所有接口位于 `/api/v1/**`；MVP1 无登录态，用请求头 `X-Student-Id` 标识学生，缺省回落 `demo-student`。

**回滚**：内存模式下重启即恢复到初始演示数据；代码回滚用 `git tag`（`mvp1-demo` 标签）切回交付点。

## 文档与模板维护

- 修改产品行为时核对 `context.md` 与相关规格的一致性。
- 修改路径或目录时更新相对链接与架构说明。
- Issue 表单位于 `.github/ISSUE_TEMPLATE/`，Pull Request 模板位于 `.github/PULL_REQUEST_TEMPLATE.md`。
- 模板提供问题与提案的填写结构；创建 Issue 与配置项目看板属于独立操作。
- GitHub 模板需要位于仓库默认分支对应路径，才能供新建 Issue 或 Pull Request 使用。

## 业务实现要求

运行配置应区分公开示例与本地凭据。环境变量名称可以在说明中列出，真实值不能提交；必要时使用不含凭据的示例配置，并确保版本控制规则允许提交该示例。

涉及外部平台或模型服务时，说明输入、输出、错误处理和本地替代方式。不得为通过演示而绕过权限检查或返回伪造的成功结果。

测试命令、构建命令及其依赖应通过实际执行验证。验收说明记录真实结果，不以模拟通过宣称外部服务已经可用。
