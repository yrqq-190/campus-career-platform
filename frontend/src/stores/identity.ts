import { defineStore } from 'pinia'
import { ref } from 'vue'

const STORAGE_KEY = 'campus-career:student-id'

/**
 * 演示期身份：后端用 X-Student-Id 头识别学生（见 docs/architecture.md 与 StudentIdentity）。
 * 演示阶段后端没有鉴权，前端不持有 token；正式登录接入后再在此处补会话凭据。
 */
export const useIdentityStore = defineStore('identity', () => {
  const studentId = ref<string>(window.localStorage.getItem(STORAGE_KEY) ?? '')

  function setStudentId(value: string): void {
    studentId.value = value
    if (value) {
      window.localStorage.setItem(STORAGE_KEY, value)
    } else {
      window.localStorage.removeItem(STORAGE_KEY)
    }
  }

  return { studentId, setStudentId }
})
