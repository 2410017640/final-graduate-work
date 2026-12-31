<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  myHouses, offlineHouse, onlineHouse, deleteHouse,
  listKnowledge, createKnowledge, updateKnowledge, deleteKnowledge
} from '../api'

const router = useRouter()
const active = ref('houses')
const houses = ref([])
const knowledges = ref([])
const kbDialog = ref(false)
const kbForm = reactive({ id: null, houseId: null, question: '', answer: '', category: '' })

const statusMap = { 0: '待审核', 1: '已通过', 2: '已拒绝', 3: '已下架' }
const statusType = { 0: 'warning', 1: 'success', 2: 'danger', 3: 'info' }

async function loadHouses() { houses.value = await myHouses() }
async function loadKnowledge() {
  const list = await listKnowledge({})
  knowledges.value = list.filter(item => item.houseId != null)
}

async function off(id) { await offlineHouse(id); ElMessage.success('已下架'); loadHouses() }
async function on(id) { await onlineHouse(id); ElMessage.success('已重新上架'); loadHouses() }
async function del(id) {
  await ElMessageBox.confirm('确认删除该房源？', '提示', { type: 'warning' })
  await deleteHouse(id); ElMessage.success('已删除'); loadHouses()
}

function openKnowledge(item) {
  Object.assign(kbForm, item
    ? { id: item.id, houseId: item.houseId, question: item.question, answer: item.answer, category: item.category }
    : { id: null, houseId: houses.value[0]?.id || null, question: '', answer: '', category: '' })
  kbDialog.value = true
}

async function saveKnowledge() {
  if (!kbForm.houseId) { ElMessage.warning('请选择关联房源'); return }
  if (!kbForm.question.trim() || !kbForm.answer.trim()) { ElMessage.warning('请填写问题和答案'); return }
  const payload = { houseId: kbForm.houseId, question: kbForm.question.trim(), answer: kbForm.answer.trim(), category: kbForm.category }
  if (kbForm.id) await updateKnowledge(kbForm.id, payload)
  else await createKnowledge(payload)
  ElMessage.success('房源知识已保存')
  kbDialog.value = false
  loadKnowledge()
}

async function removeKnowledge(id) {
  await ElMessageBox.confirm('确认删除这条房源知识？', '提示', { type: 'warning' })
  await deleteKnowledge(id)
  ElMessage.success('已删除')
  loadKnowledge()
}

onMounted(() => { loadHouses(); loadKnowledge() })
</script>

<template>
  <div class="page manage">
    <el-card>
      <el-tabs v-model="active">
        <el-tab-pane label="我的房源" name="houses">
          <div class="toolbar">
            <el-button type="primary" @click="router.push('/house-edit')">发布房源</el-button>
          </div>
          <el-table :data="houses" border>
            <el-table-column prop="id" label="ID" width="60" />
            <el-table-column prop="title" label="标题" min-width="180" show-overflow-tooltip />
            <el-table-column prop="rent" label="月租(元)" width="90" />
            <el-table-column label="状态" width="90">
              <template #default="{ row }"><el-tag :type="statusType[row.status]">{{ statusMap[row.status] }}</el-tag></template>
            </el-table-column>
            <el-table-column label="操作" width="250">
              <template #default="{ row }">
                <el-button size="small" type="primary" @click="router.push('/house-edit/' + row.id)">编辑</el-button>
                <el-button v-if="row.status === 1" size="small" @click="off(row.id)">下架</el-button>
                <el-button v-if="row.status === 3" size="small" type="success" @click="on(row.id)">上架</el-button>
                <el-button size="small" type="danger" @click="del(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!houses.length" description="还没有房源，点上方按钮发布第一套" :image-size="60" />
        </el-tab-pane>
        <el-tab-pane label="房源知识" name="knowledge">
          <div class="toolbar">
            <el-button type="primary" @click="openKnowledge(null)" :disabled="!houses.length">新增房源知识</el-button>
            <span class="tip">每套房源维护自己的知识，AI 问答只引用这里的内容</span>
          </div>
          <el-table :data="knowledges" border>
            <el-table-column prop="houseId" label="房源" width="75" />
            <el-table-column prop="question" label="问题" min-width="180" show-overflow-tooltip />
            <el-table-column prop="answer" label="答案" min-width="260" show-overflow-tooltip />
            <el-table-column prop="category" label="分类" width="100" />
            <el-table-column label="操作" width="150">
              <template #default="{ row }">
                <el-button size="small" @click="openKnowledge(row)">编辑</el-button>
                <el-button size="small" type="danger" @click="removeKnowledge(row.id)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <el-empty v-if="!knowledges.length" description="还没有房源知识，请补充租客常问信息" :image-size="60" />
        </el-tab-pane>
      </el-tabs>
    </el-card>

    <el-dialog v-model="kbDialog" :title="kbForm.id ? '编辑房源知识' : '新增房源知识'" width="520px">
      <el-form label-width="70px">
        <el-form-item label="房源" required>
          <el-select v-model="kbForm.houseId" style="width:100%">
            <el-option v-for="house in houses" :key="house.id" :label="`#${house.id} ${house.title}`" :value="house.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="问题" required><el-input v-model="kbForm.question" placeholder="如：附近可以钓鱼吗？" /></el-form-item>
        <el-form-item label="答案" required><el-input v-model="kbForm.answer" type="textarea" :rows="4" placeholder="如：房源旁边有池塘，房东允许垂钓。" /></el-form-item>
        <el-form-item label="分类"><el-input v-model="kbForm.category" placeholder="如：周边环境/设施/租赁规则" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="kbDialog = false">取消</el-button>
        <el-button type="primary" @click="saveKnowledge">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.manage { max-width: 1100px; margin: 0 auto; }
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.tip { color: #999; font-size: 12px; }
</style>
