<script setup lang="ts">
import {
  ElButton,
  ElCard,
  ElDescriptions,
  ElDescriptionsItem,
  ElDivider,
  ElTag,
} from 'element-plus'
import { computed } from 'vue'

import { getCurrentResume } from '@/api/resume'
import StateNotice from '@/components/StateNotice.vue'
import { useRequest } from '@/composables/useRequest'

/**
 * 简历档案页（MVP2-FE-1 路由 /resume，MVP2-FE-3 真实数据）。
 *
 * 只读：读取 M1 已确认档案。后端 education / projects / internships 是 Map 列表，
 * 键名随解析结果浮动，所以这里按键值对通用渲染，只把常见键翻成中文，不硬编码结构。
 */
const { data, error, loading, run } = useRequest(getCurrentResume)

const resume = computed(() => data.value)
const isEmpty = computed(() => !loading.value && !error.value && data.value === null)

const skills = computed(() => resume.value?.skills ?? [])
const education = computed(() => resume.value?.education ?? [])
const projects = computed(() => resume.value?.projects ?? [])
const internships = computed(() => resume.value?.internships ?? [])

const FIELD_LABELS: Record<string, string> = {
  school: '学校',
  major: '专业',
  degree: '学历',
  name: '名称',
  title: '标题',
  company: '公司',
  position: '职位',
  role: '角色',
  description: '描述',
  start: '开始',
  end: '结束',
  startDate: '开始',
  endDate: '结束',
  period: '时间',
}

function formatValue(value: unknown): string {
  if (value === null || value === undefined || value === '') {
    return '—'
  }
  if (Array.isArray(value)) {
    return value.map((item) => formatValue(item)).join('、')
  }
  if (typeof value === 'object') {
    return JSON.stringify(value)
  }
  return String(value)
}

function entriesOf(record: Record<string, unknown>): { label: string; value: string }[] {
  return Object.entries(record).map(([key, value]) => ({
    label: FIELD_LABELS[key] ?? key,
    value: formatValue(value),
  }))
}
</script>

<template>
  <section class="page">
    <header class="page-head">
      <div class="page-head-text">
        <h2>简历档案</h2>
        <p class="page-sub">
          数据来自 <code>GET /api/v1/resumes/current</code>。只展示已确认内容：未确认的暂存结果后端不对其它模块开放。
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
      empty-title="尚未上传简历"
      empty-desc="当前演示身份没有已确认档案。上传与确认走 M1 解析流程，本页只做读取展示；确认完成后回到本页即可看到内容。"
      @retry="run"
    >
      <ElCard
        shadow="never"
        class="section-card"
      >
        <template #header>
          <div class="card-head">
            <span class="card-title">档案概览</span>
            <ElTag
              type="success"
              effect="plain"
            >
              {{ resume?.status ?? 'UNKNOWN' }}
            </ElTag>
          </div>
        </template>

        <ElDescriptions
          :column="2"
          border
        >
          <ElDescriptionsItem label="档案状态">
            {{ resume?.status ?? '—' }}
          </ElDescriptionsItem>
          <ElDescriptionsItem label="确认时间">
            {{ resume?.confirmedAt || '—' }}
          </ElDescriptionsItem>
        </ElDescriptions>
      </ElCard>

      <ElCard
        shadow="never"
        class="section-card"
      >
        <template #header>
          <div class="card-head">
            <span class="card-title">技能</span>
            <span class="count">{{ skills.length }} 项</span>
          </div>
        </template>

        <div
          v-if="skills.length"
          class="tag-row"
        >
          <ElTag
            v-for="skill in skills"
            :key="skill"
            effect="plain"
          >
            {{ skill }}
          </ElTag>
        </div>
        <p
          v-else
          class="muted"
        >
          后端返回的 <code>skills</code> 为空或 null，说明解析结果里没有识别到技能标签。
        </p>
      </ElCard>

      <ElCard
        shadow="never"
        class="section-card"
      >
        <template #header>
          <div class="card-head">
            <span class="card-title">结构化经历</span>
            <span class="count">教育 {{ education.length }} · 项目 {{ projects.length }} · 实习 {{ internships.length }}</span>
          </div>
        </template>

        <ElDivider content-position="left">
          教育经历
        </ElDivider>
        <div
          v-if="education.length"
          class="record-list"
        >
          <div
            v-for="(item, index) in education"
            :key="`edu-${index}`"
            class="record"
          >
            <div
              v-for="field in entriesOf(item)"
              :key="`edu-${index}-${field.label}`"
              class="record-row"
            >
              <span class="record-label">{{ field.label }}</span>
              <span class="record-value">{{ field.value }}</span>
            </div>
          </div>
        </div>
        <p
          v-else
          class="muted"
        >
          无教育经历条目。
        </p>

        <ElDivider content-position="left">
          项目经历
        </ElDivider>
        <div
          v-if="projects.length"
          class="record-list"
        >
          <div
            v-for="(item, index) in projects"
            :key="`proj-${index}`"
            class="record"
          >
            <div
              v-for="field in entriesOf(item)"
              :key="`proj-${index}-${field.label}`"
              class="record-row"
            >
              <span class="record-label">{{ field.label }}</span>
              <span class="record-value">{{ field.value }}</span>
            </div>
          </div>
        </div>
        <p
          v-else
          class="muted"
        >
          无项目经历条目。
        </p>

        <ElDivider content-position="left">
          实习经历
        </ElDivider>
        <div
          v-if="internships.length"
          class="record-list"
        >
          <div
            v-for="(item, index) in internships"
            :key="`intern-${index}`"
            class="record"
          >
            <div
              v-for="field in entriesOf(item)"
              :key="`intern-${index}-${field.label}`"
              class="record-row"
            >
              <span class="record-label">{{ field.label }}</span>
              <span class="record-value">{{ field.value }}</span>
            </div>
          </div>
        </div>
        <p
          v-else
          class="muted"
        >
          无实习经历条目。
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
.tag-row {
  display: flex;
  flex-wrap: wrap;
  gap: 8px;
}
.record-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.record {
  border: 1px solid #ebeef5;
  border-radius: 6px;
  padding: 12px 14px;
  background: #fafafa;
}
.record-row {
  display: flex;
  gap: 12px;
  font-size: 14px;
  line-height: 1.9;
}
.record-label {
  flex: 0 0 72px;
  color: #909399;
}
.record-value {
  flex: 1;
  color: #303133;
  word-break: break-word;
}
.muted {
  margin: 4px 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.7;
}
</style>
