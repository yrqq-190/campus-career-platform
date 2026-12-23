import { request } from '@/api/http'
import type { JobRecommendationView } from '@/types/job'

/**
 * 拉取推荐岗位列表（M3 · architecture 4.3.1）。
 *
 * 降级与空态都不是错误：`status = PROFILE_SKILL_MISSING` 表示画像缺技能标签，
 * `items` 为空且无 status 表示有技能但没命中，两种情况页面给不同文案。
 */
export function getRecommendations(): Promise<JobRecommendationView> {
  return request<JobRecommendationView>({ url: '/api/v1/jobs/recommendations', method: 'get' })
}
