import axios from 'axios'
import type { AxiosError, AxiosInstance, AxiosRequestConfig, AxiosResponse } from 'axios'

import { useIdentityStore } from '@/stores/identity'
import { ApiError } from '@/types/api'
import type { ApiEnvelope } from '@/types/api'

/**
 * 开发期走 vite 同源代理（/api → VITE_API_PROXY_TARGET），baseURL 留空；
 * 部署到静态站点时用 VITE_API_BASE 指向完整后端地址。
 */
const baseURL = import.meta.env.VITE_API_BASE ?? ''

/** 普通请求默认 15s：后端本地查询都在秒级，超时即网络问题。 */
const DEFAULT_TIMEOUT_MS = 15_000

/**
 * 上传/解析类请求单独放宽到 100s：M1 AC-6 要求后端连续三次 30s 未响应才返 504，
 * 最坏 90s，前端不能比后端先断，否则学生看到的是 NETWORK_ERROR 而不是「解析超时」。
 */
export const LONG_TIMEOUT_MS = 100_000

const instance: AxiosInstance = axios.create({
  baseURL,
  timeout: DEFAULT_TIMEOUT_MS,
})

/**
 * 统一请求层：整个 frontend 只有这里可以直接接触 axios。
 * - 请求拦截：注入演示期身份头 X-Student-Id
 * - 响应拦截：把 {code, message, requestId, data} 的壳剥掉，非 OK 抛 ApiError
 */
instance.interceptors.request.use((config) => {
  const identity = useIdentityStore()
  if (identity.studentId) {
    config.headers.set('X-Student-Id', identity.studentId)
  }
  return config
})

/**
 * HTTP 状态码一路带到 ApiError：MVP2-FE-2 要求网络 / 4xx / 5xx 三态各有可见提示，
 * 只留 code 的话，页面无从区分「参数被拒」和「服务端崩了」。
 */
function unwrapError(payload: unknown, fallback: string, httpStatus: number | null = null): ApiError {
  if (payload && typeof payload === 'object' && 'code' in payload && 'message' in payload) {
    const envelope = payload as ApiEnvelope<unknown>
    return new ApiError(
      String(envelope.message),
      String(envelope.code),
      envelope.requestId ?? null,
      httpStatus,
    )
  }
  return new ApiError(fallback, 'NETWORK_ERROR', null, httpStatus)
}

instance.interceptors.response.use(
  (response: AxiosResponse<ApiEnvelope<unknown>>) => {
    const envelope = response.data
    if (envelope && typeof envelope === 'object' && 'code' in envelope && envelope.code !== 'OK') {
      return Promise.reject(unwrapError(envelope, '请求失败', response.status))
    }
    return response
  },
  (error: AxiosError<ApiEnvelope<unknown>>) => {
    if (error.response) {
      return Promise.reject(
        unwrapError(error.response.data, error.message, error.response.status),
      )
    }
    if (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT') {
      return Promise.reject(new ApiError('请求超时，请稍后重试', 'TIMEOUT', null))
    }
    return Promise.reject(unwrapError(null, error.message))
  },
)

/**
 * 唯一的业务调用入口：返回 data，失败抛 ApiError。
 * 上传/解析类接口传 `timeout: LONG_TIMEOUT_MS`。
 */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await instance.request<ApiEnvelope<T>>(config)
  return response.data.data
}

export default instance
