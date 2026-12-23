<script setup lang="ts">
import { ElCard, ElTag, ElTimeline, ElTimelineItem } from 'element-plus'
import { computed, ref } from 'vue'

import DemoNotice from '@/components/DemoNotice.vue'
import {
  APPLICATION_STATUS_LABEL,
  APPLICATION_STATUS_ORDER,
  APPLICATION_STATUS_TYPE,
  demoApplications,
} from '@/mock/demo'
import type { ApplicationStatus } from '@/mock/demo'

/**
 * 投递记录页（MVP2-FE-1 路由 /applications，MVP2-FE-4 演示数据标注）。
 *
 * T17/T18 后端未落地前，这里用前端演示数据把时间线画出来，顶部明确标注不是实测。
 * 筛选器只按状态过滤本地数组，不触发任何请求。
 */
const activeStatus = ref<'ALL' | ApplicationStatus>('ALL')

const statusOptions = computed(() => [
  { value: 'ALL' as const, label: '全部', count: demoApplications.length },
  ...APPLICATION_STATUS_ORDER.map((status) => ({
    value: status,
    label: APPLICATION_STATUS_LABEL[status],
    count: demoApplications.filter((item) => item.status === status).length,
  })),
])

const visibleApplications = computed(() =>
  activeStatus.value === 'ALL'
    ? demoApplications
    : demoApplications.filter((item) => item.status === activeStatus.value),
)

/** 时间线按更新时间倒序：最近有动作的排在最前面。 */
const sortedApplications = computed(() =>
  [...visibleApplications.value].sort((a, b) => b.updatedAt.localeCompare(a.updatedAt)),
)

function statusType(status: ApplicationStatus): 'primary' | 'warning' | 'success' | 'info' {
  return APPLICATION_STATUS_TYPE[status]
}
</script>

<template>
  <section class="page">
    <header class="page-head">
      <div class="page-head-text">
        <h2>投递记录</h2>
        <p class="page-sub">
          投递创建与状态流转的时间线视图。状态按 spec 4.1 只有四态：已投递 → 已查看 / 已约面 → 已结束，
          已结束是终态；不允许回退到已投递或已查看。
        </p>
      </div>
    </header>

    <DemoNotice :endpoints="['GET /api/v1/applications', 'POST /api/v1/applications']" />

    <ElCard
      shadow="never"
      class="section-card"
    >
      <template #header>
        <div class="card-head">
          <span class="card-title">状态筛选</span>
          <span class="count">共 {{ visibleApplications.length }} 条</span>
        </div>
      </template>

      <div class="filter-row">
        <button
          v-for="option in statusOptions"
          :key="option.value"
          type="button"
          class="filter-chip"
          :class="{ 'is-active': activeStatus === option.value }"
          @click="activeStatus = option.value"
        >
          {{ option.label }}
          <span class="chip-count">{{ option.count }}</span>
        </button>
      </div>

      <ElTimeline class="timeline">
        <ElTimelineItem
          v-for="application in sortedApplications"
          :key="application.id"
          :type="statusType(application.status)"
          :timestamp="`更新于 ${application.updatedAt}`"
          placement="top"
        >
          <div class="record">
            <div class="record-head">
              <span class="record-title">{{ application.company }} · {{ application.position }}</span>
              <ElTag
                :type="statusType(application.status)"
                effect="plain"
                size="small"
              >
                {{ APPLICATION_STATUS_LABEL[application.status] }}
              </ElTag>
            </div>
            <p class="record-meta">
              投递于 {{ application.appliedAt }} · 记录号 {{ application.id }}
            </p>
            <p
              v-if="application.note"
              class="record-note"
            >
              {{ application.note }}
            </p>
          </div>
        </ElTimelineItem>
      </ElTimeline>

      <p class="footnote">
        以上 {{ demoApplications.length }} 条全部为演示数据，公司名与记录号均为虚构。
      </p>
    </ElCard>
  </section>
</template>

<style scoped>
.page {
  display: flex;
  flex-direction: column;
  gap: 16px;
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
.card-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}
.card-title {
  font-weight: 600;
}
.count {
  font-size: 13px;
  font-weight: 400;
  color: #909399;
}
.filter-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
  margin-bottom: 20px;
}
.filter-chip {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 4px 12px;
  border: 1px solid #dcdfe6;
  border-radius: 14px;
  background: #ffffff;
  color: #606266;
  font-size: 13px;
  cursor: pointer;
  transition: all 0.15s ease;
}
.filter-chip:hover {
  border-color: #409eff;
  color: #409eff;
}
.filter-chip.is-active {
  border-color: #409eff;
  background: #ecf5ff;
  color: #409eff;
}
.chip-count {
  font-size: 12px;
  color: #909399;
}
.filter-chip.is-active .chip-count {
  color: #409eff;
}
.timeline {
  padding-left: 4px;
}
.record {
  padding-bottom: 4px;
}
.record-head {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.record-title {
  font-weight: 600;
  color: #303133;
}
.record-meta {
  margin: 4px 0 0;
  font-size: 13px;
  color: #909399;
}
.record-note {
  margin: 6px 0 0;
  font-size: 13px;
  color: #b88230;
  line-height: 1.7;
}
.footnote {
  margin: 16px 0 0;
  font-size: 12px;
  color: #909399;
}
</style>
