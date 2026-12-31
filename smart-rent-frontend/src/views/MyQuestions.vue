<script setup>
import { ref, computed, onMounted } from 'vue'
import { qaAsk, qaMy, qaPending, qaAnswer, qaAdminPending, qaAdminAnswer } from '../api'
import { auth } from '../store/auth'
import { ElMessage } from 'element-plus'

const role = computed(() => auth.role)

// 租客：提问 + 我的提问
const q = ref('')
const asking = ref(false)
const list = ref([])
const loading = ref(false)

// 房东 / 管理员：待回答列表 + 回答对话框
const answerDialog = ref(false)
const answering = ref(false)
const currentItem = ref(null)
const answerText = ref('')

async function ask() {
  if (!q.value.trim()) { ElMessage.warning('请输入问题'); return }
  asking.value = true
  try {
    await qaAsk({ question: q.value.trim() })
    q.value = ''
    load()
  } finally {
    asking.value = false
  }
}

async function load() {
  loading.value = true
  try {
    if (role.value === 'TENANT') {
      list.value = await qaMy()
    } else if (role.value === 'LANDLORD') {
      list.value = await qaPending()
    } else if (role.value === 'ADMIN') {
      list.value = await qaAdminPending()
    }
  } finally {
    loading.value = false
  }
}

function openAnswer(item) {
  currentItem.value = item
  answerText.value = ''
  answerDialog.value = true
}

async function submitAnswer() {
  if (!answerText.value.trim()) { ElMessage.warning('请输入回答内容'); return }
  answering.value = true
  try {
    if (role.value === 'ADMIN') {
      await qaAdminAnswer(currentItem.value.id, { answer: answerText.value.trim() })
    } else {
      await qaAnswer(currentItem.value.id, { answer: answerText.value.trim() })
    }
    ElMessage.success('已回答')
    answerDialog.value = false
    load()
  } finally {
    answering.value = false
  }
}

onMounted(load)
</script>

<template>
  <div>
    <!-- 租客视角：提问 + 我的提问 -->
    <template v-if="role === 'TENANT'">
      <el-card>
        <h3>AI 问答</h3>
        <el-input v-model="q" placeholder="问我租房相关问题，如：押金怎么退？" @keyup.enter="ask">
          <template #append><el-button type="primary" :loading="asking" @click="ask">提问</el-button></template>
        </el-input>
      </el-card>

      <el-card style="margin-top:16px" v-loading="loading">
        <h4>我的提问</h4>
        <el-timeline v-if="list.length">
          <el-timeline-item v-for="item in list" :key="item.id" :timestamp="item.createTime" placement="top">
            <div class="q">问：{{ item.question }}</div>
            <div v-if="item.status === 1" class="a">
              <el-tag v-if="item.answeredByKb === 1" size="small" type="success">AI自动回答</el-tag>
              <el-tag v-else size="small" type="primary">房东回答</el-tag>
              <div style="white-space:pre-line; margin-top:6px">{{ item.answer }}</div>
            </div>
            <div v-else class="a pending">待回答（已转交房东）</div>
          </el-timeline-item>
        </el-timeline>
        <el-empty v-else-if="!loading" description="还没有提问" />
      </el-card>
    </template>

    <!-- 房东 / 管理员视角：待回答的问题 -->
    <template v-else>
      <el-card v-loading="loading">
        <h3>{{ role === 'ADMIN' ? '全部待回答问题' : '租客咨询（待回答）' }}</h3>
        <el-table v-if="list.length" :data="list" border>
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="question" label="问题" min-width="220" show-overflow-tooltip />
          <el-table-column label="状态" width="100">
            <template #default="{ row }">
              <el-tag v-if="row.status === 0" type="warning">待回答</el-tag>
              <el-tag v-else type="success">已回答</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="createTime" label="提问时间" width="170" />
          <el-table-column label="操作" width="110">
            <template #default="{ row }">
              <el-button v-if="row.status === 0" type="primary" size="small" @click="openAnswer(row)">回答</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-else-if="!loading" description="暂无待回答的问题" />
      </el-card>
    </template>

    <el-dialog v-model="answerDialog" title="回答租客问题" width="560">
      <div v-if="currentItem" class="origin-q">问：{{ currentItem.question }}</div>
      <el-input v-model="answerText" type="textarea" :rows="4" placeholder="输入回答内容" />
      <template #footer>
        <el-button @click="answerDialog = false">取消</el-button>
        <el-button type="primary" :loading="answering" @click="submitAnswer">提交回答</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.q { font-weight: 600; }
.a { margin-top: 6px; color: #333; }
.pending { color: #e6a23c; }
.origin-q { background: #f5f7fa; padding: 10px 12px; border-radius: 4px; margin-bottom: 12px; color: #555; }
</style>
