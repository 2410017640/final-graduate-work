<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { publishHouse, updateHouse, myHouses, listTags } from '../api'

const route = useRoute()
const router = useRouter()
const editId = route.params.id ? Number(route.params.id) : null

const tags = ref([])
const saving = ref(false)

const form = reactive({
  title: '', description: '', address: '', area: null, roomCount: null, hallCount: null,
  rent: null, rentType: 1, orientation: '', floor: null, totalFloor: null, images: '', tagIds: []
})

// 朝向只允许标准方位词，与后端校验一致
const orientations = ['东', '南', '西', '北', '东南', '西南', '东北', '西北', '南北', '东西', '东西南北']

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
  }
})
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
      </el-form-item>
      <el-button type="primary" :loading="saving" @click="save">{{ editId ? '保存' : '发布' }}</el-button>
      <el-button @click="router.push('/manage')">返回</el-button>
    </el-form>
  </el-card>
</template>

<style scoped>
</style>
