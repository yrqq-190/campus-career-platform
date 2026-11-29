import { defineStore } from 'pinia'
import { ref } from 'vue'

const STORAGE_KEY = 'campus-career:student-id'

/**
 * 演示期身份：后端用 X-Student-Id 头识别学生（见 docs/architecture.md 与 StudentIdentity）。
 * 正式登录接入后，这里替换为会话令牌，请求层不用改。
 */
export const useIdentityStore = defineStore('identity', () => {
  const studentId = ref<string>(window.localStorage.getItem(STORAGE_KEY) ?? '')
  const token = ref<string>('')

  function setStudentId(value: string): void {
    studentId.value = value
    if (value) {
      window.localStorage.setItem(STORAGE_KEY, value)
    } else {
      window.localStorage.removeItem(STORAGE_KEY)
    }
  }

  function setToken(value: string): void {
    token.value = value
  }

  return { studentId, token, setStudentId, setToken }
})
