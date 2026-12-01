<script setup lang="ts">
import { ElAlert, ElButton, ElCard, ElInput, ElTag } from 'element-plus'
import { computed, ref } from 'vue'

import { useIdentityStore } from '@/stores/identity'

const identity = useIdentityStore()
const draft = ref(identity.studentId)
const currentLabel = computed(() => identity.studentId || '未设置')

function saveIdentity(): void {
  identity.setStudentId(draft.value.trim())
}
</script>

<template>
  <section class="home">
    <ElCard
      shadow="never"
      class="home-card"
    >
      <template #header>
        <span class="card-title">前端脚手架已就绪</span>
      </template>

      <ElAlert
        title="本页只验证工程与请求层，业务页面（M1 上传、M2 问卷）在后续 Issue 中实现。"
        type="info"
        :closable="false"
        show-icon
      />

      <div class="identity-row">
        <span class="label">演示身份头 X-Student-Id</span>
        <ElTag
          :type="identity.studentId ? 'success' : 'info'"
          effect="plain"
        >
          {{ currentLabel }}
        </ElTag>
      </div>

      <div class="identity-form">
        <ElInput
          v-model="draft"
          placeholder="例如 stu_demo_001"
          clearable
        />
        <ElButton
          type="primary"
          @click="saveIdentity"
        >
          写入请求层
        </ElButton>
      </div>

      <p class="hint">
        写入后由 <code>src/api/http.ts</code> 的请求拦截器统一注入 <code>X-Student-Id</code>；
        开发期 <code>/api</code> 由 vite 代理转发到后端（同源，无 CORS 预检），组件内不直接调用 axios。
      </p>
    </ElCard>
  </section>
</template>

<style scoped>
.home-card {
  max-width: 720px;
}
.card-title {
  font-weight: 600;
}
.identity-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin: 20px 0 12px;
}
.label {
  font-size: 14px;
  color: #606266;
}
.identity-form {
  display: flex;
  gap: 12px;
  max-width: 480px;
}
.hint {
  margin-top: 16px;
  font-size: 13px;
  color: #909399;
  line-height: 1.7;
}
</style>
