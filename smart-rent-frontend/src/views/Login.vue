<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { login } from '../api'
import { auth } from '../store/auth'

const router = useRouter()
const form = reactive({ username: '', password: '' })
const loading = ref(false)
const roleTab = ref('TENANT')

// 三种身份的演示账号（密码统一 123456）
const demos = {
  TENANT: { username: 'tenant', label: '租客', desc: '找房 · AI 问答 · 预约看房' },
  LANDLORD: { username: 'landlord', label: '房东', desc: '发布房源 · 回答问题 · 处理预约' },
  ADMIN: { username: 'admin', label: '管理员', desc: '房源审核 · 标签与知识库管理' }
}

function pickRole(r) {
  roleTab.value = r
  form.username = demos[r].username
  form.password = '123456'
}

async function submit() {
  if (!form.username || !form.password) {
    ElMessage.warning('请输入用户名和密码')
    return
  }
  loading.value = true
  try {
    const res = await login(form)
    auth.login(res.token, res.user)
    ElMessage.success('登录成功')
    router.push('/')
  } catch (e) {
    // 错误已由拦截器弹提示
  } finally {
    loading.value = false
  }
}
</script>

<template>
  <div class="auth-wrap">
    <div class="auth-card">
      <div class="brand">
        <span class="logo-icon">租</span>
        <span class="brand-title">智能租房</span>
      </div>
      <p class="brand-sub">选择身份登录，体验对应角色功能</p>

      <div class="role-tabs">
        <div
          v-for="(v, k) in demos"
          :key="k"
          class="role-item"
          :class="{ active: roleTab === k }"
          @click="pickRole(k)"
        >
          <div class="role-label">{{ v.label }}</div>
          <div class="role-desc">{{ v.desc }}</div>
        </div>
      </div>

      <form @submit.prevent="submit">
        <div class="field">
          <label>用户名</label>
          <input v-model="form.username" type="text" placeholder="请输入用户名" autocomplete="username" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" type="password" placeholder="请输入密码" autocomplete="current-password" />
        </div>
        <button class="submit-btn" type="submit" :disabled="loading">
          {{ loading ? '登录中…' : '登 录' }}
        </button>
      </form>

      <div class="link">
        没有账号？<router-link to="/register" class="reg-link">立即注册</router-link>
      </div>
      <div class="hint">演示账号密码统一为 123456，点击上方身份卡片可自动填入。</div>
    </div>
  </div>
</template>

<style scoped>
.auth-wrap {
  display: flex;
  justify-content: center;
  align-items: center;
  min-height: 86vh;
}

.auth-card {
  width: 440px;
  background: #fff;
  border-radius: 10px;
  padding: 32px 36px;
  box-shadow: 0 4px 20px rgba(0, 0, 0, 0.06);
}

.brand {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}

.logo-icon {
  width: 36px;
  height: 36px;
  background: var(--brand-orange);
  color: #fff;
  font-size: 20px;
  font-weight: 700;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.brand-title {
  font-size: 24px;
  font-weight: 700;
  color: var(--brand-orange);
}

.brand-sub {
  text-align: center;
  color: #999;
  font-size: 13px;
  margin: 8px 0 20px;
}

.role-tabs {
  display: flex;
  gap: 10px;
  margin-bottom: 22px;
}

.role-item {
  flex: 1;
  border: 1px solid #e5e5e5;
  border-radius: 8px;
  padding: 12px 8px;
  text-align: center;
  cursor: pointer;
  transition: all 0.15s;
}

.role-item:hover {
  border-color: var(--brand-orange);
}

.role-item.active {
  border-color: var(--brand-orange);
  background: #fff3ec;
}

.role-label {
  font-size: 15px;
  font-weight: 700;
  color: #333;
}

.role-item.active .role-label {
  color: var(--brand-orange);
}

.role-desc {
  font-size: 11px;
  color: #999;
  margin-top: 4px;
}

.field {
  margin-bottom: 16px;
}

.field label {
  display: block;
  font-size: 13px;
  color: #666;
  margin-bottom: 6px;
}

.field input {
  width: 100%;
  height: 42px;
  border: 1px solid #ddd;
  border-radius: 6px;
  padding: 0 12px;
  font-size: 14px;
  outline: none;
  transition: border-color 0.15s;
}

.field input:focus {
  border-color: var(--brand-orange);
}

.submit-btn {
  width: 100%;
  height: 44px;
  background: var(--brand-orange);
  color: #fff;
  border: none;
  border-radius: 6px;
  font-size: 16px;
  font-weight: 700;
  cursor: pointer;
  letter-spacing: 4px;
}

.submit-btn:hover {
  background: #e8521a;
}

.submit-btn:disabled {
  opacity: 0.7;
  cursor: not-allowed;
}

.link {
  text-align: center;
  margin-top: 16px;
  font-size: 13px;
  color: #666;
}

.reg-link {
  color: var(--brand-orange);
}

.hint {
  text-align: center;
  color: #bbb;
  font-size: 12px;
  margin-top: 12px;
}
</style>
