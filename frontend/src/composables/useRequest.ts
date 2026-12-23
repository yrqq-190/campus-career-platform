import { onMounted, shallowRef } from 'vue'
import type { ShallowRef } from 'vue'

import { ApiError } from '@/types/api'

export interface UseRequestOptions {
  /** 默认组件挂载即发起请求；需要手动触发时传 false。 */
  immediate?: boolean
}

export interface UseRequestResult<T> {
  data: ShallowRef<T | null>
  error: ShallowRef<ApiError | null>
  loading: ShallowRef<boolean>
  run: () => Promise<void>
}

/**
 * 三个业务页共用的请求状态：loading / error / data。
 *
 * 用 shallowRef 而不是 ref：接口返回的是后端视图对象，页面只整体替换、不深层改动，
 * 深层响应式在这里只是额外开销。
 *
 * 失败统一收敛成 ApiError（含网络 / 4xx / 5xx 的 kind），页面只按 kind 分支，
 * 不各自去判断 axios 的 error.response 存不存在——那是请求层该做的事。
 */
export function useRequest<T>(
  fetcher: () => Promise<T>,
  options: UseRequestOptions = {},
): UseRequestResult<T> {
  const data = shallowRef<T | null>(null)
  const error = shallowRef<ApiError | null>(null)
  const loading = shallowRef(false)

  async function run(): Promise<void> {
    loading.value = true
    error.value = null
    try {
      data.value = await fetcher()
    } catch (e) {
      error.value =
        e instanceof ApiError ? e : new ApiError(String(e), 'INTERNAL_ERROR', null)
      data.value = null
    } finally {
      loading.value = false
    }
  }

  if (options.immediate !== false) {
    onMounted(run)
  }

  return { data, error, loading, run }
}
