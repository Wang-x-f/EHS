import { createRouter, createWebHashHistory } from 'vue-router'
import { useAppStore } from '@/stores/app'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/dashboard' },
    { path: '/login', name: 'login', component: () => import('@/views/LoginView.vue'), meta: { title: '登录' } },
    { path: '/dashboard', name: 'dashboard', component: () => import('@/views/DashboardView.vue'), meta: { title: '工作台' } },
    { path: '/todo-center', name: 'todo-center', component: () => import('@/views/TodoCenterView.vue'), meta: { title: '待办事项' } },
    { path: '/message-center', name: 'message-center', component: () => import('@/views/MessageCenterView.vue'), meta: { title: '消息中心' } },
    { path: '/audit-log', name: 'audit-log', component: () => import('@/views/AuditLogView.vue'), meta: { title: '审计日志' } },
    { path: '/monitor/screen', name: 'screen', component: () => import('@/views/ScreenView.vue'), meta: { title: '数据大屏' } },
    { path: '/:pathMatch(.*)*', name: 'module', component: () => import('@/views/ModuleView.vue'), meta: { title: '业务模块' } }
  ]
})

router.beforeEach((to) => {
  const store = useAppStore()
  if (to.path === '/login') return true
  if (!store.token) return '/login'
  const found = store.menuByRoute(to.path)
  const title = found?.item?.name || (to.name === 'dashboard' ? '工作台'
    : to.name === 'todo-center' ? '待办事项'
    : to.name === 'message-center' ? '消息中心'
    : to.name === 'audit-log' ? '审计日志' : '业务模块')
  const mod = found?.item?.code || String(to.path.split('/').pop() || '')
  store.addTab({ route: to.path, name: String(to.name || 'module'), title, module: mod })
  return true
})

export default router
