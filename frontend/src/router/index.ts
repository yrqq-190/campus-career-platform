import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

/**
 * 7 条业务路由对应 MVP2-FE-1 列出的页面：/resume /profile /jobs /interview
 * /applications /posts /dashboard。
 *
 * 后四个（面试提醒、投递、面经、看板）的后端接口在 MVP2 尚未落地，
 * T20a 先保证路由与页面壳子存在、无白屏；数据兜底与「演示数据」标注属 T20b。
 * 所有页面都写成懒加载，首屏不会因为多出六个页面而变重。
 */
const routes: RouteRecordRaw[] = [
  {
    path: '/',
    name: 'home',
    component: () => import('@/views/home/HomeView.vue'),
  },
  {
    path: '/resume',
    name: 'resume',
    component: () => import('@/views/resume/ResumeView.vue'),
  },
  {
    path: '/profile',
    name: 'profile',
    component: () => import('@/views/profile/ProfileView.vue'),
  },
  {
    path: '/jobs',
    name: 'jobs',
    component: () => import('@/views/jobs/JobsView.vue'),
  },
  {
    path: '/interview',
    name: 'interview',
    component: () => import('@/views/mock/MockPageView.vue'),
    meta: {
      title: '面试提醒',
      description: '投递状态流转到面试后自动生成的提醒清单，含一次性与周期提醒。',
      plannedBy: 'T20b',
    },
  },
  {
    path: '/applications',
    name: 'applications',
    component: () => import('@/views/mock/MockPageView.vue'),
    meta: {
      title: '投递记录',
      description: '投递创建、状态流转与自动过期的时间线视图。',
      plannedBy: 'T20b',
    },
  },
  {
    path: '/posts',
    name: 'posts',
    component: () => import('@/views/mock/MockPageView.vue'),
    meta: {
      title: '面经广场',
      description: '面经发布与列表，含同一学生同一职位链接的幂等去重。',
      plannedBy: 'T20b',
    },
  },
  {
    path: '/dashboard',
    name: 'dashboard',
    component: () => import('@/views/mock/MockPageView.vue'),
    meta: {
      title: '数据看板',
      description: '投递、面试、offer 的聚合统计。',
      plannedBy: 'T20b',
    },
  },
  {
    // 输错地址时回首页，避免干净环境验收时出现空白页
    path: '/:pathMatch(.*)*',
    redirect: '/',
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

export default router
