import { createRouter, createWebHistory } from 'vue-router'
import { useUserStore } from '../stores/user'
import LayoutView from '../views/LayoutView.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/login', name: 'login', component: () => import('../views/LoginView.vue') },
    {
      path: '/',
      component: LayoutView,
      redirect: '/dashboard',
      children: [
        { path: 'dashboard', name: 'dashboard', component: () => import('../views/PlaceholderView.vue'), meta: { title: '首页', icon: 'HomeFilled' } },
        { path: 'schedule', name: 'schedule', component: () => import('../views/PlaceholderView.vue'), meta: { title: '日程与待办', icon: 'Calendar' } },
        { path: 'diary', name: 'diary', component: () => import('../views/PlaceholderView.vue'), meta: { title: '日记随笔', icon: 'Notebook' } },
        { path: 'expense', name: 'expense', component: () => import('../views/PlaceholderView.vue'), meta: { title: '消费记账', icon: 'Wallet' } },
        { path: 'health', name: 'health', component: () => import('../views/PlaceholderView.vue'), meta: { title: '健康打卡', icon: 'CircleCheck' } },
        { path: 'stats', name: 'stats', component: () => import('../views/PlaceholderView.vue'), meta: { title: '统计报表', icon: 'TrendCharts' } },
        { path: 'ai', name: 'ai', component: () => import('../views/AiCenterView.vue'), meta: { title: 'AI助手中心', icon: 'ChatDotRound' } },
        { path: 'profile', name: 'profile', component: () => import('../views/PlaceholderView.vue'), meta: { title: '个人设置', icon: 'User' } },
      ],
    },
  ],
})

// 路由守卫：未登录跳转登录页
router.beforeEach((to) => {
  const userStore = useUserStore()
  if (to.path !== '/login' && !userStore.token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if (to.path === '/login' && userStore.token) {
    return { path: '/' }
  }
})

export default router
