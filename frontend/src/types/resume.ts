/**
 * M1 读取当前档案（architecture 4.1.3）的 data 段。
 *
 * 空态是 200 + `data: null`：还没上传过简历属于正常状态，不是错误，
 * 所以这里用 `ResumeView | null` 而不是抛错。
 */
export interface ResumeView {
  /** 恒为 CONFIRMED：未确认内容留在暂存区，任何模块都读不到。 */
  status: string
  confirmedAt: string
  education: Record<string, unknown>[] | null
  skills: string[] | null
  projects: Record<string, unknown>[] | null
  internships: Record<string, unknown>[] | null
}
