import { createRouter, createWebHashHistory } from 'vue-router'
import { auth } from '../store/auth'

const routes = [
  { path: '/login', component: () => import('../views/Login.vue') },
  { path: '/register', component: () => import('../views/Register.vue') },
  { path: '/', component: () => import('../views/Home.vue') },
  { path: '/house/:id', component: () => import('../views/HouseDetail.vue') },
  // 个人消息：AI 问答 + 咨询预约统一入口
  { path: '/messages', component: () => import('../views/Messages.vue') },
  // 房源管理：我的房源（仅使用用户，管理员走管理后台）
  { path: '/manage', component: () => import('../views/Manage.vue'), meta: { role: 'USER' } },
  { path: '/house-edit/:id?', component: () => import('../views/HouseEdit.vue') },
  { path: '/admin', component: () => import('../views/Admin.vue'), meta: { role: 'ADMIN' } },
  // 旧路径重定向，保证收藏链接不断
  { path: '/ai-find', redirect: '/' },
  { path: '/qa', redirect: '/messages' },
  { path: '/appointments', redirect: '/messages' },
  { path: '/landlord', redirect: '/manage' }
]

const router = createRouter({
  history: createWebHashHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  const logged = auth.isLoggedIn
  if (to.path !== '/login' && to.path !== '/register' && !logged) {
    next('/login')
  } else if (to.meta.role && auth.role !== to.meta.role) {
    next('/')
  } else {
    next()
  }
})

export default router
