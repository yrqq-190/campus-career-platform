<script setup lang="ts">
import { ElAlert, ElButton, ElCard, ElTag } from 'element-plus'
import { computed } from 'vue'

import { getRecommendations } from '@/api/jobs'
import StateNotice from '@/components/StateNotice.vue'
import { useRequest } from '@/composables/useRequest'
import { JOB_STATUS_SKILL_MISSING } from '@/types/job'
import type { JobRecommendationItem } from '@/types/job'

/**
 * 推荐岗位页（MVP2-FE-1 路由 /jobs，MVP2-FE-3 岗位卡片 + 失效外链降级）。
 *
 * 三种空/降级要分清，不能混成一句「暂无推荐」：
 * - status = PROFILE_SKILL_MISSING：画像缺技能标签，属于降级；
 * - items 为空且无 status：有技能但没命中，属于正常空结果；
 * - 外链失效（linkStatus = INVALID）：卡片保留，但不给死链，改给重检关键词。
 */
const { data, error, loading, run } = useRequest(getRecommendations)

const items = computed(() => data.value?.items ?? [])
const skillMissing = computed(() => data.value?.status === JOB_STATUS_SKILL_MISSING)
const isEmpty = computed(
  () => !loading.value && !error.value && !skillMissing.value && items.value.length === 0,
)

function isLinkBroken(linkStatus: string | undefined): boolean {
  return linkStatus === 'INVALID'
}

/** 失效文案整句拼接：模板里分段写会在标点前留下多余空格。 */
function fallbackText(job: JobRecommendationItem): string {
  if (job.retryKeyword) {
    return `原始外链已失效，可用关键词「${job.retryKeyword}」在岗位平台重新检索。`
  }
  return '原始外链已失效，后端未提供重检关键词。'
}
</script>

<template>
  <section class="page">
    <header class="page-head">
      <div class="page-head-text">
        <h2>推荐岗位</h2>
        <p class="page-sub">
          数据来自 <code>GET /api/v1/jobs/recommendations</code>。命中理由对应「命中技能：…」，
          外链失效的岗位不给死链，改用重检关键词。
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
      empty-title="本次没有命中的岗位"
      empty-desc="画像技能与岗位库都没有交集时后端返回空列表（不是错误）。可补充简历技能后重新生成画像，或稍后再看。"
      @retry="run"
    >
      <ElAlert
        v-if="skillMissing"
        title="画像里没有技能标签，推荐暂不可用"
        type="warning"
        :closable="false"
        show-icon
      >
        后端返回的降级状态是 <code>PROFILE_SKILL_MISSING</code>：简历里没有可识别的技能，
        无法做匹配。这属于正常降级而不是故障——补齐简历技能后重新生成画像即可。
      </ElAlert>

      <div
        v-else
        class="job-grid"
      >
        <ElCard
          v-for="job in items"
          :key="job.jobId"
          shadow="never"
          class="job-card"
        >
          <template #header>
            <div class="job-head">
              <span class="job-title">{{ job.title }}</span>
              <div class="job-tags">
                <ElTag
                  v-if="job.isDemo"
                  type="warning"
                  effect="plain"
                  size="small"
                >
                  演示岗位
                </ElTag>
                <ElTag
                  v-if="isLinkBroken(job.linkStatus)"
                  type="info"
                  effect="plain"
                  size="small"
                >
                  来源已失效
                </ElTag>
              </div>
            </div>
          </template>

          <p class="job-reason">
            {{ job.reason || '未给出命中理由' }}
          </p>
          <p class="job-id">
            岗位编号：<code>{{ job.jobId }}</code>
          </p>

          <div class="job-actions">
            <a
              v-if="!isLinkBroken(job.linkStatus) && job.sourceUrl"
              :href="job.sourceUrl"
              target="_blank"
              rel="noopener noreferrer"
              class="job-link"
            >
              查看原始岗位
            </a>
            <p
              v-else
              class="job-fallback"
            >
              {{ fallbackText(job) }}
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
.job-grid {
  display: grid;
  grid-template-columns: repeat(auto-fill, minmax(280px, 1fr));
  gap: 16px;
}
.job-card {
  display: flex;
  flex-direction: column;
}
.job-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 8px;
}
.job-title {
  font-weight: 600;
  color: #303133;
}
.job-tags {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}
.job-reason {
  margin: 0 0 8px;
  font-size: 14px;
  color: #606266;
  line-height: 1.8;
}
.job-id {
  margin: 0 0 12px;
  font-size: 12px;
  color: #909399;
}
.job-actions {
  margin-top: auto;
}
.job-link {
  font-size: 14px;
  color: #409eff;
  text-decoration: none;
}
.job-link:hover {
  text-decoration: underline;
}
.job-fallback {
  margin: 0;
  font-size: 13px;
  color: #b88230;
  line-height: 1.7;
}
</style>
