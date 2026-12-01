<script setup lang="ts">
import { ElConfigProvider } from 'element-plus'
</script>

<template>
  <ElConfigProvider>
    <div class="app-shell">
      <header class="app-header">
        <div class="app-brand">
          校园求职发展平台
        </div>
        <div class="app-subtitle">
          MVP1 · 前端工程骨架（Issue #143）
        </div>
      </header>
      <main class="app-main">
        <RouterView />
      </main>
    </div>
  </ElConfigProvider>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: #f7f8fa;
}
.app-header {
  padding: 18px 24px;
  background: #ffffff;
  border-bottom: 1px solid #e4e7ed;
  display: flex;
  align-items: baseline;
  gap: 12px;
}
.app-brand {
  font-size: 18px;
  font-weight: 600;
  color: #1f2d3d;
}
.app-subtitle {
  font-size: 13px;
  color: #909399;
}
.app-main {
  flex: 1;
  padding: 24px;
}
</style>
