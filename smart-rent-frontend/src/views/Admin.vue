<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  pendingHouses, auditHouse,
  listTags, createTag, updateTag, deleteTag,
  listKnowledge, createKnowledge, updateKnowledge, deleteKnowledge,
  listCategories, createCategory, renameCategory, deleteCategory,
  qaAdminPending, qaAdminAnswer
} from '../api'

const active = ref('audit')
const houses = ref([])
const tags = ref([])
const knowledges = ref([])
const questions = ref([])
const tagCats = ref([])   // 标签分组（自定义）
const kbCats = ref([])    // 知识分类（自定义）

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
const kbForm = reactive({ id: null, question: '', answer: '', category: '', houseId: null })

// ===== 分组视图：自定义分组 + 虚拟"未分类"，条目按 category 归组 =====
// 未分类兜底收容 category 为空、或 category 不在任何自定义分组里的条目，保证不丢
function buildGroups(cats, items) {
  const names = new Set(cats.map(c => c.name))
  const groups = [
    ...cats.map(c => ({ name: c.name, catId: c.id, custom: true })),
    { name: '未分类', catId: null, custom: false },
  ]
  return groups.map(g => ({
    ...g,
    items: items.filter(x => (g.name === '未分类'
      ? !x.category || !x.category.trim() || !names.has(x.category)
      : x.category === g.name)),
  }))
}
const tagGroups = computed(() => buildGroups(tagCats.value, tags.value))
const kbGroups = computed(() => buildGroups(kbCats.value, knowledges.value))

async function loadHouses() { houses.value = await pendingHouses() }
async function loadTags() { tags.value = await listTags() }
async function loadKb() { knowledges.value = await listKnowledge({}) }
async function loadCats() {
  const [t, k] = await Promise.all([listCategories('TAG'), listCategories('KNOWLEDGE')])
  tagCats.value = t
  kbCats.value = k
}

// ===== 移动条目：点条目上的「移动」选目标分组（比拖拽稳定） =====
async function moveItem(kind, item, targetGroupName) {
  // 防误触保险：目标必须是分组列表里的名字（含"未分类"），否则直接忽略
  const valid = [...tagCats.value, ...kbCats.value].some(c => c.name === targetGroupName) || targetGroupName === '未分类'
  if (!valid) return
  const target = targetGroupName === '未分类' ? '' : targetGroupName
  if ((item.category || '') === target) return
  try {
    if (kind === 'tag') {
      await updateTag(item.id, { name: item.name, category: target })
    } else {
      await updateKnowledge(item.id, {
        houseId: item.houseId ?? null,
        question: item.question,
        answer: item.answer,
        category: target,
      })
    }
    ElMessage.success(`已移动到「${targetGroupName}」`)
    await Promise.all([loadTags(), loadKb(), loadCats()])
  } catch (e) { /* 拦截器已提示 */ }
}

// ===== 分组管理：新建 / 重命名 / 删除 =====
const catDialog = ref(false)
const catKind = ref('TAG') // TAG | KNOWLEDGE
const catForm = reactive({ name: '' })

function openCatDialog(kind) {
  catKind.value = kind
  catForm.name = ''
  catDialog.value = true
}
async function saveCat() {
  if (!catForm.name.trim()) { ElMessage.warning('请填写分组名'); return }
  await createCategory({ type: catKind.value, name: catForm.name.trim() })
  ElMessage.success('分组已创建，可把条目拖进来')
  catDialog.value = false
  await loadCats()
}

async function renameGroup(group, kind) {
  const { value } = await ElMessageBox.prompt(`把「${group.name}」重命名为：`, '重命名分组', { inputValue: group.name })
  const name = (value || '').trim()
  if (!name || name === group.name) return
  await renameCategory(group.catId, { name })
  ElMessage.success('已重命名，组内条目分类已同步')
  await Promise.all([loadCats(), loadTags(), loadKb()])
}

async function removeGroup(group) {
  await ElMessageBox.confirm(
    `删除分组「${group.name}」后，组内 ${group.items.length} 个条目会归入“未分类”。确认删除？`,
    '删除分组', { type: 'warning' })
  await deleteCategory(group.catId)
  ElMessage.success('分组已删除')
  await Promise.all([loadCats(), loadTags(), loadKb()])
}

async function pass(id) { await auditHouse(id, { pass: 1 }); ElMessage.success('已通过'); loadHouses() }
function openReject(h) { curHouse.value = h; rejectReason.value = ''; rejectDialog.value = true }
async function submitReject() {
  if (!rejectReason.value.trim()) { ElMessage.warning('请填写拒绝原因'); return }
  await auditHouse(curHouse.value.id, { pass: 0, rejectReason: rejectReason.value.trim() })
  ElMessage.success('已拒绝'); rejectDialog.value = false; loadHouses()
}

function openTag(t) { Object.assign(tagForm, t ? { id: t.id, name: t.name, category: t.category } : { id: null, name: '', category: tagCats.value[0]?.name || '' }); tagDialog.value = true }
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
  Object.assign(kbForm, k ? { id: k.id, question: k.question, answer: k.answer, category: k.category, houseId: k.houseId ?? null }
    : { id: null, question: '', answer: '', category: kbCats.value[0]?.name || '', houseId: null })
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

onMounted(() => { loadHouses(); loadCats(); loadTags(); loadKb(); loadQuestions() })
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
        <div style="margin-bottom:12px;display:flex;align-items:center;gap:12px">
          <el-button type="primary" size="small" @click="openTag(null)">新增标签</el-button>
          <el-button size="small" plain @click="openCatDialog('TAG')">＋ 新建分组</el-button>
          <span class="kb-tip">点标签上的「移动」可换分组</span>
        </div>
        <el-collapse class="group-collapse">
          <el-collapse-item v-for="g in tagGroups" :key="g.name" :name="g.name">
            <template #title>
              <div class="group-head">
                <span class="group-title">{{ g.name }}</span>
                <span class="group-count">{{ g.items.length }} 个标签</span>
                <span v-if="g.custom" class="group-ops" @click.stop>
                  <el-button link size="small" @click.stop="renameGroup(g, 'TAG')">重命名</el-button>
                  <el-button link size="small" type="danger" @click.stop="removeGroup(g)">删除</el-button>
                </span>
              </div>
            </template>
            <div class="chip-list">
              <div v-for="t in g.items" :key="t.id" class="tag-chip">
                <span class="chip-name" :title="t.name">{{ t.name }}</span>
                <span class="chip-ops">
                  <el-dropdown trigger="click" @command="name => moveItem('tag', t, name)">
                    <button class="chip-op" title="移动到其他分组" @click.stop><el-icon><Rank /></el-icon></button>
                    <template #dropdown>
                      <el-dropdown-menu>
                        <el-dropdown-item
                          v-for="target in tagGroups"
                          :key="target.name"
                          :command="target.name"
                          :disabled="target.name === g.name"
                        >{{ target.name }}</el-dropdown-item>
                      </el-dropdown-menu>
                    </template>
                  </el-dropdown>
                  <button class="chip-op op-edit" title="编辑标签" @click="openTag(t)"><el-icon><EditPen /></el-icon></button>
                  <button class="chip-op op-del" title="删除标签" @click="delTag(t.id)"><el-icon><Delete /></el-icon></button>
                </span>
              </div>
              <span v-if="!g.items.length" class="empty-hint">暂无标签，可在其他分组「移动」过来</span>
            </div>
          </el-collapse-item>
        </el-collapse>
      </el-tab-pane>

      <el-tab-pane label="知识库管理" name="knowledge">
        <div style="margin-bottom:12px;display:flex;align-items:center;gap:12px">
          <el-button type="primary" size="small" @click="openKb(null)">新增知识</el-button>
          <el-button size="small" plain @click="openCatDialog('KNOWLEDGE')">＋ 新建分类</el-button>
          <span class="kb-tip">点问答上的「移动」可换分类；答案点击行展开</span>
        </div>
        <el-collapse class="group-collapse">
          <el-collapse-item v-for="g in kbGroups" :key="g.name" :name="g.name">
            <template #title>
              <div class="group-head">
                <span class="group-title">{{ g.name }}</span>
                <span class="group-count">{{ g.items.length }} 条问答</span>
                <span v-if="g.custom" class="group-ops" @click.stop>
                  <el-button link size="small" @click.stop="renameGroup(g, 'KNOWLEDGE')">重命名</el-button>
                  <el-button link size="small" type="danger" @click.stop="removeGroup(g)">删除</el-button>
                </span>
              </div>
            </template>
            <div class="kb-row-list">
              <div v-for="k in g.items" :key="k.id" class="kb-row">
                <span class="kb-q" @click="toggleKbRow(k)" :title="k.question">{{ k.id }} · {{ k.question }}</span>
                <span class="group-ops">
                  <el-dropdown trigger="click" @command="name => moveItem('kb', k, name)">
                    <button class="chip-op" title="移动到其他分类" @click.stop><el-icon><Rank /></el-icon></button>
                    <template #dropdown>
                      <el-dropdown-menu>
                        <el-dropdown-item
                          v-for="target in kbGroups"
                          :key="target.name"
                          :command="target.name"
                          :disabled="target.name === g.name"
                        >{{ target.name }}</el-dropdown-item>
                      </el-dropdown-menu>
                    </template>
                  </el-dropdown>
                  <button class="chip-op op-edit" title="编辑知识" @click="openKb(k)"><el-icon><EditPen /></el-icon></button>
                  <button class="chip-op op-del" title="删除知识" @click="delKb(k.id)"><el-icon><Delete /></el-icon></button>
                </span>
                <div class="ans" :class="{ open: expandedKb.has(k.id) }" @click="toggleKbRow(k)">{{ k.answer }}</div>
              </div>
              <span v-if="!g.items.length" class="empty-hint">暂无问答，可在其他分类「移动」过来</span>
            </div>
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

  <el-dialog v-model="catDialog" :title="catKind === 'TAG' ? '新建标签分组' : '新建知识分类'" width="420px">
    <el-input v-model="catForm.name" placeholder="输入分组名，如：交通" maxlength="20" />
    <template #footer>
      <el-button @click="catDialog = false">取消</el-button>
      <el-button type="primary" @click="saveCat">创建</el-button>
    </template>
  </el-dialog>

  <el-dialog v-model="tagDialog" :title="tagForm.id ? '编辑标签' : '新增标签'" width="420px">
    <el-form label-width="60px">
      <el-form-item label="名称"><el-input v-model="tagForm.name" /></el-form-item>
      <el-form-item label="分组">
        <el-select v-model="tagForm.category" placeholder="选择分组（可选）" clearable style="width:100%">
          <el-option v-for="g in tagCats" :key="g.id" :label="g.name" :value="g.name" />
        </el-select>
      </el-form-item>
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
      <el-form-item label="分类">
        <el-select v-model="kbForm.category" placeholder="选择分类（可选）" clearable style="width:100%">
          <el-option v-for="g in kbCats" :key="g.id" :label="g.name" :value="g.name" />
        </el-select>
      </el-form-item>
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
.group-head { display: flex; align-items: center; flex: 1; min-width: 0; }
.group-title { font-weight: 600; color: #444; }
.group-count { margin-left: 10px; color: #999; font-size: 12px; }
.group-ops { margin-left: auto; visibility: hidden; }
.group-head:hover .group-ops { visibility: visible; }
/* 知识行上的操作图标常显（组标题的重命名/删除仍保留 hover 显示） */
.kb-row .group-ops { visibility: visible; }

.chip-list { display: flex; flex-wrap: wrap; gap: 8px; padding: 4px 0; }
.tag-chip {
  display: inline-flex;
  align-items: center;
  position: relative;
  padding: 4px 12px;
  background: #f5f6f8;
  border: 1px solid #e4e7ed;
  border-radius: 16px;
  font-size: 13px;
}
.chip-name {
  color: #333;
  max-width: 220px;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
/* 操作图标：常显、加粗加深，与标签名视觉分离 */
.chip-ops {
  display: inline-flex;
  align-items: center;
  gap: 2px;
  margin-left: 4px;
}
.chip-op {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  width: 24px;
  height: 24px;
  border: none;
  border-radius: 5px;
  background: transparent;
  color: #555;
  cursor: pointer;
  font-size: 16px;
}
.chip-op .el-icon { font-weight: 700; }
.chip-op:hover { background: #e9ebee; color: #409eff; }
.chip-op.op-edit:hover { background: #ecf5ff; color: #409eff; }
.chip-op.op-del:hover { background: #fef0f0; color: #f56c6c; }
.empty-hint { color: #bbb; font-size: 12px; padding: 6px; }

.kb-row-list { display: flex; flex-direction: column; gap: 6px; padding: 4px 0; }
.kb-row {
  padding: 6px 10px;
  background: #fafbfc;
  border: 1px solid #f0f1f3;
  border-radius: 6px;
}
.kb-q { color: #333; font-size: 13px; }
.ans {
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
  color: #777;
  font-size: 12px;
  white-space: pre-line;
  word-break: break-all;
  cursor: pointer;
}
.ans.open { -webkit-line-clamp: unset; }
.aq { color: #555; }
</style>
