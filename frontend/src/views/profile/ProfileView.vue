<script setup lang="ts">
import { ElAlert, ElButton, ElCard, ElDivider, ElTag } from 'element-plus'
import { computed } from 'vue'

import { getProfile } from '@/api/profile'
import RadarChart from '@/components/RadarChart.vue'
import StateNotice from '@/components/StateNotice.vue'
import { useRequest } from '@/composables/useRequest'
import { useHollandStore } from '@/stores/holland'
import { isSkillGapMissing } from '@/types/profile'
import type { HollandScores, ProfileView } from '@/types/profile'

/**
 * 求职画像页（MVP2-FE-1 路由 /profile，MVP2-FE-3 真实数据 + 六维雷达）。
 *
 * 雷达的取数顺序见 stores/holland.ts 的注释：接口一旦返回 scores 就用接口的，
 * 否则退回本会话缓存；都没有时明确说明，不用随机值把图填满。
 */
type ProfileWithScores = ProfileView & { scores?: HollandScores }

const holland = useHollandStore()
const { data, error, loading, run } = useRequest(getProfile)

const profile = computed(() => data.value)
const isEmpty = computed(() => !loading.value && !error.value && data.value === null)

const directions = computed(() => profile.value?.directions ?? [])
const cities = computed(() => profile.value?.cities ?? [])
const industries = computed(() => profile.value?.industries ?? [])

const gapsMissing = computed(() => isSkillGapMissing(profile.value?.skillGaps ?? null))
const skillGaps = computed(() => {
  const value = profile.value?.skillGaps
  if (!value || isSkillGapMissing(value)) {
    return []
  }
  return value
})

const radarScores = computed<HollandScores>(() => {
  const live = (data.value as ProfileWithScores | null)?.scores
  if (live && Object.keys(live).length > 0) {
    return live
  }
  return holland.scores
})
const hasRadar = computed(() => Object.keys(radarScores.value).length > 0)
</script>

<template>
  <section class="page">
    <header class="page-head">
      <div class="page-head-text">
        <h2>求职画像</h2>
        <p class="page-sub">
          数据来自 <code>GET /api/v1/holland/profile</code>。方向、城市、行业、短板都是问卷结果的固化视图。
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
      :empty="isEmpty"
      empty-title="尚未生成画像"
      empty-desc="当前演示身份还没有画像。画像由霍兰德问卷提交后生成（M2 问卷流程），本页只读；生成后回到本页刷新即可。"
      @retry="run"
    >
      <ElCard
        shadow="never"
        class="section-card"
      >
        <template #header>
          <div class="card-head">
            <span class="card-title">霍兰德六维分布</span>
            <ElTag
              :type="hasRadar ? 'success' : 'info'"
              effect="plain"
            >
              {{ hasRadar ? '有真实分数' : '无分数数据' }}
            </ElTag>
          </div>
        </template>

        <RadarChart
          v-if="hasRadar"
          :scores="radarScores"
        />
        <ElAlert
          v-else
          title="六维分数未取到，本图暂不绘制"
          type="info"
          :closable="false"
          show-icon
        >
          <template #default>
            <p class="alert-body">
              当前只读端点 <code>GET /api/v1/holland/profile</code> 不返回 <code>scores</code>，
              六维分数只在 <code>POST /api/v1/holland/submissions</code>（提交问卷）的响应里。
              本会话还没有提交过问卷，因此没有可画的真实分数——这里不填充占位数据。
            </p>
            <p class="alert-body">
              提交一次问卷调查后，本页会自动沿用那份分数（缓存在 <code>src/stores/holland.ts</code>）；
              若后端后续在画像端点补上 <code>scores</code>，本页无需改动即可直接显示。
            </p>
          </template>
        </ElAlert>
      </ElCard>

      <ElCard
        shadow="never"
        class="section-card"
      >
        <template #header>
          <div class="card-head">
            <span class="card-title">推荐方向</span>
            <span class="count">{{ directions.length }} 个</span>
          </div>
        </template>

        <div
          v-if="directions.length"
          class="direction-list"
        >
          <div
            v-for="direction in directions"
            :key="direction.name"
            class="direction"
          >
            <span class="direction-name">{{ direction.name }}</span>
            <span class="direction-reason">{{ direction.reason }}</span>
          </div>
        </div>
        <p
          v-else
          class="muted"
        >
          后端未返回推荐方向。
        </p>
      </ElCard>

      <ElCard
        shadow="never"
        class="section-card"
      >
        <template #header>
          <div class="card-head">
            <span class="card-title">意向偏好</span>
          </div>
        </template>

        <ElDivider content-position="left">
          城市
        </ElDivider>
        <div
          v-if="cities.length"
          class="tag-row"
        >
          <ElTag
            v-for="city in cities"
            :key="city"
            effect="plain"
          >
            {{ city }}
          </ElTag>
        </div>
        <p
          v-else
          class="muted"
        >
          未设置城市偏好。
        </p>

        <ElDivider content-position="left">
          行业
        </ElDivider>
        <div
          v-if="industries.length"
          class="tag-row"
        >
          <ElTag
            v-for="industry in industries"
            :key="industry"
            effect="plain"
          >
            {{ industry }}
          </ElTag>
        </div>
        <p
          v-else
          class="muted"
        >
          未设置行业偏好。
        </p>
      </ElCard>

      <ElCard
        shadow="never"
        class="section-card"
      >
        <template #header>
          <div class="card-head">
            <span class="card-title">技能短板</span>
            <ElTag
              v-if="gapsMissing"
              type="warning"
              effect="plain"
            >
              PROFILE_SKILL_MISSING
            </ElTag>
          </div>
        </template>

        <ElAlert
          v-if="gapsMissing"
          title="画像里没有技能标签，短板无法计算"
          type="warning"
          :closable="false"
          show-icon
        >
          这是后端约定的降级状态（不是错误）：简历里没有可识别的技能时，短板列表返回降级标记。
          补齐简历技能后重新生成画像即可。
        </ElAlert>
        <div
          v-else-if="skillGaps.length"
          class="gap-list"
        >
          <div
            v-for="gap in skillGaps"
            :key="gap.skill"
            class="gap"
          >
            <span class="gap-name">{{ gap.skill }}</span>
            <span class="gap-reason">{{ gap.reason }}</span>
          </div>
        </div>
        <p
          v-else
          class="muted"
        >
          后端未返回短板条目。
        </p>
      </ElCard>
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
  gap: 16px;
}
.page-head-text h2 {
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
.section-card {
  margin-bottom: 4px;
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
.alert-body {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: #606266;
}
.direction-list,
.gap-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.direction,
.gap {
  display: flex;
  flex-direction: column;
  gap: 4px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 12px 14px;
  background: #fafafa;
}
.direction-name,
.gap-name {
  font-weight: 600;
  color: #303133;
}
.direction-reason,
.gap-reason {
  font-size: 13px;
  color: #606266;
  line-height: 1.7;
}
.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.muted {
  margin: 4px 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.7;
}
</style>
