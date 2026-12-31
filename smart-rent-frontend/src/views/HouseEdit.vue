<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { publishHouse, updateHouse, myHouses, listTags, listKnowledge, listCategories, createKnowledge, updateKnowledge, deleteKnowledge, aiSuggestTags } from '../api'

const route = useRoute()
const router = useRouter()
const editId = route.params.id ? Number(route.params.id) : null

const tags = ref([])
const saving = ref(false)
const suggested = ref([]) // AI 根据标题/描述推荐的标签

const form = reactive({
  title: '', description: '', address: '', area: null, roomCount: null, hallCount: null,
  rent: null, rentType: 1, orientation: '', floor: null, totalFloor: null, images: '', tagIds: []
})

// 朝向只允许标准方位词，与后端校验一致
const orientations = ['东', '南', '西', '北', '东南', '西南', '东北', '西北', '南北', '东西']

function checkForm() {
  if (!form.title.trim()) { ElMessage.warning('请填写标题'); return false }
  if (form.area == null || form.area <= 0) { ElMessage.warning('请填写面积（大于 0）'); return false }
  if (form.roomCount == null || form.roomCount < 1) { ElMessage.warning('请填写室数（至少 1）'); return false }
  if (form.hallCount == null || form.hallCount < 0) { ElMessage.warning('请填写厅数'); return false }
  if (form.rent == null || form.rent <= 0) { ElMessage.warning('请填写月租（大于 0）'); return false }
  if (form.floor != null && form.floor < 1) { ElMessage.warning('楼层不能小于 1'); return false }
  if (form.totalFloor != null && form.totalFloor < 1) { ElMessage.warning('总楼层不能小于 1'); return false }
  if (form.floor != null && form.totalFloor != null && form.floor > form.totalFloor) {
    ElMessage.warning('楼层不能高于总楼层'); return false
  }
  if (form.orientation && !orientations.includes(form.orientation)) {
    ElMessage.warning('朝向请从下拉框中选择'); return false
  }
  return true
}

async function save() {
  if (!checkForm()) return
  saving.value = true
  try {
    if (editId) {
      await updateHouse(editId, form)
      ElMessage.success('已保存，房源进入待审核，管理员通过后重新上架')
    } else {
      await publishHouse(form)
      ElMessage.success('已发布，等待审核')
    }
    router.push('/manage')
  } finally {
    saving.value = false
  }
}

onMounted(async () => {
  tags.value = await listTags()
  if (editId) {
    const list = await myHouses()
    const h = list.find(x => x.id === editId)
    if (h) {
      Object.assign(form, {
        title: h.title, description: h.description, address: h.address, area: h.area,
        roomCount: h.roomCount, hallCount: h.hallCount, rent: h.rent, rentType: h.rentType || 1,
        orientation: h.orientation, floor: h.floor, totalFloor: h.totalFloor, images: h.images,
        tagIds: (h.tags || []).map(t => t.id)
      })
    }
    await loadKb()
  }
})

// ===== 房源知识库（仅编辑模式可见）=====
// 发布房源后默认沿用管理员维护的公共知识库；房主在这里可以为本房源补充/覆盖问答
const defaultKb = ref([])   // houseId 为空 = 管理员公共默认知识（只读）
const houseKb = ref([])     // houseId === editId = 本房源知识（可增删改）
const defaultKbCats = ref([]) // 管理员维护的知识分类（与管理后台同步）
const expandedKb = ref({})  // 答案过长点击展开
const kbDialogVisible = ref(false)
const kbEditingId = ref(null) // null=新增（含覆盖预填），否则是编辑本房源知识
const kbForm = reactive({ question: '', answer: '', category: '房源' })

// 默认知识按管理员分类分组；管理员在后台新建/重命名/删除分类后，这里自动跟着变
// 未分类兜底收容 category 为空或不在自定义分组里的条目，保证不丢
const defaultKbGroups = computed(() => {
  const names = new Set(defaultKbCats.value.map(c => c.name))
  const groups = [
    ...defaultKbCats.value.map(c => ({ name: c.name })),
    { name: '未分类' },
  ]
  return groups.map(g => ({
    name: g.name,
    items: defaultKb.value.filter(k => (g.name === '未分类'
      ? !k.category || !k.category.trim() || !names.has(k.category)
      : k.category === g.name)),
  })).filter(g => g.items.length)
})

async function loadKb() {
  // 后端对房主按 houseId 过滤时返回：本房源知识 + 公共默认知识，前端按 houseId 拆分
  const all = await listKnowledge({ houseId: editId })
  defaultKb.value = (all || []).filter(k => !k.houseId)
  houseKb.value = (all || []).filter(k => k.houseId === editId)
  try {
    defaultKbCats.value = await listCategories('KNOWLEDGE')
  } catch (e) { /* 分组接口失败时退化为单列表 */ }
}

// 把默认知识预填进对话框，保存后写入本房源的覆盖答案（不动管理员默认知识）
// 若本房源已有同问题的覆盖答案，则直接编辑那一条
function editAnswer(item) {
  const existing = houseKb.value.find(k => k.question === item.question)
  kbEditingId.value = existing ? existing.id : null
  kbForm.question = item.question
  kbForm.answer = existing ? existing.answer : item.answer
  kbForm.category = item.category || '房源'
  kbDialogVisible.value = true
}

function addKb() {
  kbEditingId.value = null
  kbForm.question = ''
  kbForm.answer = ''
  kbForm.category = '房源'
  kbDialogVisible.value = true
}

function editKb(item) {
  kbEditingId.value = item.id
  kbForm.question = item.question
  kbForm.answer = item.answer
  kbForm.category = item.category || '房源'
  kbDialogVisible.value = true
}

async function saveKb() {
  if (!kbForm.question.trim()) { ElMessage.warning('请填写问题'); return }
  if (!kbForm.answer.trim()) { ElMessage.warning('请填写答案'); return }
  // 防重复：本房源已有同问题（且不是正在编辑的这条）时拒绝保存
  const dup = houseKb.value.find(k => k.id !== kbEditingId.value && k.question === kbForm.question.trim())
  if (dup) {
    ElMessage.warning('本房源已有相同问题的知识，请在列表中直接编辑那条')
    return
  }
  const payload = { houseId: editId, question: kbForm.question.trim(), answer: kbForm.answer.trim(), category: kbForm.category }
  if (kbEditingId.value) {
    await updateKnowledge(kbEditingId.value, payload)
    ElMessage.success('知识已更新')
  } else {
    await createKnowledge(payload)
    ElMessage.success('知识已添加，本房源问答将优先使用')
  }
  kbDialogVisible.value = false
  await loadKb()
}

async function delKb(item) {
  await deleteKnowledge(item.id)
  ElMessage.success('已删除')
  await loadKb()
}

// ===== 相似问题联想：输入时从"本房源知识 + 系统默认知识"里找相近问答，避免重复添加 =====
function simScore(q, question) {
  if (!question) return 0
  const query = q.trim()
  if (question === query) return 100
  if (question.includes(query)) return 80 - question.indexOf(query)
  if (query.includes(question)) return 60
  let s = 0
  for (const seg of query.split(/[ \t，,。？?、]/).filter(x => x.length >= 2)) {
    if (question.includes(seg)) s += 20
  }
  return s
}

function querySimilarKb(queryString, cb) {
  const q = (queryString || '').trim()
  if (!q || q.length < 2) { cb([]); return }
  // 本房源知识在前，默认知识在后，各带来源标记
  const pool = [
    ...houseKb.value.map(k => ({ ...k, source: 'house', value: k.question })),
    ...defaultKb.value.map(k => ({ ...k, source: 'default', value: k.question })),
  ]
  cb(pool
    .map(k => ({ ...k, score: simScore(q, k.question) }))
    .filter(k => k.score > 0)
    .sort((a, b) => b.score - a.score)
    .slice(0, 6))
}

function onPickSimilar(item) {
  if (item.source === 'house') {
    // 本房源已有：直接切换为编辑那条，避免再建一条重复的
    kbEditingId.value = item.id
    kbForm.question = item.question
    kbForm.answer = item.answer
    kbForm.category = item.category || '房源'
    ElMessage.info('本房源已有该问答，已切换为编辑那条')
  } else {
    // 默认知识：带入默认答案作底稿，保存后成为本房源覆盖答案
    kbEditingId.value = null
    if (!kbForm.answer.trim()) kbForm.answer = item.answer
    kbForm.category = item.category || '房源'
    ElMessage.info('已带入默认答案，保存后将成为本房源的覆盖答案')
  }
}

// ===== AI 标签推荐：根据标题/描述从预设标签库挑选 =====
async function suggest() {
  if (!form.title && !form.description) { ElMessage.warning('先填写标题或描述'); return }
  suggested.value = await aiSuggestTags({ title: form.title, description: form.description })
  if (!suggested.value.length) ElMessage.info('没有从标签库中匹配到合适的标签')
}

function addTag(t) {
  if (!form.tagIds.includes(t.id)) form.tagIds.push(t.id)
}
</script>

<template>
  <el-card>
    <h3>{{ editId ? '编辑房源' : '发布房源' }}</h3>
    <el-form label-width="90px" style="max-width:700px">
      <el-form-item label="标题" required><el-input v-model="form.title" maxlength="100" show-word-limit /></el-form-item>
      <el-form-item label="描述"><el-input v-model="form.description" type="textarea" :rows="3" placeholder="如：附近有池塘，可以钓鱼" /></el-form-item>
      <el-form-item label="地址"><el-input v-model="form.address" maxlength="200" /></el-form-item>
      <el-row>
        <el-col :span="8"><el-form-item label="面积(㎡)" required><el-input-number v-model="form.area" :min="5" :max="2000" :controls="false" style="width:120px" /></el-form-item></el-col>
        <el-col :span="8"><el-form-item label="室数" required><el-input-number v-model="form.roomCount" :min="1" :max="10" :controls="false" style="width:120px" /></el-form-item></el-col>
        <el-col :span="8"><el-form-item label="厅数"><el-input-number v-model="form.hallCount" :min="0" :max="10" :controls="false" style="width:120px" /></el-form-item></el-col>
      </el-row>
      <el-form-item label="月租(元)" required><el-input-number v-model="form.rent" :min="100" :max="100000" :controls="false" style="width:160px" /></el-form-item>
      <el-form-item label="租赁方式">
        <el-radio-group v-model="form.rentType">
          <el-radio :value="1">整租</el-radio>
          <el-radio :value="2">合租</el-radio>
        </el-radio-group>
      </el-form-item>
      <el-row>
        <el-col :span="12">
          <el-form-item label="朝向">
            <el-select v-model="form.orientation" placeholder="请选择朝向" clearable style="width:160px">
              <el-option v-for="o in orientations" :key="o" :label="o" :value="o" />
            </el-select>
          </el-form-item>
        </el-col>
        <el-col :span="6"><el-form-item label="楼层"><el-input-number v-model="form.floor" :min="1" :max="200" :controls="false" style="width:100px" /></el-form-item></el-col>
        <el-col :span="6"><el-form-item label="总楼层"><el-input-number v-model="form.totalFloor" :min="1" :max="200" :controls="false" style="width:100px" /></el-form-item></el-col>
      </el-row>
      <el-form-item label="标签">
        <el-select v-model="form.tagIds" multiple placeholder="选择标签" style="width:100%">
          <el-option v-for="t in tags" :key="t.id" :label="t.name" :value="t.id" />
        </el-select>
        <div style="margin-top:8px">
          <el-button size="small" plain @click="suggest">✨ AI 根据标题/描述推荐标签</el-button>
          <div v-if="suggested.length" style="margin-top:8px">
            <span class="sug-tip">AI 推荐（点击添加）：</span>
            <el-tag v-for="t in suggested" :key="t.id" class="sug" @click="addTag(t)">{{ t.name }}</el-tag>
          </div>
        </div>
      </el-form-item>
      <el-button type="primary" :loading="saving" @click="save">{{ editId ? '保存' : '发布' }}</el-button>
      <el-button @click="router.push('/manage')">返回</el-button>

      <!-- 房源知识库（仅编辑模式）：发布后默认用管理员公共知识库，房主可在此覆盖/补充 -->
      <template v-if="editId">
        <el-divider content-position="left">房源知识库（AI 问答）</el-divider>
        <p class="kb-tip">
          本房源当前使用系统默认知识库回答。可以在下面添加本房源专属问答，或对默认问题给出覆盖答案；
          本房源的知识会优先于默认知识库使用。公共默认知识由管理员维护，此处仅供查看。
        </p>

        <!-- 本房源知识：可增删改 -->
        <div class="kb-section-title">本房源知识</div>
        <el-table :data="houseKb" size="small" empty-text="暂无本房源知识，点击下方按钮添加">
          <el-table-column prop="question" label="问题" min-width="180" show-overflow-tooltip />
          <el-table-column label="答案" min-width="260">
            <template #default="{ row }">
              <span class="kb-answer" :class="{ open: expandedKb['h' + row.id] }" @click="expandedKb['h' + row.id] = !expandedKb['h' + row.id]">{{ row.answer }}</span>
            </template>
          </el-table-column>
          <el-table-column prop="category" label="分类" width="90" />
          <el-table-column label="操作" width="120">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="editKb(row)">编辑</el-button>
              <el-button link type="danger" size="small" @click="delKb(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
        <el-button size="small" type="primary" plain style="margin-top:8px" @click="addKb">添加本房源知识</el-button>

        <!-- 管理员公共默认知识：按管理员的分类分组折叠，只读查看，可一键编辑本房源回答 -->
        <div class="kb-section-title" style="margin-top:18px">系统默认知识（管理员维护，只读）</div>
        <el-collapse class="kb-collapse">
          <el-collapse-item :title="'展开查看全部默认问答（共 ' + defaultKb.length + ' 条）'" name="kb">
            <el-collapse class="kb-cat-collapse">
              <el-collapse-item v-for="g in defaultKbGroups" :key="g.name" :name="g.name">
                <template #title>
                  <span class="kb-cat-title">{{ g.name }}</span>
                  <span class="kb-cat-count">{{ g.items.length }} 条</span>
                </template>
                <el-table :data="g.items" size="small" empty-text="暂无默认知识">
                  <el-table-column prop="question" label="问题" min-width="180" show-overflow-tooltip />
                  <el-table-column label="答案" min-width="220">
                    <template #default="{ row }">
                      <span class="kb-answer" :class="{ open: expandedKb['d' + row.id] }" @click="expandedKb['d' + row.id] = !expandedKb['d' + row.id]">{{ row.answer }}</span>
                    </template>
                  </el-table-column>
                  <el-table-column label="操作" width="110">
                    <template #default="{ row }">
                      <el-button link type="warning" size="small" @click="editAnswer(row)">编辑回答</el-button>
                    </template>
                  </el-table-column>
                </el-table>
              </el-collapse-item>
            </el-collapse>
            <p class="kb-tip" style="margin-top:6px">分类分组由管理员在后台维护，此处自动同步；点“编辑回答”会以默认答案为底稿生成一条本房源的专属答案，不影响管理员的默认知识。</p>
          </el-collapse-item>
        </el-collapse>
      </template>
      <p v-else class="kb-tip" style="margin-top:8px">房源发布成功后，可在编辑页为本房源配置专属知识库。</p>
    </el-form>

    <!-- 知识编辑对话框 -->
    <el-dialog v-model="kbDialogVisible" :title="kbEditingId ? '编辑本房源知识' : '添加本房源知识'" width="520px">
      <el-form label-width="60px">
        <el-form-item label="问题">
          <el-autocomplete
            v-model="kbForm.question"
            :fetch-suggestions="querySimilarKb"
            placeholder="输入问题，会自动联想相近的已有问答"
            style="width:100%"
            @select="onPickSimilar"
          >
            <template #default="{ item }">
              <div class="sug-row">
                <span class="sug-q">{{ item.question }}</span>
                <el-tag size="small" :type="item.source === 'house' ? 'success' : 'info'" class="sug-src">{{ item.source === 'house' ? '本房源已有' : '默认知识' }}</el-tag>
              </div>
            </template>
          </el-autocomplete>
        </el-form-item>
        <el-form-item label="答案"><el-input v-model="kbForm.answer" type="textarea" :rows="4" maxlength="1000" /></el-form-item>
        <el-form-item label="分类"><el-input v-model="kbForm.category" maxlength="20" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="kbDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="saveKb">保存</el-button>
      </template>
    </el-dialog>
  </el-card>
</template>

<style scoped>
.kb-tip { color: #999; font-size: 13px; margin: 6px 0 12px; }
.kb-section-title { font-weight: 600; color: #555; font-size: 14px; margin-bottom: 6px; }
.kb-answer {
  display: -webkit-box;
  -webkit-line-clamp: 1;
  -webkit-box-orient: vertical;
  overflow: hidden;
  cursor: pointer;
  white-space: pre-wrap;
}
.kb-answer.open { -webkit-line-clamp: unset; }
.sug { cursor: pointer; margin: 0 6px 6px 0; }
.sug-tip { color: #999; font-size: 13px; margin-right: 6px; }
.kb-collapse { border-top: none; }
.kb-cat-collapse { border: 1px solid #ebeef5; border-radius: 4px; }
.kb-cat-collapse .el-collapse-item__header { background: #fafbfc; font-size: 13px; padding: 0 10px; }
.kb-cat-title { font-weight: 600; color: #555; }
.kb-cat-count { margin-left: 8px; color: #999; font-size: 12px; }
.sug-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; line-height: 22px; }
.sug-q { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.sug-src { flex-shrink: 0; }
</style>
