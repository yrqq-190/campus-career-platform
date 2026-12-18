<script setup lang="ts">
import { ElCard, ElTag } from 'element-plus'

import DemoNotice from '@/components/DemoNotice.vue'
import { demoPosts } from '@/mock/demo'

/**
 * 面经广场（MVP2-FE-1 路由 /posts，MVP2-FE-4 演示数据标注）。
 *
 * T17 的面经发布与列表后端未落地，这里先用演示数据把列表画出来。
 * 每张卡片的 sourceUrl 就是 T17 幂等键 (student_id, source_url) 里的那一半，
 * 展示它是为了让验收时能直接看到「同一学生同一链接不重复发布」针对的是什么。
 */
</script>

<template>
  <section class="page">
    <header class="page-head">
      <div class="page-head-text">
        <h2>面经广场</h2>
        <p class="page-sub">
          面经发布与列表。同一个学生对同一个职位链接只保留一条记录，重复发布按幂等键合并。
        </p>
      </div>
    </header>

    <DemoNotice :endpoints="['POST /api/v1/posts', 'GET /api/v1/posts']" />

    <div class="post-list">
      <ElCard
        v-for="post in demoPosts"
        :key="post.id"
        shadow="never"
        class="post-card"
      >
        <template #header>
          <div class="post-head">
            <div class="post-title-row">
              <span class="post-title">{{ post.company }} · {{ post.position }}</span>
              <ElTag
                type="warning"
                effect="plain"
                size="small"
              >
                演示数据
              </ElTag>
            </div>
            <span class="post-time">{{ post.publishedAt }}</span>
          </div>
        </template>

        <div class="post-body">
          <ElTag
            type="info"
            effect="plain"
            size="small"
            class="round-tag"
          >
            {{ post.round }}
          </ElTag>
          <p class="post-summary">
            {{ post.summary }}
          </p>
          <p class="post-source">
            来源链接：<code>{{ post.sourceUrl }}</code>
          </p>
        </div>
      </ElCard>
    </div>

    <p class="footnote">
      以上 {{ demoPosts.length }} 条全部为演示数据，公司名与链接均为虚构。
    </p>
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
.post-list {
  display: flex;
  flex-direction: column;
  gap: 14px;
}
.post-head {
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 12px;
}
.post-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}
.post-title {
  font-weight: 600;
  color: #303133;
}
.post-time {
  flex-shrink: 0;
  font-size: 12px;
  color: #909399;
}
.post-body {
  display: flex;
  flex-direction: column;
  gap: 8px;
}
.round-tag {
  align-self: flex-start;
}
.post-summary {
  margin: 0;
  font-size: 14px;
  line-height: 1.9;
  color: #606266;
}
.post-source {
  margin: 0;
  font-size: 12px;
  color: #909399;
  word-break: break-all;
}
.footnote {
  margin: 0;
  font-size: 12px;
  color: #909399;
}
</style>
