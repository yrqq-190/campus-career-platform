<script setup lang="ts">
import { ElAlert } from 'element-plus'

/**
 * 「演示数据」标注（MVP2-FE-4）。
 *
 * 所有后端未实现的页面必须在首屏就能看到这个标记，不能只在角落里放个小字：
 * 验收时如果截图被当成实测结果引用，责任会落到我们自己身上。
 */
withDefaults(
  defineProps<{
    /** 该页依赖但尚未实现的后端接口，写清楚便于后续接手。 */
    endpoints?: string[]
  }>(),
  { endpoints: () => [] },
)
</script>

<template>
  <ElAlert
    title="本页展示的是演示数据"
    type="warning"
    :closable="false"
    show-icon
    class="demo-notice"
  >
    <template #default>
      <p class="demo-body">
        后端接口在 MVP2 尚未落地，页面内容来自前端内置的演示数据，不是接口返回，
        <strong>不能作为验收截图或实测证据</strong>。
      </p>
      <p
        v-if="endpoints.length"
        class="demo-body"
      >
        待接入：
        <code
          v-for="endpoint in endpoints"
          :key="endpoint"
          class="demo-endpoint"
        >{{ endpoint }}</code>
      </p>
    </template>
  </ElAlert>
</template>

<style scoped>
.demo-notice {
  margin-bottom: 8px;
}
.demo-body {
  margin: 6px 0 0;
  font-size: 13px;
  line-height: 1.8;
  color: #606266;
}
.demo-endpoint {
  display: inline-block;
  margin-right: 8px;
  padding: 1px 6px;
  background: #f4f4f5;
  border-radius: 3px;
  font-size: 12px;
}
</style>
