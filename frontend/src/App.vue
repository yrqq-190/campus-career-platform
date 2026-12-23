<script setup lang="ts">
import { ElConfigProvider, ElMenu, ElMenuItem } from 'element-plus'
import { computed } from 'vue'
import { useRoute } from 'vue-router'

/**
 * 外壳：品牌栏 + 顶部导航 + 路由出口。
 *
 * 导航是 MVP2-FE-1「7 条路由全部可达」最直接的验证路径：验收人不必手敲地址，
 * 逐条点过去就能确认没有白屏。`default-active` 取当前 path，
 * 所以直接输 URL 进来时高亮也是对的。
 */
const route = useRoute()
const activePath = computed(() => route.path)

const navItems = [
  { path: '/', label: '首页' },
  { path: '/resume', label: '简历档案' },
  { path: '/profile', label: '求职画像' },
  { path: '/jobs', label: '推荐岗位' },
  { path: '/interview', label: '面试提醒' },
  { path: '/applications', label: '投递记录' },
  { path: '/posts', label: '面经广场' },
  { path: '/dashboard', label: '数据看板' },
]
</script>

<template>
  <ElConfigProvider>
    <div class="app-shell">
      <header class="app-header">
        <div class="app-brand-row">
          <div class="app-brand">
            校园求职发展平台
          </div>
          <div class="app-subtitle">
            MVP2 · 前端页面与请求层
          </div>
        </div>
        <ElMenu
          :default-active="activePath"
          mode="horizontal"
          router
          :ellipsis="false"
          class="app-nav"
        >
          <ElMenuItem
            v-for="item in navItems"
            :key="item.path"
            :index="item.path"
          >
            {{ item.label }}
          </ElMenuItem>
        </ElMenu>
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
  background: #ffffff;
  border-bottom: 1px solid #e4e7ed;
  padding: 14px 24px 0;
}
.app-brand-row {
  display: flex;
  align-items: baseline;
  gap: 12px;
  margin-bottom: 4px;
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
.app-nav {
  border-bottom: none;
}
.app-main {
  flex: 1;
  padding: 24px;
  max-width: 1080px;
  width: 100%;
  margin: 0 auto;
  box-sizing: border-box;
}
</style>
