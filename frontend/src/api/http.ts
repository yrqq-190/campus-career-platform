import axios from 'axios'
import type { AxiosError, AxiosInstance, AxiosRequestConfig, AxiosResponse } from 'axios'

import { useIdentityStore } from '@/stores/identity'
import { ApiError } from '@/types/api'
import type { ApiEnvelope } from '@/types/api'

const baseURL = import.meta.env.VITE_API_BASE ?? 'http://localhost:8080'

const instance: AxiosInstance = axios.create({
  baseURL,
  timeout: 30_000,
})

/**
 * 统一请求层：整个 frontend 只有这里可以直接接触 axios。
 * - 请求拦截：注入 Authorization 与演示期身份头 X-Student-Id
 * - 响应拦截：把 {code, message, requestId, data} 的壳剥掉，非 OK 抛 ApiError
 */
instance.interceptors.request.use((config) => {
  const identity = useIdentityStore()
  if (identity.token) {
    config.headers.set('Authorization', `Bearer ${identity.token}`)
  }
  if (identity.studentId) {
    config.headers.set('X-Student-Id', identity.studentId)
  }
  return config
})

function unwrapError(payload: unknown, fallback: string): ApiError {
  if (payload && typeof payload === 'object' && 'code' in payload && 'message' in payload) {
    const envelope = payload as ApiEnvelope<unknown>
    return new ApiError(String(envelope.message), String(envelope.code), envelope.requestId ?? null)
  }
  return new ApiError(fallback, 'NETWORK_ERROR', null)
}

instance.interceptors.response.use(
  (response: AxiosResponse<ApiEnvelope<unknown>>) => {
    const envelope = response.data
    if (envelope && typeof envelope === 'object' && 'code' in envelope && envelope.code !== 'OK') {
      return Promise.reject(unwrapError(envelope, '请求失败'))
    }
    return response
  },
  (error: AxiosError<ApiEnvelope<unknown>>) => {
    if (error.response) {
      return Promise.reject(unwrapError(error.response.data, error.message))
    }
    return Promise.reject(unwrapError(null, error.message))
  },
)

/** 唯一的业务调用入口：返回 data，失败抛 ApiError。 */
export async function request<T>(config: AxiosRequestConfig): Promise<T> {
  const response = await instance.request<ApiEnvelope<T>>(config)
  return response.data.data
}

export default instance
