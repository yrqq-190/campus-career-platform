/**
 * M3 推荐列表（architecture 4.3.1）的 data 段。
 *
 * `status` 是降级标记：画像没有技能标签时出现，`items` 必为空。
 * 它与「有技能但没命中」的区别在于 status 是否存在，页面据此给不同空态文案。
 */
export interface JobRecommendationView {
  items: JobRecommendationItem[]
  status?: 'PROFILE_SKILL_MISSING'
}

export interface JobRecommendationItem {
  jobId: string
  title: string
  /** 推荐理由，格式为「命中技能：Java、SQL」。 */
  reason: string
  sourceUrl: string
  /** 演示岗位标记；真实岗位为 false。 */
  isDemo: boolean
  /** OK / INVALID；失效时卡片要标「来源失效」并提供重检入口。 */
  linkStatus?: 'OK' | 'INVALID'
  /** 外链失效时用于按关键词重新检索，可达时不出现。 */
  retryKeyword?: string
}

export const JOB_STATUS_SKILL_MISSING = 'PROFILE_SKILL_MISSING'
