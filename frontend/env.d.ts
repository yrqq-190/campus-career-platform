/// <reference types="vite/client" />

// 不声明 *.vue 通配模块：vue-tsc 能直接解析 SFC，
// 留着会把自研组件的 props 收窄成 Record<string, never>，props 传错查不出来。

interface ImportMetaEnv {
  readonly VITE_API_BASE?: string
  readonly VITE_API_PROXY_TARGET?: string
}

interface ImportMeta {
  readonly env: ImportMetaEnv
}
