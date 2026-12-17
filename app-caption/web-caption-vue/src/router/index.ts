import { createRouter, createWebHashHistory } from 'vue-router'
import { getToken } from '@/api/http'

const router = createRouter({
  history: createWebHashHistory(),
  routes: [
    { path: '/', redirect: '/cockpit' },
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/LoginView.vue'),
    },
    { path: '/cockpit', name: 'cockpit', component: () => import('@/views/CockpitView.vue'), meta: { title: '指挥舱' } },
    { path: '/systems', name: 'systems', component: () => import('@/views/SystemsView.vue'), meta: { title: '系统中心', roles: ['OPS_ENGINEER', 'ARCHITECT', 'ADMIN'] } },
    { path: '/systems/:systemId', name: 'systemDetail', component: () => import('@/views/SystemsView.vue'), meta: { title: '系统详情', roles: ['OPS_ENGINEER', 'ARCHITECT', 'ADMIN'] } },
    { path: '/forecast', name: 'forecast', component: () => import('@/views/ForecastView.vue'), meta: { title: '推演预警', roles: ['ARCHITECT', 'ADMIN'] } },
    { path: '/config', name: 'config', component: () => import('@/views/ConfigView.vue'), meta: { title: '配置中心', roles: ['ADMIN'] } },
  ],
})

router.beforeEach((to) => {
  if (to.name !== 'login' && !getToken()) {
    return { name: 'login' }
  }
  if (to.name === 'login' && getToken()) {
    return { name: 'cockpit' }
  }
  // 角色级守卫由 MainLayout 在用户信息加载完成后统一处理
  return true
})

export default router
