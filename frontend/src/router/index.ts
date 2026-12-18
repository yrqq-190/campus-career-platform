import { createRouter, createWebHistory } from 'vue-router'
import type { RouteRecordRaw } from 'vue-router'

/**
 * 7 条业务路由对应 MVP2-FE-1 列出的页面：/resume /profile /jobs /interview
 * /applications /posts /dashboard。
 *
 * 后四个（面试提醒、投递、面经、看板）的后端接口在 MVP2 尚未落地：
 * T20a 先保证路由与页面壳子存在，T20b 补上演示数据与「演示数据」标注，
 * 所以它们现在是有内容、可交互、但明确标了不是实测的页面。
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
    component: () => import('@/views/interview/InterviewView.vue'),
  },
  {
    path: '/applications',
    name: 'applications',
    component: () => import('@/views/applications/ApplicationsView.vue'),
  },
  {
    path: '/posts',
    name: 'posts',
    component: () => import('@/views/posts/PostsView.vue'),
  },
  {
    path: '/dashboard',
    name: 'dashboard',
    component: () => import('@/views/dashboard/DashboardView.vue'),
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
