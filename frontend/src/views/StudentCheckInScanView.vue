<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { studentApi, type BookingItem } from '../api/modules'

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const success = ref(false)
const errorMessage = ref('')
const booking = ref<BookingItem | null>(null)

const normalizeTime = (value?: string) => (value ? value.slice(0, 5) : '--')

const confirm = async () => {
  const token = typeof route.query.token === 'string' ? route.query.token : ''
  if (!token) {
    errorMessage.value = '签到二维码缺少有效 token'
    loading.value = false
    return
  }

  try {
    booking.value = await studentApi.confirmCheckIn(token)
    success.value = true
    ElMessage.success('签到成功')
  } catch (error: any) {
    errorMessage.value = error?.response?.data?.message || error?.message || '签到失败，请重新扫码'
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  await confirm()
})
</script>

<template>
  <div class="checkin-page">
    <div class="checkin-shell glass-panel">
      <p class="eyebrow">Student Check-in</p>
      <h1>扫码签到结果</h1>

      <div v-if="loading" class="checkin-state">
        <el-skeleton :rows="4" animated />
      </div>

      <div v-else-if="success && booking" class="checkin-state success">
        <h2>签到成功</h2>
        <p>{{ booking.courtName }}</p>
        <p>{{ booking.bookingDate }} {{ normalizeTime(booking.startTime) }} - {{ normalizeTime(booking.endTime) }}</p>
        <el-button type="primary" @click="router.push('/student')">返回学生工作台</el-button>
      </div>

      <div v-else class="checkin-state failure">
        <h2>签到失败</h2>
        <p>{{ errorMessage }}</p>
        <el-button type="primary" plain @click="router.push('/student')">返回学生工作台</el-button>
      </div>
    </div>
  </div>
</template>

<style scoped>
.checkin-page {
  min-height: 100svh;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 24px;
}

.checkin-shell {
  width: min(520px, 100%);
  padding: 32px;
  display: grid;
  gap: 18px;
}

.checkin-shell h1 {
  margin: 0;
  color: var(--navy);
  font-size: 36px;
}

.checkin-state {
  display: grid;
  gap: 12px;
}

.checkin-state h2 {
  margin: 0;
  color: var(--navy);
}

.success h2 {
  color: #227351;
}

.failure h2 {
  color: #b24f4b;
}
</style>
