<script setup>
import { ref, computed, onMounted } from 'vue'
import { myAppointments, receivedAppointments, confirmAppointment, cancelAppointment } from '../api'
import { auth } from '../store/auth'
import { ElMessage, ElMessageBox } from 'element-plus'

const role = computed(() => auth.role)
const isLandlord = computed(() => role.value === 'LANDLORD')

const list = ref([])
const loading = ref(false)

const statusMap = { 0: '待确认', 1: '已确认', 2: '已取消', 3: '已完成' }
const statusType = { 0: 'warning', 1: 'success', 2: 'info', 3: 'primary' }

async function load() {
  loading.value = true
  try {
    list.value = isLandlord.value ? await receivedAppointments() : await myAppointments()
  } finally {
    loading.value = false
  }
}

async function confirm(id) {
  await confirmAppointment(id)
  ElMessage.success('已确认预约')
  load()
}

async function cancel(id) {
  await ElMessageBox.confirm('确定取消这条预约吗？', '提示', { type: 'warning' })
  await cancelAppointment(id)
  ElMessage.success('已取消')
  load()
}

onMounted(load)
</script>

<template>
  <div>
    <el-card v-loading="loading">
      <h3>{{ isLandlord ? '收到的预约' : '我的预约' }}</h3>
      <el-table :data="list" border>
        <el-table-column prop="id" label="ID" width="60" />
        <el-table-column prop="houseId" label="房源ID" width="80" />
        <el-table-column v-if="isLandlord" prop="tenantId" label="租客ID" width="80" />
        <el-table-column prop="appointmentTime" label="预约时间" />
        <el-table-column prop="message" label="留言" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <el-tag :type="statusType[row.status]">{{ statusMap[row.status] }}</el-tag>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="160">
          <template #default="{ row }">
            <template v-if="isLandlord">
              <el-button v-if="row.status === 0" type="success" size="small" @click="confirm(row.id)">确认</el-button>
              <el-button v-if="row.status === 0" size="small" @click="cancel(row.id)">取消</el-button>
            </template>
            <el-button v-else-if="row.status === 0" size="small" @click="cancel(row.id)">取消</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!loading && !list.length" :description="isLandlord ? '暂无收到的预约' : '暂无预约'" />
    </el-card>
  </div>
</template>
