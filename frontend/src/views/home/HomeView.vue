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
        <span class="card-title">身份与请求层</span>
      </template>

      <ElAlert
        title="简历档案 / 求职画像 / 推荐岗位三页已接真实接口；面试提醒、投递记录、面经广场、数据看板四页的后端尚未实现，页面标注为演示数据。"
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

      <div class="quick-nav">
        <span class="label">快捷入口</span>
        <RouterLink to="/resume">
          <ElButton>简历档案</ElButton>
        </RouterLink>
        <RouterLink to="/profile">
          <ElButton>求职画像</ElButton>
        </RouterLink>
        <RouterLink to="/jobs">
          <ElButton>推荐岗位</ElButton>
        </RouterLink>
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
.quick-nav {
  display: flex;
  align-items: center;
  gap: 12px;
  margin-top: 16px;
  flex-wrap: wrap;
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
