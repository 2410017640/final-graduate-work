<script setup>
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { register } from '../api'

const router = useRouter()
const form = reactive({ username: '', password: '', nickname: '', phone: '', role: 'TENANT' })
const loading = ref(false)

const roles = [
  { value: 'TENANT', label: '租客', desc: '找房、AI 问答、预约看房' },
  { value: 'LANDLORD', label: '房东', desc: '发布与管理房源、回答问题' }
]

async function submit() {
  if (!form.username || form.password.length < 6) {
    ElMessage.warning('请填写用户名，密码至少 6 位')
    return
  }
  loading.value = true
  try {
    await register(form)
    ElMessage.success('注册成功，请登录')
    router.push('/login')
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
        <span class="brand-title">注册账号</span>
      </div>
      <p class="brand-sub">选择你的身份（管理员账号由系统预置，不开放注册）</p>

      <div class="role-tabs">
        <div
          v-for="r in roles"
          :key="r.value"
          class="role-item"
          :class="{ active: form.role === r.value }"
          @click="form.role = r.value"
        >
          <div class="role-label">{{ r.label }}</div>
          <div class="role-desc">{{ r.desc }}</div>
        </div>
      </div>

      <form @submit.prevent="submit">
        <div class="field">
          <label>用户名</label>
          <input v-model="form.username" type="text" placeholder="请输入用户名" />
        </div>
        <div class="field">
          <label>密码</label>
          <input v-model="form.password" type="password" placeholder="至少 6 位" />
        </div>
        <div class="field">
          <label>昵称</label>
          <input v-model="form.nickname" type="text" placeholder="选填" />
        </div>
        <div class="field">
          <label>手机号</label>
          <input v-model="form.phone" type="text" placeholder="选填" />
        </div>
        <button class="submit-btn" type="submit" :disabled="loading">
          {{ loading ? '注册中…' : '注 册' }}
        </button>
      </form>

      <div class="link">
        已有账号？<router-link to="/login" class="reg-link">去登录</router-link>
      </div>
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
  padding: 30px 36px;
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
  font-size: 12px;
  margin: 8px 0 18px;
}

.role-tabs {
  display: flex;
  gap: 10px;
  margin-bottom: 20px;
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
  margin-bottom: 14px;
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
  margin-top: 14px;
  font-size: 13px;
  color: #666;
}

.reg-link {
  color: var(--brand-orange);
}
</style>
