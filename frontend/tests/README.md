# 前端测试目录

约定来自 Issue #143 AC-3：

- 测试文件名必须含 AC 编号，例如 `m2-quiz-AC6.spec.ts`、`m1-upload-AC1.spec.ts`。
- 组件测试放 `frontend/tests/<module>/`，与被测页面同模块名。
- 本 Issue 只建目录，不写测试；D2 的页面实现 Issue 落第一条用例。

运行方式（D2 引入 Vitest、并在 `package.json` 里定义 `test` 脚本后才有）：

```bash
npm run test -- --run   # 目前 package.json 无 test 脚本，执行会报 Missing script
```
