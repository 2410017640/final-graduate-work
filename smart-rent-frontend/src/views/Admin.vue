<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { pendingHouses, auditHouse, listTags, createTag, updateTag, deleteTag, listKnowledge, createKnowledge, updateKnowledge, deleteKnowledge, qaAdminPending, qaAdminAnswer } from '../api'

const active = ref('audit')
const houses = ref([])
const tags = ref([])
const knowledges = ref([])
const questions = ref([])

// 回答问题对话框
const answerDialog = ref(false)
const curQuestion = ref(null)
const answerText = ref('')

// 审核拒绝
const rejectDialog = ref(false)
const curHouse = ref(null)
const rejectReason = ref('')

// 标签对话框
const tagDialog = ref(false)
const tagForm = reactive({ id: null, name: '', category: '' })

// 知识对话框
const kbDialog = ref(false)
const kbForm = reactive({ id: null, question: '', answer: '', category: '' })

async function loadHouses() { houses.value = await pendingHouses() }
async function loadTags() { tags.value = await listTags() }
async function loadKb() { knowledges.value = await listKnowledge({}) }

// 按分类折叠分组：点开一个分类才展开该分类下的条目
function groupByCategory(list) {
  const map = new Map()
  for (const item of list) {
    const key = item.category || '未分类'
    if (!map.has(key)) map.set(key, [])
    map.get(key).push(item)
  }
  return [...map.entries()].map(([name, items]) => ({ name, items }))
}
const tagGroups = computed(() => groupByCategory(tags.value))
const kbGroups = computed(() => groupByCategory(knowledges.value))

async function pass(id) { await auditHouse(id, { pass: 1 }); ElMessage.success('已通过'); loadHouses() }
function openReject(h) { curHouse.value = h; rejectReason.value = ''; rejectDialog.value = true }
async function submitReject() {
  if (!rejectReason.value.trim()) { ElMessage.warning('请填写拒绝原因'); return }
  await auditHouse(curHouse.value.id, { pass: 0, rejectReason: rejectReason.value.trim() })
  ElMessage.success('已拒绝'); rejectDialog.value = false; loadHouses()
}

function openTag(t) { Object.assign(tagForm, t ? { id: t.id, name: t.name, category: t.category } : { id: null, name: '', category: '' }); tagDialog.value = true }
async function saveTag() {
  if (!tagForm.name) { ElMessage.warning('请填写标签名'); return }
  if (tagForm.id) { await updateTag(tagForm.id, tagForm); } else { await createTag(tagForm); }
  ElMessage.success('已保存'); tagDialog.value = false; loadTags()
}
async function delTag(id) {
  await ElMessageBox.confirm('确认删除该标签？', '提示', { type: 'warning' })
  await deleteTag(id); ElMessage.success('已删除'); loadTags()
}

function openKb(k) {
  Object.assign(kbForm, k ? { id: k.id, question: k.question, answer: k.answer, category: k.category }
    : { id: null, question: '', answer: '', category: '' })
  kbDialog.value = true
}

// 点击行展开/收起完整答案
const expandedKb = ref(new Set())
function toggleKbRow(row) {
  const s = new Set(expandedKb.value)
  if (s.has(row.id)) { s.delete(row.id) } else { s.add(row.id) }
  expandedKb.value = s
}
async function saveKb() {
  if (!kbForm.question) { ElMessage.warning('请填写问题'); return }
  if (kbForm.id) { await updateKnowledge(kbForm.id, kbForm); } else { await createKnowledge(kbForm); }
  ElMessage.success('已保存'); kbDialog.value = false; loadKb()
}
async function delKb(id) {
  await ElMessageBox.confirm('确认删除？', '提示', { type: 'warning' })
  await deleteKnowledge(id); ElMessage.success('已删除'); loadKb()
}

async function loadQuestions() { questions.value = await qaAdminPending() }
function openAnswer(q) { curQuestion.value = q; answerText.value = ''; answerDialog.value = true }
async function submitAnswer() {
  if (!answerText.value.trim()) { ElMessage.warning('请输入回答'); return }
  await qaAdminAnswer(curQuestion.value.id, { answer: answerText.value.trim() })
  ElMessage.success('已回复'); answerDialog.value = false; loadQuestions()
}

onMounted(() => { loadHouses(); loadTags(); loadKb(); loadQuestions() })
</script>

<template>
  <el-card>
    <el-tabs v-model="active">
      <el-tab-pane label="房源审核" name="audit">
        <el-table :data="houses" border>
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="title" label="标题" />
          <el-table-column prop="rent" label="月租" width="90" />
          <el-table-column prop="address" label="地址" />
          <el-table-column label="操作" width="160">
            <template #default="{ row }">
              <el-button size="small" type="success" @click="pass(row.id)">通过</el-button>
              <el-button size="small" type="danger" @click="openReject(row)">拒绝</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!houses.length" description="暂无待审核房源" />
      </el-tab-pane>

      <el-tab-pane label="标签管理" name="tags">
        <el-button type="primary" size="small" style="margin-bottom:12px" @click="openTag(null)">新增标签</el-button>
        <el-collapse class="group-collapse">
          <el-collapse-item v-for="g in tagGroups" :key="g.name" :name="g.name">
            <template #title>
              <span class="group-title">{{ g.name }}</span>
              <span class="group-count">{{ g.items.length }} 个标签</span>
            </template>
            <el-table :data="g.items" border size="small">
              <el-table-column prop="id" label="ID" width="60" />
              <el-table-column prop="name" label="名称" />
              <el-table-column label="操作" width="160">
                <template #default="{ row }">
                  <el-button size="small" @click="openTag(row)">编辑</el-button>
                  <el-button size="small" type="danger" @click="delTag(row.id)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-collapse-item>
        </el-collapse>
      </el-tab-pane>

      <el-tab-pane label="知识库管理" name="knowledge">
        <div style="margin-bottom:12px;display:flex;align-items:center;gap:12px">
          <el-button type="primary" size="small" @click="openKb(null)">新增知识</el-button>
          <span class="kb-tip">按分类折叠；答案默认收起，点击所在行可展开查看完整答案</span>
        </div>
        <el-collapse class="group-collapse">
          <el-collapse-item v-for="g in kbGroups" :key="g.name" :name="g.name">
            <template #title>
              <span class="group-title">{{ g.name }}</span>
              <span class="group-count">{{ g.items.length }} 条问答</span>
            </template>
            <el-table :data="g.items" border size="small" @row-click="toggleKbRow" :row-style="{ cursor: 'pointer' }">
              <el-table-column prop="id" label="ID" width="60" />
              <el-table-column prop="question" label="问题" min-width="160" show-overflow-tooltip />
              <el-table-column prop="answer" label="答案" min-width="260">
                <template #default="{ row }">
                  <div class="ans" :class="{ open: expandedKb.has(row.id) }">{{ row.answer }}</div>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="160">
                <template #default="{ row }">
                  <el-button size="small" @click.stop="openKb(row)">编辑</el-button>
                  <el-button size="small" type="danger" @click.stop="delKb(row.id)">删除</el-button>
                </template>
              </el-table-column>
            </el-table>
          </el-collapse-item>
        </el-collapse>
      </el-tab-pane>

      <el-tab-pane label="待回答问题" name="questions">
        <el-table :data="questions" border>
          <el-table-column prop="id" label="ID" width="60" />
          <el-table-column prop="question" label="问题" />
          <el-table-column prop="houseId" label="关联房源" width="90" />
          <el-table-column label="操作" width="100">
            <template #default="{ row }"><el-button size="small" type="primary" @click="openAnswer(row)">回答</el-button></template>
          </el-table-column>
        </el-table>
        <el-empty v-if="!questions.length" description="暂无待回答的问题" />
      </el-tab-pane>
    </el-tabs>
  </el-card>

  <el-dialog v-model="rejectDialog" title="拒绝原因" width="420px">
    <el-input v-model="rejectReason" type="textarea" :rows="3" placeholder="填写拒绝原因" />
    <template #footer>
      <el-button @click="rejectDialog = false">取消</el-button>
      <el-button type="danger" @click="submitReject">拒绝</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="tagDialog" :title="tagForm.id ? '编辑标签' : '新增标签'" width="420px">
    <el-form label-width="60px">
      <el-form-item label="名称"><el-input v-model="tagForm.name" /></el-form-item>
      <el-form-item label="分组"><el-input v-model="tagForm.category" placeholder="如 交通/户型/设施" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="tagDialog = false">取消</el-button>
      <el-button type="primary" @click="saveTag">保存</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="kbDialog" :title="kbForm.id ? '编辑知识' : '新增知识'" width="520px">
    <el-form label-width="60px">
      <el-form-item label="问题"><el-input v-model="kbForm.question" /></el-form-item>
      <el-form-item label="答案"><el-input v-model="kbForm.answer" type="textarea" :rows="3" /></el-form-item>
      <el-form-item label="分类"><el-input v-model="kbForm.category" placeholder="如 押金/合同/退租" /></el-form-item>
    </el-form>
    <template #footer>
      <el-button @click="kbDialog = false">取消</el-button>
      <el-button type="primary" @click="saveKb">保存</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="answerDialog" title="回答问题" width="460px">
    <p class="aq">{{ curQuestion?.question }}</p>
    <el-input v-model="answerText" type="textarea" :rows="3" placeholder="输入回答" />
    <template #footer>
      <el-button @click="answerDialog = false">取消</el-button>
      <el-button type="primary" @click="submitAnswer">提交</el-button>
    </template>
  </el-dialog>
</template>

<style scoped>
.kb-tip { color: #999; font-size: 12px; }
.group-collapse { border-top: none; }
.group-title { font-weight: 600; color: #444; }
.group-count { margin-left: 10px; color: #999; font-size: 12px; }
.ans {
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
  white-space: pre-line;
  word-break: break-all;
}
.ans.open { -webkit-line-clamp: unset; }
.aq { color: #555; }
</style>
