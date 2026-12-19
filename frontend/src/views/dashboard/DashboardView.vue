<script setup lang="ts">
import { ElCard, ElProgress } from 'element-plus'
import { computed } from 'vue'

import DemoNotice from '@/components/DemoNotice.vue'
import { demoApplications, summarizeApplications } from '@/mock/demo'

/**
 * 数据看板（MVP2-FE-1 路由 /dashboard，MVP2-FE-4 演示数据标注）。
 *
 * T19 的聚合接口未落地。这里所有数字都由 summarizeApplications 从 demoApplications 现算：
 * 总数、各状态条数、占比都来自同一份明细，改明细后汇总自动跟着变，
 * 不会出现「手写的汇总和列表明细对不上」这种一眼假的情况。
 */
const summary = computed(() => summarizeApplications(demoApplications))

const cards = computed(() => [
  { label: '投递总数', value: summary.value.total, hint: '全部投递记录' },
  { label: '进行中', value: summary.value.active, hint: '已投递 / 已查看 / 已约面' },
  { label: '已约面', value: summary.value.interviewing, hint: '当前处于面试环节' },
  { label: '已结束', value: summary.value.closed, hint: '终态，不再流转' },
])

/** 结束占比按「已结束 / 投递总数」算，分母为 0 时给 0 而不是 NaN。 */
const closedRate = computed(() => {
  const total = summary.value.total
  return total === 0 ? 0 : Number(((summary.value.closed / total) * 100).toFixed(1))
})
</script>

<template>
  <section class="page">
    <header class="page-head">
      <div class="page-head-text">
        <h2>数据看板</h2>
        <p class="page-sub">
          投递、面试、面经与提醒的分区聚合。看板按分区返回，单分区失败不影响其他分区；
          数字由投递明细现算，口径与投递记录页保持一致。
        </p>
      </div>
    </header>

    <DemoNotice :endpoints="['GET /api/v1/dashboard', 'GET /api/v1/dashboard/sections/{section}']" />

    <div class="stat-grid">
      <ElCard
        v-for="card in cards"
        :key="card.label"
        shadow="never"
        class="stat-card"
      >
        <p class="stat-label">
          {{ card.label }}
        </p>
        <p class="stat-value">
          {{ card.value }}
        </p>
        <p class="stat-hint">
          {{ card.hint }}
        </p>
      </ElCard>
    </div>

    <ElCard
      shadow="never"
      class="section-card"
    >
      <template #header>
        <div class="card-head">
          <span class="card-title">状态分布</span>
          <span class="count">已结束占比 {{ closedRate }}%</span>
        </div>
      </template>

      <div class="dist-list">
        <div
          v-for="item in summary.byStatus"
          :key="item.status"
          class="dist-row"
        >
          <span class="dist-label">{{ item.label }}</span>
          <ElProgress
            :percentage="item.percent"
            :stroke-width="12"
            class="dist-bar"
          />
          <span class="dist-value">{{ item.count }} 条 · {{ item.percent }}%</span>
        </div>
      </div>

      <p class="footnote">
        统计基于 {{ summary.total }} 条演示数据现算，不代表任何真实投递情况。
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
.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(200px, 1fr));
  gap: 14px;
}
.stat-label {
  margin: 0;
  font-size: 13px;
  color: #909399;
}
.stat-value {
  margin: 6px 0 4px;
  font-size: 30px;
  font-weight: 600;
  color: #1f2d3d;
  line-height: 1.1;
}
.stat-hint {
  margin: 0;
  font-size: 12px;
  color: #c0c4cc;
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
.dist-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.dist-row {
  display: grid;
  grid-template-columns: 68px 1fr 96px;
  align-items: center;
  gap: 14px;
}
.dist-label {
  font-size: 14px;
  color: #606266;
}
.dist-bar {
  margin: 0;
}
.dist-value {
  font-size: 13px;
  color: #909399;
  text-align: right;
}
.footnote {
  margin: 16px 0 0;
  font-size: 12px;
  color: #909399;
}
</style>
