<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { myHouses, offlineHouse, onlineHouse, deleteHouse } from '../api'

const router = useRouter()
const houses = ref([])

const statusMap = { 0: '待审核', 1: '已通过', 2: '已拒绝', 3: '已下架' }
const statusType = { 0: 'warning', 1: 'success', 2: 'danger', 3: 'info' }

async function loadHouses() { houses.value = await myHouses() }

async function off(id) { await offlineHouse(id); ElMessage.success('已下架'); loadHouses() }
async function on(id) { await onlineHouse(id); ElMessage.success('已重新上架'); loadHouses() }
async function del(id) {
  await ElMessageBox.confirm('确认删除该房源？', '提示', { type: 'warning' })
  await deleteHouse(id); ElMessage.success('已删除'); loadHouses()
}

onMounted(loadHouses)
</script>

<template>
  <div class="page manage">
    <el-card>
      <div class="toolbar">
        <el-button type="primary" @click="router.push('/house-edit')">发布房源</el-button>
      </div>
      <el-table v-loading="!houses" :data="houses" border>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column label="标题" min-width="180">
          <template #default="{ row }">
            <div>{{ row.title }}</div>
            <div v-if="row.status === 2 && row.rejectReason" class="reject-reason">
              拒绝原因：{{ row.rejectReason }}
            </div>
          </template>
        </el-table-column>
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
      <el-empty v-if="houses && !houses.length" description="还没有房源，点上方按钮发布第一套" :image-size="60" />
    </el-card>
  </div>
</template>

<style scoped>
.manage { max-width: 1100px; margin: 0 auto; }
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 12px; }
.reject-reason { color: #f56c6c; font-size: 12px; margin-top: 4px; }
</style>
