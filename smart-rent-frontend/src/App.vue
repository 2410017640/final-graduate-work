<script setup>
import { computed } from 'vue'
import { useRouter, useRoute } from 'vue-router'
import { auth } from './store/auth'

const router = useRouter()
const route = useRoute()

const isLoggedIn = computed(() => auth.isLoggedIn)
const role = computed(() => auth.role)
const username = computed(() => auth.user?.nickname || auth.user?.username || '')

const roleName = { ADMIN: '管理员', LANDLORD: '房东', TENANT: '租客' }

const navs = computed(() => {
  const qaLabel = role.value === 'TENANT' ? 'AI问答' : '租客咨询'
  const apptLabel = role.value === 'LANDLORD' ? '收到的预约' : '我的预约'
  const base = [
    { path: '/', label: '找房' },
    { path: '/ai-find', label: 'AI找房' },
    { path: '/qa', label: qaLabel },
    { path: '/appointments', label: apptLabel }
  ]
  if (role.value === 'LANDLORD') base.push({ path: '/landlord', label: '房东中心' })
  if (role.value === 'ADMIN') base.push({ path: '/admin', label: '管理后台' })
  return base
})

function logout() {
  auth.logout()
  router.push('/login')
}
</script>

<template>
  <div class="layout">
    <header class="topbar">
      <div class="topbar-inner">
        <div class="logo" @click="router.push('/')">
          <span class="logo-icon">租</span>
          <span class="logo-text">智能租房</span>
          <span class="logo-sub">AI 找房 · 智能问答</span>
        </div>
        <nav class="nav">
          <router-link
            v-for="n in navs"
            :key="n.path"
            :to="n.path"
            class="nav-item"
            :class="{ active: route.path === n.path }"
          >{{ n.label }}</router-link>
        </nav>
        <div class="right">
          <template v-if="isLoggedIn">
            <router-link v-if="role === 'LANDLORD'" to="/house-edit" class="publish-btn">＋ 发布房源</router-link>
            <span class="role-tag">{{ roleName[role] }}</span>
            <span class="uname">{{ username }}</span>
            <a class="logout" @click="logout">退出</a>
          </template>
          <template v-else>
            <router-link to="/login" class="login-link">登录</router-link>
            <router-link to="/register" class="publish-btn">注册</router-link>
          </template>
        </div>
      </div>
    </header>

    <main class="main">
      <router-view />
    </main>

    <footer class="footer">融合 AI 的租房管理系统 · 本科毕业设计</footer>
  </div>
</template>

<style scoped>
.layout {
  min-height: 100vh;
  display: flex;
  flex-direction: column;
  background: #f5f5f5;
}

.topbar {
  background: #fff;
  border-bottom: 1px solid #eee;
  position: sticky;
  top: 0;
  z-index: 100;
}

.topbar-inner {
  max-width: 1200px;
  margin: 0 auto;
  display: flex;
  align-items: center;
  height: 60px;
  padding: 0 16px;
  gap: 20px;
}

.logo {
  display: flex;
  align-items: center;
  gap: 8px;
  cursor: pointer;
  white-space: nowrap;
}

.logo-icon {
  width: 32px;
  height: 32px;
  background: var(--brand-orange);
  color: #fff;
  font-size: 18px;
  font-weight: 700;
  border-radius: 6px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.logo-text {
  font-size: 20px;
  font-weight: 700;
  color: var(--brand-orange);
}

.logo-sub {
  font-size: 12px;
  color: #999;
}

.nav {
  display: flex;
  gap: 2px;
  flex: 1;
}

.nav-item {
  padding: 7px 14px;
  color: #333;
  font-size: 15px;
  border-radius: 4px;
}

.nav-item:hover {
  color: var(--brand-orange);
}

.nav-item.active {
  color: var(--brand-orange);
  font-weight: 700;
  background: #fff3ec;
}

.right {
  display: flex;
  align-items: center;
  gap: 12px;
}

.publish-btn {
  background: var(--brand-orange);
  color: #fff;
  padding: 7px 16px;
  border-radius: 4px;
  font-size: 14px;
}

.publish-btn:hover {
  background: #e8521a;
}

.login-link {
  color: #333;
  font-size: 14px;
}

.role-tag {
  background: #fff3ec;
  color: var(--brand-orange);
  font-size: 12px;
  padding: 2px 8px;
  border-radius: 3px;
}

.uname {
  color: #333;
  font-size: 14px;
}

.logout {
  color: #999;
  cursor: pointer;
  font-size: 13px;
}

.logout:hover {
  color: var(--brand-orange);
}

.main {
  flex: 1;
  width: 100%;
  max-width: 1200px;
  margin: 0 auto;
  padding: 16px;
}

.footer {
  text-align: center;
  color: #bbb;
  font-size: 12px;
  padding: 18px 0;
  background: #fff;
  border-top: 1px solid #eee;
}
</style>
