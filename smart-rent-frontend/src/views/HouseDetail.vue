<script setup>
import { ref, onMounted, computed, nextTick } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getHouse, createAppointment, qaAsk } from '../api'
import { auth } from '../store/auth'

const route = useRoute()
const house = ref(null)
const canBook = computed(() => auth.role === 'TENANT')

const booking = ref({ appointmentTime: '', message: '' })
const bookingDialog = ref(false)

// 在线咨询（AI 问答）
const consultVisible = ref(false)
const messages = ref([])
const input = ref('')
const asking = ref(false)
const chatBox = ref(null)

async function load() {
  house.value = await getHouse(route.params.id)
}

function coverImg() {
  if (house.value && house.value.images) {
    const first = house.value.images.split(',')[0].trim()
    if (first) return first
  }
  return ''
}

function scrollChat() {
  nextTick(() => {
    if (chatBox.value) chatBox.value.scrollTop = chatBox.value.scrollHeight
  })
}

function openConsult() {
  consultVisible.value = true
  if (!messages.value.length) {
    messages.value.push({
      role: 'ai',
      text: '您好，我是智能租房助手。关于这套房源有什么想问的？比如：押金怎么退？能不能养宠物？'
    })
  }
  scrollChat()
}

async function send() {
  const text = input.value.trim()
  if (!text || asking.value) return
  messages.value.push({ role: 'user', text })
  input.value = ''
  asking.value = true
  scrollChat()
  try {
    const res = await qaAsk({ question: text, houseId: house.value.id })
    const reply = res.answeredByKb === 1
      ? res.answer
      : '这个问题我暂时答不上，已经转交给房东，请稍候到「我的提问」里查看回复。'
    messages.value.push({ role: 'ai', text: reply })
  } catch (e) {
    messages.value.push({ role: 'ai', text: '出了点问题，请稍后再试。' })
  } finally {
    asking.value = false
    scrollChat()
  }
}

async function submitBooking() {
  if (!booking.value.appointmentTime) { ElMessage.warning('请填写预约时间'); return }
  await createAppointment({ houseId: house.value.id, ...booking.value })
  ElMessage.success('预约已提交，等待房东确认')
  bookingDialog.value = false
}

onMounted(load)
</script>

<template>
  <div v-if="house" class="page detail">
    <!-- 标题区 -->
    <div class="wn-card head">
      <h1 class="title">{{ house.title }}</h1>
      <div class="chips">
        <span class="chip chip-type">{{ house.rentType === 2 ? '合租' : '整租' }}</span>
        <span v-for="t in (house.tags || [])" :key="t.id" class="chip">{{ t.name }}</span>
      </div>
    </div>

    <div class="body">
      <!-- 左：图 + 参数 + 描述 -->
      <div class="left">
        <div class="wn-card gallery">
          <img v-if="coverImg()" :src="coverImg()" class="gallery-img" alt="" />
          <div v-else class="gallery-placeholder">房</div>
        </div>

        <div class="wn-card block">
          <h3 class="block-title">房源参数</h3>
          <ul class="params">
            <li><span class="k">户型</span><span class="v">{{ house.roomCount }}室{{ house.hallCount }}厅</span></li>
            <li><span class="k">面积</span><span class="v">{{ house.area }}㎡</span></li>
            <li><span class="k">朝向</span><span class="v">{{ house.orientation || '待定' }}</span></li>
            <li><span class="k">楼层</span><span class="v">{{ house.floor || '?' }} / {{ house.totalFloor || '?' }} 层</span></li>
            <li><span class="k">租赁方式</span><span class="v">{{ house.rentType === 2 ? '合租' : '整租' }}</span></li>
            <li><span class="k">地址</span><span class="v">{{ house.address || '待补充' }}</span></li>
          </ul>
        </div>

        <div class="wn-card block">
          <h3 class="block-title">房源描述</h3>
          <p class="desc">{{ house.description || '暂无描述' }}</p>
        </div>
      </div>

      <!-- 右：价格 + 在线咨询 + 预约 -->
      <div class="right">
        <div class="wn-card price-card">
          <div class="price">
            <span class="price-num">{{ house.rent }}</span>
            <span class="price-unit">元/月</span>
          </div>
          <button class="consult-btn" @click="openConsult">在线咨询</button>
          <button v-if="canBook" class="book-btn" @click="bookingDialog = true">预约看房</button>
          <div class="landlord">房东：{{ house.landlordName || '—' }}</div>
        </div>
      </div>
    </div>

    <!-- 在线咨询（AI）弹窗 -->
    <el-dialog v-model="consultVisible" title="在线咨询 · AI 智能问答" width="460px" :append-to-body="true">
      <div ref="chatBox" class="chat-box">
        <div v-for="(m, i) in messages" :key="i" class="msg" :class="m.role">
          <div class="bubble">{{ m.text }}</div>
        </div>
        <div v-if="asking" class="msg ai"><div class="bubble">正在思考…</div></div>
      </div>
      <div class="chat-input">
        <input
          v-model="input"
          placeholder="输入你的问题，如：押金怎么退？"
          @keyup.enter="send"
        />
        <button :disabled="asking" @click="send">发送</button>
      </div>
    </el-dialog>

    <!-- 预约看房弹窗 -->
    <el-dialog v-model="bookingDialog" title="预约看房" width="420px">
      <el-form label-width="80px">
        <el-form-item label="预约时间"><el-input v-model="booking.appointmentTime" placeholder="如 2026-09-20 14:00" /></el-form-item>
        <el-form-item label="留言"><el-input v-model="booking.message" type="textarea" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="bookingDialog = false">取消</el-button>
        <el-button type="primary" @click="submitBooking">提交</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.detail { display: flex; flex-direction: column; gap: 12px; }

.head { padding: 20px 24px; }
.title { margin: 0 0 12px; font-size: 22px; color: #333; }
.chips { display: flex; flex-wrap: wrap; gap: 6px; }
.chip {
  font-size: 12px;
  color: #666;
  background: #f5f5f5;
  border-radius: 3px;
  padding: 3px 8px;
}
.chip-type { color: var(--brand-orange); background: #fff3ec; }

.body { display: flex; gap: 12px; align-items: flex-start; }
.left { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 12px; }
.right { width: 300px; flex-shrink: 0; }

.gallery { padding: 0; overflow: hidden; }
.gallery-img { width: 100%; height: 320px; object-fit: cover; display: block; }
.gallery-placeholder {
  width: 100%;
  height: 320px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 72px;
  color: #fff;
  background: linear-gradient(135deg, #ff9a56, #ff6428);
}

.block { padding: 18px 20px; }
.block-title { margin: 0 0 14px; font-size: 16px; color: #333; border-left: 3px solid var(--brand-orange); padding-left: 8px; }

.params { list-style: none; margin: 0; padding: 0; }
.params li { display: flex; padding: 8px 0; border-bottom: 1px dashed #f0f0f0; font-size: 14px; }
.params li:last-child { border-bottom: none; }
.params .k { width: 90px; color: #999; }
.params .v { flex: 1; color: #333; }

.desc { color: #555; line-height: 1.8; margin: 0; white-space: pre-line; }

.price-card { padding: 24px 20px; }
.price { display: flex; align-items: baseline; margin-bottom: 16px; }
.price-num { color: var(--price-color); font-size: 36px; font-weight: 700; }
.price-unit { color: var(--price-color); font-size: 15px; margin-left: 4px; }

.consult-btn {
  display: block;
  width: 100%;
  height: 46px;
  background: var(--brand-orange);
  color: #fff;
  border: none;
  border-radius: 6px;
  font-size: 16px;
  font-weight: 700;
  cursor: pointer;
  margin-bottom: 12px;
}
.consult-btn:hover { background: #e8521a; }

.book-btn {
  display: block;
  width: 100%;
  height: 42px;
  background: #fff;
  color: var(--brand-orange);
  border: 1px solid var(--brand-orange);
  border-radius: 6px;
  font-size: 15px;
  cursor: pointer;
}
.book-btn:hover { background: #fff3ec; }

.landlord { margin-top: 14px; color: #999; font-size: 13px; }

/* 聊天 */
.chat-box {
  height: 320px;
  overflow-y: auto;
  background: #f7f7f7;
  border-radius: 6px;
  padding: 14px;
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.msg { display: flex; }
.msg.user { justify-content: flex-end; }
.msg.ai { justify-content: flex-start; }
.bubble {
  max-width: 78%;
  padding: 9px 12px;
  border-radius: 8px;
  font-size: 14px;
  line-height: 1.6;
  white-space: pre-line;
}
.msg.user .bubble { background: var(--brand-orange); color: #fff; border-top-right-radius: 2px; }
.msg.ai .bubble { background: #fff; color: #333; border: 1px solid #eee; border-top-left-radius: 2px; }

.chat-input { display: flex; gap: 8px; margin-top: 12px; }
.chat-input input {
  flex: 1;
  height: 40px;
  border: 1px solid #ddd;
  border-radius: 6px;
  padding: 0 12px;
  font-size: 14px;
  outline: none;
}
.chat-input input:focus { border-color: var(--brand-orange); }
.chat-input button {
  width: 80px;
  background: var(--brand-orange);
  color: #fff;
  border: none;
  border-radius: 6px;
  cursor: pointer;
}
.chat-input button:disabled { opacity: 0.6; cursor: not-allowed; }

@media (max-width: 860px) {
  .body { flex-direction: column; }
  .right { width: 100%; }
}
</style>
