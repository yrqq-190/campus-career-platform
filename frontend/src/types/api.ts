/** 后端统一响应体，见 docs/architecture.md §4 与 common/ApiResponse。 */
export interface ApiEnvelope<T> {
  code: string
  message: string
  requestId: string | null
  data: T
}

/**
 * 统一错误码：前 7 个是后端通用码，最后 2 个是前端本地产生。
 * 组件按 code 分支时只引用这里的常量，不要把字符串散写进各页面。
 */
export const ApiErrorCode = {
  OK: 'OK',
  NETWORK_ERROR: 'NETWORK_ERROR',
  TIMEOUT: 'TIMEOUT',
  VALIDATION_ERROR: 'VALIDATION_ERROR',
  BAD_REQUEST: 'BAD_REQUEST',
  NOT_FOUND: 'NOT_FOUND',
  CONFLICT: 'CONFLICT',
  INTERNAL_ERROR: 'INTERNAL_ERROR',
} as const

export type ApiErrorCode = (typeof ApiErrorCode)[keyof typeof ApiErrorCode]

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
