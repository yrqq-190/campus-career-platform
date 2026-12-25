import { request } from '@/api/http'

/** 看板分区状态，对齐 spec/mvp2-scope.md §4.3。 */
export type SectionStatus = 'OK' | 'EMPTY' | 'FAILED'

export interface DashboardSectionView {
  section: string
  title: string
  status: SectionStatus
  data: Record<string, unknown> | null
  retryable?: boolean
}

export interface DashboardView {
  studentId: string
  sections: DashboardSectionView[]
  renderedAt: string
}

/**
 * 拉取看板四分区聚合（M8 · docs/architecture.md §4.8.1）。
 * EMPTY 与 FAILED 都是 HTTP 200 的分区状态，不抛 ApiError，由页面按 status 分支。
 */
export function getDashboard(): Promise<DashboardView> {
  return request<DashboardView>({ url: '/api/v1/dashboard', method: 'get' })
}

/** 单分区查询与重试（docs/architecture.md §4.8.2）。 */
export function getDashboardSection(section: string): Promise<DashboardSectionView> {
  return request<DashboardSectionView>({
    url: `/api/v1/dashboard/sections/${encodeURIComponent(section)}`,
    method: 'get',
  })
}
