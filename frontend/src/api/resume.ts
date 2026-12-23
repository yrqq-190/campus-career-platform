import { request } from '@/api/http'
import type { ResumeView } from '@/types/resume'

/**
 * 读取当前已确认档案（M1 · architecture 4.1.3）。
 *
 * 未建档时后端返回 200 + `data: null`，这里原样透出 null，
 * 由页面判空后给「尚未上传简历」的空态，不把空态当异常。
 */
export function getCurrentResume(): Promise<ResumeView | null> {
  return request<ResumeView | null>({ url: '/api/v1/resumes/current', method: 'get' })
}
