<script setup>
import { ref, computed, onMounted } from 'vue'
import {
  qaAsk, qaMy, qaPending, qaAnswer,
  myAppointments, receivedAppointments, confirmAppointment, cancelAppointment,
  createFeedback, myFeedbacks, feedbackList, replyFeedback
} from '../api'
import { auth } from '../store/auth'
import { ElMessage, ElMessageBox } from 'element-plus'

const isAdmin = computed(() => auth.role === 'ADMIN')
const activeTab = ref(isAdmin.value ? 'receivedFeedback' : 'qa')

// ===== AI 问答（仅使用用户） =====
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

// ===== 咨询预约（仅使用用户） =====
const apptSide = ref('sent') // sent=我发起的, received=我收到的
const sentAppointments = ref([])
const receivedAppointmentsList = ref([])
const apptLoading = ref(false)

// ===== 用户反馈 / 收到的反馈 =====
const feedbackContent = ref('')
const sendingFeedback = ref(false)
const myFeedbackList = ref([])
const receivedFeedbackList = ref([])
const feedbackLoading = ref(false)

// 管理员回复对话框
const replyDialog = ref(false)
const replying = ref(false)
const currentFeedback = ref(null)
const replyText = ref('')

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
    ElMessage.success('已回答')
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

async function loadFeedback() {
  feedbackLoading.value = true
  try {
    if (isAdmin.value) {
      receivedFeedbackList.value = await feedbackList()
    } else {
      myFeedbackList.value = await myFeedbacks()
    }
  } finally {
    feedbackLoading.value = false
  }
}

async function sendFeedback() {
  if (!feedbackContent.value.trim()) { ElMessage.warning('请输入反馈内容'); return }
  sendingFeedback.value = true
  try {
    await createFeedback({ content: feedbackContent.value.trim() })
    feedbackContent.value = ''
    ElMessage.success('已提交给管理员')
    loadFeedback()
  } finally {
    sendingFeedback.value = false
  }
}

function openReply(item) {
  currentFeedback.value = item
  replyText.value = ''
  replyDialog.value = true
}

async function submitReply() {
  if (!replyText.value.trim()) { ElMessage.warning('请输入回复内容'); return }
  replying.value = true
  try {
    await replyFeedback(currentFeedback.value.id, { reply: replyText.value.trim() })
    ElMessage.success('已回复')
    replyDialog.value = false
    loadFeedback()
  } finally {
    replying.value = false
  }
}

onMounted(() => {
  if (isAdmin.value) {
    loadFeedback()
  } else {
    loadQa()
    loadAppointments()
    loadFeedback()
  }
})
</script>

<template>
  <div class="page messages">
    <el-card>
      <!-- 管理员：只看收到的反馈 -->
      <el-tabs v-if="isAdmin" v-model="activeTab">
        <el-tab-pane label="收到的反馈" name="receivedFeedback">
          <div v-loading="feedbackLoading">
            <div v-if="receivedFeedbackList.length" class="fb-list">
              <div v-for="item in receivedFeedbackList" :key="item.id" class="fb-item">
                <div class="fb-head">
                  <span class="fb-user">用户 #{{ item.userId }}</span>
                  <span class="fb-time">{{ item.createTime }}</span>
                  <el-tag v-if="item.status === 0" type="warning" size="small">待回复</el-tag>
                  <el-tag v-else type="success" size="small">已回复</el-tag>
                </div>
                <div class="fb-content">{{ item.content }}</div>
                <div v-if="item.reply" class="fb-reply">管理员回复：{{ item.reply }}</div>
                <div v-if="item.status === 0" class="fb-actions">
                  <el-button type="primary" size="small" @click="openReply(item)">回复</el-button>
                </div>
              </div>
            </div>
            <el-empty v-else-if="!feedbackLoading" description="暂无用户反馈" />
          </div>
        </el-tab-pane>
      </el-tabs>

      <!-- 使用用户：AI 问答 / 咨询预约 / 用户反馈 -->
      <el-tabs v-else v-model="activeTab">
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
                <div v-else class="a pending">{{ item.answer || '房东尚未补充这方面的信息，请耐心等待房东补充。' }}</div>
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

        <!-- 用户反馈 -->
        <el-tab-pane label="用户反馈" name="feedback">
          <div class="fb-send">
            <el-input
              v-model="feedbackContent"
              type="textarea"
              :rows="3"
              maxlength="500"
              show-word-limit
              placeholder="有问题或建议？写给管理员，管理员会在收到后回复你"
            />
            <el-button type="primary" :loading="sendingFeedback" @click="sendFeedback">发送反馈</el-button>
          </div>

          <el-divider content-position="left">我的反馈</el-divider>
          <div v-loading="feedbackLoading">
            <div v-if="myFeedbackList.length" class="fb-list">
              <div v-for="item in myFeedbackList" :key="item.id" class="fb-item">
                <div class="fb-head">
                  <span class="fb-time">{{ item.createTime }}</span>
                  <el-tag v-if="item.status === 0" type="warning" size="small">待回复</el-tag>
                  <el-tag v-else type="success" size="small">已回复</el-tag>
                </div>
                <div class="fb-content">{{ item.content }}</div>
                <div v-if="item.reply" class="fb-reply">管理员回复：{{ item.reply }}</div>
              </div>
            </div>
            <el-empty v-else-if="!feedbackLoading" description="还没有反馈记录" :image-size="60" />
          </div>
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="answerDialog" title="回答问题" width="560">
      <div v-if="currentItem" class="origin-q">问：{{ currentItem.question }}</div>
      <el-input v-model="answerText" type="textarea" :rows="4" placeholder="输入回答内容" />
      <template #footer>
        <el-button @click="answerDialog = false">取消</el-button>
        <el-button type="primary" :loading="answering" @click="submitAnswer">提交回答</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="replyDialog" title="回复用户反馈" width="560">
      <div v-if="currentFeedback" class="origin-q">{{ currentFeedback.content }}</div>
      <el-input v-model="replyText" type="textarea" :rows="4" placeholder="输入回复内容" />
      <template #footer>
        <el-button @click="replyDialog = false">取消</el-button>
        <el-button type="primary" :loading="replying" @click="submitReply">发送回复</el-button>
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

.fb-send { display: flex; flex-direction: column; gap: 10px; align-items: flex-end; }

.fb-list { display: flex; flex-direction: column; gap: 12px; }
.fb-item {
  border: 1px solid #eee;
  border-radius: 6px;
  padding: 12px 14px;
}
.fb-head { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }
.fb-user { font-weight: 600; color: #555; }
.fb-time { color: #bbb; font-size: 12px; flex: 1; }
.fb-content { color: #333; white-space: pre-line; }
.fb-reply {
  margin-top: 8px;
  padding: 8px 10px;
  background: #f0f9eb;
  border-radius: 4px;
  color: #333;
  white-space: pre-line;
}
.fb-actions { margin-top: 8px; text-align: right; }

.origin-q { background: #f5f7fa; padding: 10px 12px; border-radius: 4px; margin-bottom: 12px; color: #555; white-space: pre-line; }
</style>
