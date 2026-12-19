<script setup lang="ts">
import { ElCard, ElTag } from 'element-plus'

import DemoNotice from '@/components/DemoNotice.vue'
import { REMINDER_STATUS_LABEL, REMINDER_STATUS_TYPE, demoInterviews } from '@/mock/demo'

/**
 * 面试提醒页（MVP2-FE-1 路由 /interview，MVP2-FE-4 演示数据标注）。
 *
 * T18a/T18b 的提醒规则与定时扫描后端未落地。这里展示提醒清单的数据形状
 * （时间、方式、提醒任务状态），状态按 spec 4.2 只有 PENDING / SENT / FAILED / CANCELLED，
 * 改期或取消后旧提醒置 CANCELLED。全部是前端常量，不代表定时任务真的跑过。
 */
</script>

<template>
  <section class="page">
    <header class="page-head">
      <div class="page-head-text">
        <h2>面试提醒</h2>
        <p class="page-sub">
          已登记面试的提醒任务清单。同一场面试的提醒按 (interview_id, node_type) 去重，
          定时扫描重复执行不会重复发送；改期或取消时旧提醒置为已取消，不删除不重插。
        </p>
      </div>
    </header>

    <DemoNotice
      :endpoints="[
        'GET /api/v1/interviews/{interviewId}/reminders',
        'PATCH /api/v1/interviews/{interviewId}',
      ]"
    />

    <ElCard
      shadow="never"
      class="section-card"
    >
      <template #header>
        <div class="card-head">
          <span class="card-title">待处理提醒</span>
          <span class="count">{{ demoInterviews.length }} 场</span>
        </div>
      </template>

      <div class="reminder-list">
        <div
          v-for="interview in demoInterviews"
          :key="interview.id"
          class="reminder"
        >
          <div class="reminder-main">
            <span class="reminder-title">{{ interview.company }} · {{ interview.position }}</span>
            <span class="reminder-time">{{ interview.scheduledAt }}</span>
            <span class="reminder-mode">{{ interview.mode }}</span>
          </div>
          <ElTag
            :type="REMINDER_STATUS_TYPE[interview.reminderStatus]"
            effect="plain"
            size="small"
          >
            {{ REMINDER_STATUS_LABEL[interview.reminderStatus] }}
          </ElTag>
        </div>
      </div>

      <p class="footnote">
        以上 {{ demoInterviews.length }} 条全部为演示数据，提醒状态不代表定时任务真实执行结果。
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
.reminder-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}
.reminder {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  padding: 12px 14px;
  border: 1px solid #ebeef5;
  border-radius: 6px;
  background: #fafafa;
}
.reminder-main {
  display: flex;
  flex-direction: column;
  gap: 4px;
}
.reminder-title {
  font-weight: 600;
  color: #303133;
}
.reminder-time {
  font-size: 14px;
  color: #409eff;
}
.reminder-mode {
  font-size: 13px;
  color: #909399;
}
.footnote {
  margin: 16px 0 0;
  font-size: 12px;
  color: #909399;
}
</style>
