import { createRouter, createWebHistory } from 'vue-router'
import { useAuthStore } from '../stores/auth'

const LoginView = () => import('../views/LoginView.vue')
const StudentDashboardView = () => import('../views/StudentDashboardView.vue')
const AdminDashboardView = () => import('../views/AdminDashboardView.vue')
const StudentCheckInScanView = () => import('../views/StudentCheckInScanView.vue')

const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/login' },
    { path: '/login', component: LoginView, meta: { public: true } },
    { path: '/student', component: StudentDashboardView },
    { path: '/student/check-in/scan', component: StudentCheckInScanView },
    { path: '/admin', component: AdminDashboardView },
  ],
})

router.beforeEach((to) => {
  const authStore = useAuthStore()
  authStore.restore()

  if (to.meta.public) {
    return true
  }

  if (!authStore.token) {
    return {
      path: '/login',
      query: {
        redirect: to.fullPath,
      },
    }
  }

  if (to.path.startsWith('/admin') && authStore.user?.role !== 'ADMIN') {
    return '/student'
  }

  if (to.path.startsWith('/student') && authStore.user?.role === 'ADMIN') {
    return '/admin'
  }

  return true
})

export default router
