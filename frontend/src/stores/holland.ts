import { defineStore } from 'pinia'
import { computed, ref } from 'vue'

import type { HollandScores } from '@/types/profile'

const STORAGE_KEY = 'campus-career:holland-scores'

/**
 * 霍兰德六维分数缓存。
 *
 * 为什么需要这一层：到目前为止，六维分数只出现在 `POST /api/v1/holland/submissions`
 * 的响应里（architecture 4.2.3），`GET /api/v1/holland/profile` 不返回 scores。
 * 而画像页是只读页，重复提交问卷会触发 409 QUIZ_DUPLICATE_SUBMIT，不能拿它当取数手段。
 *
 * 所以画像页的雷达图按「有真实分数就画、没有就说明原因」处理：
 * 1. 后端将来若在 4.2.4 返回 scores，页面直接采用，本 store 退化成兜底；
 * 2. 提交问卷的页面（后续 Issue）拿到响应后调用 `setScores` 落一份缓存，画像页即可复用；
 * 3. 两者都没有时，页面显式说明「本会话未提交问卷」，不编造分数。
 *
 * 用 sessionStorage 而非 localStorage：分数属于一次会话内的问卷结果，跨天复用时
 * 画像可能早已 regenerate，留旧分数反而误导。
 */
export const useHollandStore = defineStore('holland', () => {
  const scores = ref<HollandScores>(readFromSession())

  const hasScores = computed(() => Object.keys(scores.value).length > 0)

  function setScores(value: HollandScores): void {
    scores.value = { ...value }
    try {
      window.sessionStorage.setItem(STORAGE_KEY, JSON.stringify(scores.value))
    } catch {
      // 隐私模式下 sessionStorage 可能不可写；内存里仍有值，页面照常可用。
    }
  }

  function clear(): void {
    scores.value = {}
    try {
      window.sessionStorage.removeItem(STORAGE_KEY)
    } catch {
      // 同上，忽略写入失败。
    }
  }

  return { scores, hasScores, setScores, clear }
})

function readFromSession(): HollandScores {
  try {
    const raw = window.sessionStorage.getItem(STORAGE_KEY)
    if (!raw) {
      return {}
    }
    const parsed: unknown = JSON.parse(raw)
    if (parsed && typeof parsed === 'object' && !Array.isArray(parsed)) {
      return parsed as HollandScores
    }
    return {}
  } catch {
    return {}
  }
}
