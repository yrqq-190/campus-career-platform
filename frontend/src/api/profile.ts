import { request } from '@/api/http'
import type { ProfileView } from '@/types/profile'

/**
 * 读取当前画像（M2 · architecture 4.2.4）。
 *
 * 未生成时后端返回 200 + `data: null`。
 *
 * 注意：本端点**不返回霍兰德六维分数**（`scores` 只在 4.2.3 提交问卷的响应里）。
 * 因此画像页的雷达图只能渲染「本次会话内提交过问卷」时缓存下来的分数，
 * 刷新后拿不到真实六维，页面会显式说明这一点，不用假数据补位。
 */
export function getProfile(): Promise<ProfileView | null> {
  return request<ProfileView | null>({ url: '/api/v1/holland/profile', method: 'get' })
}
