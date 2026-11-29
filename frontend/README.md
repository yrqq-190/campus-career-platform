# 前端工程（frontend/）

对应 Issue #143：只做工程初始化与统一请求层，不做业务页面。

## 环境

- Node **≥ 20**（本机验证 22.23.2，npm 10.9.8）
- 后端默认 `http://localhost:8080`，可用环境变量 `VITE_API_BASE` 覆盖

## 命令

```bash
cd frontend
npm ci            # 首次或依赖变更后；本仓库提交了 package-lock.json
npm run dev       # 本地开发，默认 http://127.0.0.1:5173
npm run build     # vue-tsc --noEmit + vite build，产物在 dist/
npm run preview   # 预览构建产物
npm run lint      # eslint，0 warning 才算过
npm run typecheck # vue-tsc --noEmit
```

## 目录约定

```
frontend/
├─ src/
│  ├─ api/          # http.ts 是唯一出口；组件不直接调用 axios / fetch
│  ├─ views/        # 页面，按模块分目录：views/<module>/XxxView.vue
│  ├─ components/   # 可复用组件
│  ├─ router/       # vue-router 路由表
│  ├─ stores/       # pinia
│  └─ types/        # 共享类型（ApiEnvelope / ApiError）
├─ tests/           # 文件名必须含 AC 编号，如 m2-quiz-AC6.spec.ts
└─ .env.example     # 只放示例，真实 .env 不入库
```

## 请求层

`src/api/http.ts` 是唯一请求出口：

- `baseURL` 取 `VITE_API_BASE`，缺省 `http://localhost:8080`
- 请求拦截器注入 `Authorization`（有 token 时）与 `X-Student-Id`（演示期身份头）
- 响应拦截器解析 `{code, message, requestId, data}`，非 `OK` 一律转成 `ApiError`
- 业务代码统一用 `request<T>({ url, method, data })`，拿到的是 `data`，不是整壳

## 演示期身份头

后端 `StudentIdentity` 用 `X-Student-Id` 识别学生。前端在首页把学号写入 pinia 后，
请求层会自动带上；例如 `stu_demo_001`。**不要把真实学号写进代码或提交进仓库。**

## 与后端联调

1. 后端按 `db/README.md` 建库并启动（默认 8080）。
2. `npm run dev` 起前端，首页写入 `X-Student-Id`。
3. 打开浏览器 DevTools → Network，确认每个请求都带 `X-Student-Id` 头、响应体是统一壳。
