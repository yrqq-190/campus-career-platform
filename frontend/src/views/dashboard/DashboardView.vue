<script setup lang="ts">
import { ElButton, ElCard, ElEmpty, ElTag } from 'element-plus'
import { computed } from 'vue'

import { getDashboard } from '@/api/dashboard'
import StateNotice from '@/components/StateNotice.vue'
import { useRequest } from '@/composables/useRequest'
import type { DashboardSectionView } from '@/api/dashboard'

/**
 * 数据看板（MVP2-FE-1 路由 /dashboard）：T19 落地后改接 GET /api/v1/dashboard 真数据，
 * 不再挂「演示数据」角标（第 14 周分工 12-25 收尾清单第 2 项）。
 *
 * 四分区状态由后端按数据源分别给出：OK / EMPTY / FAILED；FAILED 带 retryable=true，
 * 页面提供重试入口，不把空态与失败态混为一谈，也不编造兜底数字。
 */
const { data, error, loading, run } = useRequest(getDashboard)

const sections = computed(() => data.value?.sections ?? [])
const renderedAt = computed(() => data.value?.renderedAt ?? '')

function statusType(status: string): 'success' | 'info' | 'danger' {
  if (status === 'OK') return 'success'
  if (status === 'FAILED') return 'danger'
  return 'info'
}

function summaryLines(section: DashboardSectionView): string[] {
  const d = section.data
  if (!d) return []
  if (section.section === 'applications') {
    const funnel = d.funnel as Record<string, number> | undefined
    const highlights = d.highlights as string[] | undefined
    const lines: string[] = funnel
      ? [`已投递 ${funnel.applied ?? 0} · 已查看 ${funnel.viewed ?? 0} · 约面中 ${funnel.interviewing ?? 0} · 已结束 ${funnel.closed ?? 0}`]
      : []
    return highlights ? [...lines, ...highlights] : lines
  }
  if (section.section === 'profile') {
    const profile = d.profile as { directions?: { name: string }[] } | null
    const lines: string[] = []
    if (d.resumeStatus) lines.push(`简历状态：${String(d.resumeStatus)}`)
    if (profile?.directions?.length) {
      lines.push(`推荐方向：${profile.directions.map((item) => item.name).join('、')}`)
    }
    return lines
  }
  if (section.section === 'reviews') {
    return [`已收录面经 ${String(d.count ?? 0)} 条`]
  }
  return [`记录数：${String(d.count ?? 0)}`]
}
</script>

<template>
  <section class="page">
    <header class="page-head">
      <div class="page-head-text">
        <h2>数据看板</h2>
        <p class="page-sub">
          数据来自 <code>GET /api/v1/dashboard</code>，按求职画像、意向清单、面试安排、复盘记录四个分区聚合；
          单分区为空或加载失败不影响其他分区。
          <span v-if="renderedAt">聚合时间：{{ renderedAt }}</span>
        </p>
      </div>
      <ElButton
        size="small"
        :loading="loading"
        @click="run"
      >
        重新拉取
      </ElButton>
    </header>

    <StateNotice
      :loading="loading"
      :error="error"
      :empty="sections.length === 0"
      empty-title="看板暂未返回分区"
      empty-desc="后端返回了空分区列表，请稍后重新拉取。"
      @retry="run"
    >
      <div class="section-grid">
        <ElCard
          v-for="section in sections"
          :key="section.section"
          shadow="never"
          class="section-card"
        >
          <template #header>
            <div class="card-head">
              <span class="card-title">{{ section.title }}</span>
              <ElTag :type="statusType(section.status)">
                {{ section.status }}
              </ElTag>
            </div>
          </template>

          <ElEmpty
            v-if="section.status === 'EMPTY'"
            description="该分区暂无数据"
            :image-size="60"
          />

          <div
            v-else-if="section.status === 'FAILED'"
            class="failed-block"
          >
            <p>该分区源数据加载失败，其余分区不受影响。</p>
            <ElButton
              v-if="section.retryable"
              size="small"
              @click="run"
            >
              重试
            </ElButton>
          </div>

          <div
            v-else
            class="lines"
          >
            <p
              v-for="line in summaryLines(section)"
              :key="line"
              class="line"
            >
              {{ line }}
            </p>
          </div>
        </ElCard>
      </div>
    </StateNotice>
  </section>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}
.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
}
.page-head h2 {
  margin: 0 0 6px;
  font-size: 20px;
  font-weight: 600;
}
.page-sub {
  margin: 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.7;
}
.section-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(260px, 1fr));
  gap: 14px;
}
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.card-title {
  font-weight: 600;
}
.failed-block {
  font-size: 13px;
  color: #606266;
  line-height: 1.8;
}
.failed-block p {
  margin: 0 0 8px;
}
.lines {
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.line {
  margin: 0;
  font-size: 13px;
  color: #606266;
  line-height: 1.7;
}
</style>
