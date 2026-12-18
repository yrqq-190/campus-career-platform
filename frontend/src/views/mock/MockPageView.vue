<script setup lang="ts">
import { ElAlert, ElTag } from 'element-plus'
import { computed } from 'vue'
import { useRoute } from 'vue-router'

/**
 * 后端尚未实现的三页共用占位（投递 / 面经 / 看板）。
 *
 * MVP2-FE-1 要求这 7 条路由在干净环境里全部可达、无白屏，所以 T20a 先保证路由与
 * 页面壳子存在；真正的「演示数据」兜底与可见标注属 T20b。
 * 这里提前把「演示数据」角标挂上，避免后续验收时出现没人认领的空白页。
 */
const route = useRoute()

const title = computed(() => String(route.meta.title ?? '未命名页面'))
const description = computed(() => String(route.meta.description ?? ''))
const plannedBy = computed(() => String(route.meta.plannedBy ?? 'T20b'))
</script>

<template>
  <section class="page">
    <header class="page-head">
      <h2>{{ title }}</h2>
      <p
        v-if="description"
        class="page-sub"
      >
        {{ description }}
      </p>
    </header>

    <ElAlert
      title="本页展示的是演示数据"
      type="warning"
      :closable="false"
      show-icon
    >
      <template #default>
        <p class="alert-body">
          该模块的后端接口在 MVP2 尚未落地，页面内容不是实测结果，不能当作验收截图使用。
          完整的数据兜底与「演示数据」标注在 <code>{{ plannedBy }}</code> 中实现，当前只保证路由可达、无白屏。
        </p>
      </template>
    </ElAlert>

    <div class="placeholder-card">
      <div class="placeholder-head">
        <span class="placeholder-title">{{ title }} · 页面骨架</span>
        <ElTag
          type="warning"
          effect="plain"
        >
          演示数据
        </ElTag>
      </div>
      <p class="placeholder-body">
        路由 <code>{{ route.path }}</code> 已注册并渲染成功。该页依赖的接口待后端补齐后接真实数据。
      </p>
    </div>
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
.alert-body {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: #606266;
}
.placeholder-card {
  border: 1px dashed #dcdfe6;
  border-radius: 6px;
  padding: 16px;
  background: #fafafa;
}
.placeholder-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 8px;
}
.placeholder-title {
  font-weight: 600;
  color: #303133;
}
.placeholder-body {
  margin: 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.8;
}
</style>
