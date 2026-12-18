/**
 * T20b 演示数据（投递 / 面经 / 看板 / 面试提醒）。
 *
 * 这四个模块的后端接口在 MVP2 尚未落地，页面内容全部来自这里，不是接口返回。
 * 因此：每条数据都带 `demo: true`，页面顶部统一挂「演示数据」告警与角标，
 * 看板的统计数字一律由本文件的计算函数现算，不手写结果，避免明细和汇总对不上。
 *
 * 一旦后端接上，这四个页面各自的 xxx.ts 请求层替换掉本文件即可，组件结构不用动。
 */

export const DEMO_NOTICE =
  '本页数据为前端内置演示数据，后端接口在 MVP2 尚未落地。它只用于证明页面可用，不能作为验收截图或实测证据。'

export type ApplicationStatus = 'APPLIED' | 'WRITTEN' | 'INTERVIEW' | 'OFFER' | 'EXPIRED'

export interface DemoApplication {
  id: string
  company: string
  position: string
  status: ApplicationStatus
  appliedAt: string
  updatedAt: string
  /** 过期或异常时的说明，正常流转为空。 */
  note?: string
}

export interface DemoPost {
  id: string
  company: string
  position: string
  round: string
  summary: string
  publishedAt: string
  /** 同校同岗位重复发布时的幂等键展示，对应 T17 的 (student_id, source_url)。 */
  sourceUrl: string
}

export interface DemoInterview {
  id: string
  company: string
  position: string
  scheduledAt: string
  mode: string
  reminded: boolean
}

export const APPLICATION_STATUS_LABEL: Record<ApplicationStatus, string> = {
  APPLIED: '已投递',
  WRITTEN: '笔试中',
  INTERVIEW: '面试中',
  OFFER: '已录用',
  EXPIRED: '已过期',
}

export const APPLICATION_STATUS_ORDER: ApplicationStatus[] = [
  'APPLIED',
  'WRITTEN',
  'INTERVIEW',
  'OFFER',
  'EXPIRED',
]

/** 状态 → Element Plus tag 类型，页面和看板共用同一套配色。 */
export const APPLICATION_STATUS_TYPE: Record<ApplicationStatus, 'primary' | 'warning' | 'success' | 'info'> =
  {
    APPLIED: 'info',
    WRITTEN: 'warning',
    INTERVIEW: 'primary',
    OFFER: 'success',
    EXPIRED: 'info',
  }

export const demoApplications: DemoApplication[] = [
  {
    id: 'APP-DEMO-01',
    company: '示例科技',
    position: 'Java 后端开发实习生',
    status: 'OFFER',
    appliedAt: '2026-11-28',
    updatedAt: '2026-12-15',
  },
  {
    id: 'APP-DEMO-02',
    company: '示例数据',
    position: '数据分析实习生',
    status: 'INTERVIEW',
    appliedAt: '2026-12-01',
    updatedAt: '2026-12-16',
  },
  {
    id: 'APP-DEMO-03',
    company: '示例智能',
    position: '嵌入式软件实习生',
    status: 'WRITTEN',
    appliedAt: '2026-12-04',
    updatedAt: '2026-12-12',
  },
  {
    id: 'APP-DEMO-04',
    company: '示例云',
    position: '前端开发实习生',
    status: 'APPLIED',
    appliedAt: '2026-12-10',
    updatedAt: '2026-12-10',
  },
  {
    id: 'APP-DEMO-06',
    company: '示例出行',
    position: '算法实习生',
    status: 'APPLIED',
    appliedAt: '2026-12-12',
    updatedAt: '2026-12-12',
  },
  {
    id: 'APP-DEMO-05',
    company: '示例网络',
    position: '测试开发实习生',
    status: 'EXPIRED',
    appliedAt: '2026-11-05',
    updatedAt: '2026-12-05',
    note: '超过 30 天无状态流转，按规则自动过期',
  },
]

export const demoPosts: DemoPost[] = [
  {
    id: 'POST-DEMO-01',
    company: '示例科技',
    position: 'Java 后端开发实习生',
    round: '技术二面',
    summary: '重点是 JVM 内存模型与 Spring 事务传播，追问了索引失效的三种场景。',
    publishedAt: '2026-12-15',
    sourceUrl: 'https://example.com/posts/POST-DEMO-01',
  },
  {
    id: 'POST-DEMO-02',
    company: '示例数据',
    position: '数据分析实习生',
    round: '技术一面',
    summary: '手写 SQL 分组取 TopN，问了窗口函数与 A/B 实验的显著性判断。',
    publishedAt: '2026-12-14',
    sourceUrl: 'https://example.com/posts/POST-DEMO-02',
  },
  {
    id: 'POST-DEMO-03',
    company: '示例智能',
    position: '嵌入式软件实习生',
    round: 'HR 面',
    summary: '围绕项目里的中断优先级与低功耗设计展开，反问环节问了培养路径。',
    publishedAt: '2026-12-11',
    sourceUrl: 'https://example.com/posts/POST-DEMO-03',
  },
]

export const demoInterviews: DemoInterview[] = [
  {
    id: 'INT-DEMO-01',
    company: '示例数据',
    position: '数据分析实习生',
    scheduledAt: '2026-12-19 14:00',
    mode: '视频面试 · 45 分钟',
    reminded: true,
  },
  {
    id: 'INT-DEMO-02',
    company: '示例智能',
    position: '嵌入式软件实习生',
    scheduledAt: '2026-12-21 10:30',
    mode: '现场面试 · 上海',
    reminded: false,
  },
]

export interface DashboardSummary {
  total: number
  active: number
  interviewing: number
  offers: number
  expired: number
  /** 各状态条数与占比，占比按总数现算并保留一位小数。 */
  byStatus: { status: ApplicationStatus; label: string; count: number; percent: number }[]
}

/**
 * 百分比分配：先按 0.1% 为单位取整，再把四舍五入丢掉的小数位按余数从大到小补回去，
 * 保证各项加起来正好 100.0%。直接对每项 toFixed(1) 会出现 33.3+16.7×4=100.1 这种合计错。
 */
function allocatePercents(counts: number[], total: number): number[] {
  if (total === 0) {
    return counts.map(() => 0)
  }
  const units = 1000
  const raw = counts.map((count) => (count * units) / total)
  const allocated = raw.map((value) => Math.floor(value))
  let deficit = units - allocated.reduce((sum, value) => sum + value, 0)

  const byRemainder = raw
    .map((value, index) => ({ index, fraction: value - allocated[index] }))
    .sort((a, b) => b.fraction - a.fraction)

  let cursor = 0
  while (deficit > 0 && byRemainder.length > 0) {
    allocated[byRemainder[cursor % byRemainder.length].index] += 1
    deficit -= 1
    cursor += 1
  }

  return allocated.map((value) => value / 10)
}

/** 看板数字一律从 demoApplications 现算，改明细后汇总自动跟着变。 */
export function summarizeApplications(list: DemoApplication[]): DashboardSummary {
  const total = list.length
  const countOf = (status: ApplicationStatus) => list.filter((item) => item.status === status).length
  const counts = APPLICATION_STATUS_ORDER.map((status) => countOf(status))
  const percents = allocatePercents(counts, total)

  const byStatus = APPLICATION_STATUS_ORDER.map((status, index) => ({
    status,
    label: APPLICATION_STATUS_LABEL[status],
    count: counts[index],
    percent: percents[index],
  }))

  return {
    total,
    active: countOf('APPLIED') + countOf('WRITTEN') + countOf('INTERVIEW'),
    interviewing: countOf('INTERVIEW'),
    offers: countOf('OFFER'),
    expired: countOf('EXPIRED'),
    byStatus,
  }
}
