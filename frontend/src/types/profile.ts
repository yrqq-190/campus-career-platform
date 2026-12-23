/**
 * M2 读取当前画像（architecture 4.2.4）的 data 段。
 *
 * 尚未生成时是 200 + `data: null`（同 4.1.3 的空态约定）。
 */
export interface ProfileView {
  directions: DirectionView[] | null
  cities: string[] | null
  industries: string[] | null
  /**
   * 两种形态：正常时是短板数组，画像没有技能标签时是降级标记对象。
   * 降级标记不是错误码，页面照常展示，只是不画短板。
   */
  skillGaps: SkillGapView[] | SkillGapMissing | null
}

export interface DirectionView {
  name: string
  reason: string
}

export interface SkillGapView {
  skill: string
  reason: string
}

export interface SkillGapMissing {
  status: 'PROFILE_SKILL_MISSING'
}

export const PROFILE_SKILL_MISSING = 'PROFILE_SKILL_MISSING'

/** 降级标记是对象，短板列表是数组；用一个判断区分两种形态。 */
export function isSkillGapMissing(
  value: ProfileView['skillGaps'],
): value is SkillGapMissing {
  return !!value && !Array.isArray(value) && value.status === PROFILE_SKILL_MISSING
}

/**
 * 霍兰德六维代号，与后端 HollandDimension 枚举名一致（architecture 4.2.3 的 scores 键）。
 */
export const HOLLAND_DIMENSIONS = [
  { key: 'R', label: '现实型' },
  { key: 'I', label: '研究型' },
  { key: 'A', label: '艺术型' },
  { key: 'S', label: '社会型' },
  { key: 'E', label: '企业型' },
  { key: 'C', label: '常规型' },
] as const

export type HollandScores = Partial<Record<(typeof HOLLAND_DIMENSIONS)[number]['key'], number>>
