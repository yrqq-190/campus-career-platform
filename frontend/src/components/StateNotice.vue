<script setup lang="ts">
import { ElAlert, ElButton, ElEmpty, ElSkeleton, ElSkeletonItem } from 'element-plus'
import { computed } from 'vue'

import type { ApiError } from '@/types/api'

/**
 * 请求三态的统一展示：加载 / 失败（网络、4xx、5xx 分别给话术）/ 空。
 *
 * MVP2-FE-2 要求「网络错误、4xx、5xx 三态均有可见提示」，所以失败态不只是把
 * 后端 message 贴出来，还要说清是哪一类以及下一步怎么办：
 * 网络态提示检查后端与代理，4xx 给业务拒绝原因，5xx 给 requestId 便于对日志。
 */
const props = withDefaults(
  defineProps<{
    loading?: boolean
    error?: ApiError | null
    empty?: boolean
    emptyTitle?: string
    emptyDesc?: string
  }>(),
  {
    loading: false,
    error: null,
    empty: false,
    emptyTitle: '暂无数据',
    emptyDesc: '',
  },
)

const emit = defineEmits<{ retry: [] }>()

const errorTitle = computed(() => {
  const err = props.error
  if (!err) {
    return ''
  }
  if (err.kind === 'network') {
    return '网络不可达'
  }
  if (err.kind === 'server') {
    return `服务端异常（HTTP ${err.httpStatus}）`
  }
  return `请求被拒绝（HTTP ${err.httpStatus}）`
})

const errorDesc = computed(() => {
  const err = props.error
  if (!err) {
    return ''
  }
  const parts: string[] = []
  if (err.kind === 'network') {
    parts.push('后端未启动，或 /api 代理目标不是 http://localhost:8080。')
    parts.push(`原始信息：${err.message}`)
  } else {
    parts.push(`${err.code}：${err.message}`)
  }
  if (err.requestId) {
    parts.push(`requestId：${err.requestId}`)
  }
  return parts.join(' ')
})
</script>

<template>
  <div
    v-if="loading"
    class="state-block"
  >
    <ElSkeleton
      :rows="4"
      animated
    >
      <template #template>
        <ElSkeletonItem
          variant="text"
          style="width: 40%"
        />
        <ElSkeletonItem
          variant="text"
          style="width: 80%"
        />
        <ElSkeletonItem
          variant="text"
          style="width: 65%"
        />
      </template>
    </ElSkeleton>
  </div>

  <ElAlert
    v-else-if="error"
    :title="errorTitle"
    type="error"
    :closable="false"
    show-icon
    class="state-block"
  >
    <template #default>
      <p class="alert-desc">
        {{ errorDesc }}
      </p>
      <ElButton
        size="small"
        @click="emit('retry')"
      >
        重试
      </ElButton>
    </template>
  </ElAlert>

  <ElEmpty
    v-else-if="empty"
    :description="emptyTitle"
    class="state-block"
  >
    <p
      v-if="emptyDesc"
      class="empty-desc"
    >
      {{ emptyDesc }}
    </p>
  </ElEmpty>

  <slot v-else />
</template>

<style scoped>
.state-block {
  margin: 8px 0 16px;
}
.alert-desc {
  margin: 6px 0 8px;
  font-size: 13px;
  line-height: 1.8;
  color: #606266;
  word-break: break-word;
}
.empty-desc {
  margin: 0;
  font-size: 13px;
  color: #909399;
  line-height: 1.7;
}
</style>
