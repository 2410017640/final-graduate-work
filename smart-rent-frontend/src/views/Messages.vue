<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  qaAsk, qaMy, qaPending, qaAnswer,
  myAppointments, receivedAppointments, confirmAppointment, cancelAppointment
} from '../api'
import { ElMessage, ElMessageBox } from 'element-plus'

const activeTab = ref('qa')

// ===== AI 问答 =====
const q = ref('')
const asking = ref(false)
const myQuestions = ref([])
const pendingQuestions = ref([])
const qaLoading = ref(false)

// 回答对话框
const answerDialog = ref(false)
const answering = ref(false)
const currentItem = ref(null)
const answerText = ref('')

// ===== 咨询预约 =====
const apptSide = ref('sent') // sent=我发起的, received=我收到的
const sentAppointments = ref([])
const receivedAppointmentsList = ref([])
const apptLoading = ref(false)

const statusMap = { 0: '待确认', 1: '已确认', 2: '已取消', 3: '已完成' }
const statusType = { 0: 'warning', 1: 'success', 2: 'info', 3: 'primary' }

const apptList = computed(() =>
  apptSide.value === 'sent' ? sentAppointments.value : receivedAppointmentsList.value
)

async function loadQa() {
  qaLoading.value = true
  try {
    const [mine, pending] = await Promise.all([qaMy(), qaPending()])
    myQuestions.value = mine
    pendingQuestions.value = pending
  } finally {
    qaLoading.value = false
  }
}

async function ask() {
  if (!q.value.trim()) { ElMessage.warning('请输入问题'); return }
  asking.value = true
  try {
    await qaAsk({ question: q.value.trim() })
    q.value = ''
    loadQa()
  } finally {
    asking.value = false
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
    await qaAnswer(currentItem.value.id, { answer: answerText.value.trim() })
    ElMessage.success('已回答，回答内容会沉淀到房源知识库')
    answerDialog.value = false
    loadQa()
  } finally {
    answering.value = false
  }
}

async function loadAppointments() {
  apptLoading.value = true
  try {
    const [sent, received] = await Promise.all([myAppointments(), receivedAppointments()])
    sentAppointments.value = sent
    receivedAppointmentsList.value = received
  } finally {
    apptLoading.value = false
  }
}

async function confirm(id) {
  await confirmAppointment(id)
  ElMessage.success('已确认预约')
  loadAppointments()
}

async function cancel(id) {
  await ElMessageBox.confirm('确定取消这条预约吗？', '提示', { type: 'warning' })
  await cancelAppointment(id)
  ElMessage.success('已取消')
  loadAppointments()
}

onMounted(() => { loadQa(); loadAppointments() })
</script>

<template>
  <div class="page messages">
    <el-card>
      <el-tabs v-model="activeTab">
        <!-- AI 问答 -->
        <el-tab-pane label="AI 问答" name="qa">
          <div class="ask-box">
            <el-input
              v-model="q"
              size="large"
              placeholder="问我租房相关问题，如：押金怎么退？"
              @keyup.enter="ask"
            >
              <template #append>
                <el-button type="primary" :loading="asking" @click="ask">提问</el-button>
              </template>
            </el-input>
          </div>

          <el-divider content-position="left">
            待我回答
            <el-badge v-if="pendingQuestions.length" :value="pendingQuestions.length" style="margin-left:8px" />
          </el-divider>
          <div v-loading="qaLoading">
            <div v-if="pendingQuestions.length" class="pending-list">
              <div v-for="item in pendingQuestions" :key="item.id" class="pending-item">
                <div class="pending-q">
                  <span class="q-text">{{ item.question }}</span>
                  <el-tag v-if="item.houseId" size="small" type="info">房源 #{{ item.houseId }}</el-tag>
                </div>
                <div class="pending-meta">{{ item.createTime }}</div>
                <el-button type="primary" size="small" @click="openAnswer(item)">回答</el-button>
              </div>
            </div>
            <el-empty v-else description="暂无需要你回答的问题" :image-size="60" />
          </div>

          <el-divider content-position="left">我的提问</el-divider>
          <div v-loading="qaLoading">
            <el-timeline v-if="myQuestions.length">
              <el-timeline-item v-for="item in myQuestions" :key="item.id" :timestamp="item.createTime" placement="top">
                <div class="q">问：{{ item.question }}</div>
                <div v-if="item.status === 1" class="a">
                  <el-tag v-if="item.answeredByKb === 1" size="small" type="success">AI自动回答</el-tag>
                  <el-tag v-else size="small" type="primary">人工回答</el-tag>
                  <div style="white-space:pre-line; margin-top:6px">{{ item.answer }}</div>
                </div>
                <div v-else class="a pending">待回答</div>
              </el-timeline-item>
            </el-timeline>
            <el-empty v-else-if="!qaLoading" description="还没有提问" :image-size="60" />
          </div>
        </el-tab-pane>

        <!-- 咨询预约 -->
        <el-tab-pane label="咨询预约" name="appointments">
          <el-radio-group v-model="apptSide" style="margin-bottom:14px" @change="loadAppointments">
            <el-radio-button value="sent">我发起的预约</el-radio-button>
            <el-radio-button value="received">我收到的预约</el-radio-button>
          </el-radio-group>

          <el-table v-loading="apptLoading" :data="apptList" border>
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="houseId" label="房源" width="80">
              <template #default="{ row }">
                <el-link type="primary" @click="$router.push('/house/' + row.houseId)">#{{ row.houseId }}</el-link>
              </template>
            </el-table-column>
            <el-table-column v-if="apptSide === 'received'" prop="tenantId" label="预约人ID" width="90" />
            <el-table-column prop="appointmentTime" label="预约时间" width="160" />
            <el-table-column prop="message" label="留言" />
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <el-tag :type="statusType[row.status]">{{ statusMap[row.status] }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="160">
              <template #default="{ row }">
                <template v-if="apptSide === 'received'">
                  <el-button v-if="row.status === 0" type="success" size="small" @click="confirm(row.id)">确认</el-button>
                  <el-button v-if="row.status === 0" size="small" @click="cancel(row.id)">取消</el-button>
                </template>
                <el-button v-else-if="row.status === 0" size="small" @click="cancel(row.id)">取消</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!apptLoading && !apptList.length"
            :description="apptSide === 'sent' ? '暂无发起的预约，在房源详情页可预约看房' : '暂无收到的预约'" :image-size="60" />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="answerDialog" title="回答问题" width="560">
      <div v-if="currentItem" class="origin-q">问：{{ currentItem.question }}</div>
      <el-input v-model="answerText" type="textarea" :rows="4" placeholder="输入回答内容，提交后会写入房源知识库供 AI 复用" />
      <template #footer>
        <el-button @click="answerDialog = false">取消</el-button>
        <el-button type="primary" :loading="answering" @click="submitAnswer">提交回答</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.messages { max-width: 1000px; margin: 0 auto; }

.ask-box { margin-bottom: 4px; }

.q { font-weight: 600; }
.a { margin-top: 6px; color: #333; }
.pending { color: #e6a23c; }

.pending-list { display: flex; flex-direction: column; gap: 10px; margin-bottom: 8px; }
.pending-item {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 14px;
  background: #fff8f3;
  border: 1px solid #ffe0cc;
  border-radius: 6px;
}
.pending-q { flex: 1; display: flex; align-items: center; gap: 8px; min-width: 0; }
.q-text { font-weight: 600; color: #333; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.pending-meta { color: #bbb; font-size: 12px; flex-shrink: 0; }

.origin-q { background: #f5f7fa; padding: 10px 12px; border-radius: 4px; margin-bottom: 12px; color: #555; }
</style>
