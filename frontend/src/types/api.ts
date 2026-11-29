/** 后端统一响应体，见 docs/architecture.md §4 与 common/ApiResponse。 */
export interface ApiEnvelope<T> {
  code: string
  message: string
  requestId: string | null
  data: T
}

/** 业务异常：非 OK 的 code 一律走这里，组件只处理 ApiError。 */
export class ApiError extends Error {
  readonly code: string
  readonly requestId: string | null

  constructor(message: string, code: string, requestId: string | null) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.requestId = requestId
  }
}
