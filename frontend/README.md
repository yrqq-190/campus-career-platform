# 前端工程（frontend/）

对应 Issue #143：只做工程初始化与统一请求层，不做业务页面。

## 环境

- Node **≥ 20**（本机验证 22.23.2，npm 10.9.8）
- 后端默认 `http://localhost:8080`；开发期由 vite 的 `server.proxy` 把 `/api` 转发过去，可用 `VITE_API_PROXY_TARGET` 覆盖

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

- `baseURL` 默认留空，请求走同源 `/api`，由 vite 代理转发（后端没配 CORS，避免预检）；部署到静态站点时用 `VITE_API_BASE` 指向完整后端地址
- 超时默认 15s；上传/解析类接口传 `timeout: LONG_TIMEOUT_MS`（100s），保证后端最坏 90s 后才返 504 时前端不会先断
- 请求拦截器只注入演示期身份头 `X-Student-Id`；演示阶段后端没有鉴权，前端不持有 token
- 响应拦截器解析 `{code, message, requestId, data}`，非 `OK` 一律转成 `ApiError`；本地超时抛 `TIMEOUT`
- 业务代码统一用 `request<T>({ url, method, data })`，拿到的是 `data`，不是整壳

## 演示期身份头

后端 `StudentIdentity` 用 `X-Student-Id` 识别学生。前端在首页把学号写入 pinia 后，
请求层会自动带上；例如 `stu_demo_001`。**不要把真实学号写进代码或提交进仓库。**

## 与后端联调

1. 后端按 `db/README.md` 建库并启动（默认 8080）。
2. `npm run dev` 起前端，首页写入 `X-Student-Id`。
3. 打开浏览器 DevTools → Network，确认请求走 `http://127.0.0.1:5173/api/...`（同源代理），带 `X-Student-Id` 头、响应体是统一壳。
