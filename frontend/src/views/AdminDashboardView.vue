<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  adminApi,
  type BookingItem,
  type CourtItem,
  type CourtUsageStat,
  type ReviewAssistItem,
  type RiskBookingItem,
  type SaveCourtPayload,
  type StatsOverview,
} from '../api/modules'
import {
  getBookingStatusLabel,
  getBookingStatusTagType,
  getCheckInStatusLabel,
  getCheckInStatusTagType,
} from '../constants/booking'
import { useAuthStore } from '../stores/auth'

const router = useRouter()
const authStore = useAuthStore()

const activeTab = ref('review')
const pageSize = 10

const reviewCurrent = ref(1)
const reviewTotal = ref(0)
const historyCurrent = ref(1)
const historyTotal = ref(0)
const courtCurrent = ref(1)
const courtTotal = ref(0)
const riskCurrent = ref(1)
const riskTotal = ref(0)
const usageCurrent = ref(1)
const usageTotal = ref(0)

const loading = reactive({
  stats: false,
  bookings: false,
  courts: false,
  saveCourt: false,
  reviewAssist: false,
  risks: false,
  attendance: false,
  usage: false,
})

const stats = ref<StatsOverview>({
  totalCount: 0,
  pendingCount: 0,
  approvedCount: 0,
  rejectedCount: 0,
  cancelledCount: 0,
  activeCourtCount: 0,
})

const usageStats = ref<CourtUsageStat[]>([])
const reviewBookings = ref<BookingItem[]>([])
const historyBookings = ref<BookingItem[]>([])
const courts = ref<CourtItem[]>([])
const reviewAssistItems = ref<ReviewAssistItem[]>([])
const riskBookings = ref<RiskBookingItem[]>([])

const historyFilter = reactive({
  status: '',
  bookingDate: '',
  userName: '',
})

const courtDialogVisible = ref(false)
const editingCourtId = ref<number | null>(null)
const courtForm = reactive<SaveCourtPayload>({
  courtNo: '',
  courtName: '',
  location: '',
  openStatus: 1,
  description: '',
})

const reviewAssistMap = computed(() =>
  reviewAssistItems.value.reduce<Record<number, ReviewAssistItem>>((result, item) => {
    result[item.bookingId] = item
    return result
  }, {}),
)

const usageColorPalette = ['#c78b3c', '#0f2a44', '#3f6f9f', '#6b8f5a', '#d7b06a', '#7d91a7', '#b96f52', '#91a8bf', '#4d5f73', '#e2cda0']

const highRiskCount = computed(() => riskBookings.value.filter((item) => item.riskScore >= 70).length)
const reviewDefaultCount = computed(() => reviewAssistItems.value.filter((item) => item.defaultSelected).length)
const usageGrandTotal = computed(() => usageStats.value.reduce((sum, item) => sum + Number(item.usageCount || 0), 0))
const usageChartLegend = computed(() => {
  const total = usageGrandTotal.value || 1
  return usageStats.value.map((item, index) => ({
    ...item,
    color: usageColorPalette[index % usageColorPalette.length],
    percent: Math.round((Number(item.usageCount || 0) / total) * 1000) / 10,
  }))
})
const usageChartStyle = computed(() => {
  if (!usageChartLegend.value.length || usageGrandTotal.value <= 0) {
    return {
      background: 'conic-gradient(#e7edf3 0deg 360deg)',
    }
  }

  let currentAngle = 0
  const segments = usageChartLegend.value.map((item, index) => {
    const angle = index === usageChartLegend.value.length - 1
      ? 360 - currentAngle
      : Math.max(6, (item.percent / 100) * 360)
    const start = currentAngle
    const end = Math.min(360, currentAngle + angle)
    currentAngle = end
    return `${item.color} ${start}deg ${end}deg`
  })

  if (currentAngle < 360) {
    segments.push(`#e7edf3 ${currentAngle}deg 360deg`)
  }

  return {
    background: `conic-gradient(${segments.join(', ')})`,
  }
})

const overviewCards = computed(() => [
  { label: '待审核预约', value: stats.value.pendingCount, note: 'AI 给出默认处理建议' },
  { label: '高风险预约', value: highRiskCount.value, note: '需要重点复核' },
  { label: '推荐保留', value: reviewDefaultCount.value, note: '当前页中的优先保留项' },
  { label: '开放场地', value: stats.value.activeCourtCount, note: '当前可分配资源' },
])

const loadStats = async () => {
  loading.stats = true
  try {
    stats.value = await adminApi.statsOverview()
  } finally {
    loading.stats = false
  }
}

const loadReviewBookings = async () => {
  loading.bookings = true
  try {
    const page = await adminApi.bookings({ current: reviewCurrent.value, size: pageSize, status: 'PENDING' })
    reviewBookings.value = page.records
    reviewTotal.value = Number(page.total || 0)
  } finally {
    loading.bookings = false
  }
}

const loadReviewAssist = async () => {
  loading.reviewAssist = true
  try {
    const page = await adminApi.reviewAssist({ current: reviewCurrent.value, size: pageSize })
    reviewAssistItems.value = page.records
  } finally {
    loading.reviewAssist = false
  }
}

const loadHistoryBookings = async () => {
  loading.bookings = true
  try {
    const page = await adminApi.bookings({
      current: historyCurrent.value,
      size: pageSize,
      status: historyFilter.status || undefined,
      bookingDate: historyFilter.bookingDate || undefined,
      userName: historyFilter.userName || undefined,
    })
    historyBookings.value = page.records
    historyTotal.value = Number(page.total || 0)
  } finally {
    loading.bookings = false
  }
}

const loadCourts = async () => {
  loading.courts = true
  try {
    const page = await adminApi.courts({ current: courtCurrent.value, size: pageSize })
    courts.value = page.records
    courtTotal.value = Number(page.total || 0)
  } finally {
    loading.courts = false
  }
}

const loadRiskBookings = async () => {
  loading.risks = true
  try {
    const page = await adminApi.riskBookings({ current: riskCurrent.value, size: pageSize })
    riskBookings.value = page.records
    riskTotal.value = Number(page.total || 0)
  } finally {
    loading.risks = false
  }
}

const loadUsageStats = async () => {
  loading.usage = true
  try {
    const page = await adminApi.courtUsageStats({ current: usageCurrent.value, size: pageSize })
    usageStats.value = page.records
    usageTotal.value = Number(page.total || 0)
  } finally {
    loading.usage = false
  }
}

const refreshAll = async () => {
  await Promise.all([loadStats(), loadReviewBookings(), loadReviewAssist(), loadHistoryBookings(), loadCourts(), loadRiskBookings(), loadUsageStats()])
}

const handleAudit = async (row: BookingItem, approved: boolean) => {
  const { value } = await ElMessageBox.prompt(
    approved ? `为预约 ${row.bookingNo} 填写通过备注（可选）` : `为预约 ${row.bookingNo} 填写拒绝原因`,
    approved ? '审核通过' : '审核拒绝',
    {
      inputPlaceholder: approved ? '例如：审核通过，请按时到场' : '请输入拒绝原因',
      inputValue: approved ? '预约审核通过' : '与既有预约冲突，建议参考 AI 替代时段',
      confirmButtonText: approved ? '确认通过' : '确认拒绝',
    },
  )

  await adminApi.auditBooking(row.id, { approved, auditRemark: value })
  ElMessage.success(approved ? '预约已审核通过' : '预约已拒绝')
  await Promise.all([loadStats(), loadReviewBookings(), loadReviewAssist(), loadHistoryBookings(), loadRiskBookings(), loadUsageStats()])
}

const handleAttendance = async (row: BookingItem | RiskBookingItem, checkInStatus: 'NOT_CHECKED_IN' | 'CHECKED_IN' | 'NO_SHOW') => {
  loading.attendance = true
  try {
    const id = 'id' in row ? row.id : row.bookingId
    await adminApi.updateAttendance(id, { checkInStatus })
    ElMessage.success('出勤状态已更新')
    await Promise.all([loadHistoryBookings(), loadRiskBookings()])
  } finally {
    loading.attendance = false
  }
}

const openCreateCourtDialog = () => {
  editingCourtId.value = null
  courtDialogVisible.value = true
  Object.assign(courtForm, {
    courtNo: '',
    courtName: '',
    location: '',
    openStatus: 1,
    description: '',
  })
}

const openEditCourtDialog = (court: CourtItem) => {
  editingCourtId.value = court.id
  courtDialogVisible.value = true
  Object.assign(courtForm, {
    courtNo: court.courtNo,
    courtName: court.courtName,
    location: court.location,
    openStatus: court.openStatus,
    description: court.description || '',
  })
}

const handleSaveCourt = async () => {
  loading.saveCourt = true
  try {
    if (editingCourtId.value) {
      await adminApi.updateCourt(editingCourtId.value, courtForm)
      ElMessage.success('场地已更新')
    } else {
      await adminApi.createCourt(courtForm)
      ElMessage.success('场地已新增')
    }
    courtDialogVisible.value = false
    await Promise.all([loadCourts(), loadStats()])
  } finally {
    loading.saveCourt = false
  }
}

const handleToggleCourtStatus = async (court: CourtItem) => {
  await adminApi.updateCourtStatus(court.id, court.openStatus === 1 ? 0 : 1)
  ElMessage.success('场地状态已更新')
  await Promise.all([loadCourts(), loadStats()])
}

const handleReviewPageChange = async (page: number) => {
  reviewCurrent.value = page
  await Promise.all([loadReviewBookings(), loadReviewAssist()])
}

const handleRiskPageChange = async (page: number) => {
  riskCurrent.value = page
  await loadRiskBookings()
}

const handleCourtPageChange = async (page: number) => {
  courtCurrent.value = page
  await loadCourts()
}

const handleHistoryPageChange = async (page: number) => {
  historyCurrent.value = page
  await loadHistoryBookings()
}

const handleUsagePageChange = async (page: number) => {
  usageCurrent.value = page
  await loadUsageStats()
}

const handleHistorySearch = async () => {
  historyCurrent.value = 1
  await loadHistoryBookings()
}

const logout = () => {
  authStore.clear()
  router.push('/login')
}

onMounted(async () => {
  authStore.restore()
  await refreshAll()
})
</script>

<template>
  <div class="workspace-page admin-page">
    <div class="page-shell admin-shell">
      <header class="workspace-hero admin-hero">
        <div class="hero-main">
          <div>
            <p class="eyebrow">Admin Console</p>
            <h1>审核辅助、异常识别与场地运维</h1>
          </div>
          <div class="hero-actions">
            <el-button @click="refreshAll">刷新数据</el-button>
            <el-button type="primary" plain @click="logout">退出登录</el-button>
          </div>
        </div>

        <div class="hero-band admin-band">
          <article v-for="item in overviewCards" :key="item.label" class="band-item">
            <span>{{ item.label }}</span>
            <strong>{{ item.value }}</strong>
            <small>{{ item.note }}</small>
          </article>
        </div>
      </header>

      <el-tabs v-model="activeTab" class="workspace-tabs">
        <el-tab-pane label="审核辅助" name="review">
          <section class="workspace-panel">
            <div class="panel-head">
              <div>
                <h2 class="section-title">待审核预约与 AI 默认预选</h2>
              </div>
            </div>

            <el-table :data="reviewBookings" v-loading="loading.bookings || loading.reviewAssist" class="data-table">
              <el-table-column prop="bookingNo" label="预约编号" min-width="170" />
              <el-table-column prop="userName" label="申请人" width="120" />
              <el-table-column prop="courtName" label="场地" min-width="140" />
              <el-table-column prop="bookingDate" label="日期" width="120" />
              <el-table-column label="时段" min-width="150">
                <template #default="{ row }">{{ row.startTime.slice(0, 5) }} - {{ row.endTime.slice(0, 5) }}</template>
              </el-table-column>
              <el-table-column label="AI 建议" min-width="160">
                <template #default="{ row }">
                  <div class="assist-cell">
                    <el-tag :type="reviewAssistMap[row.id]?.defaultSelected ? 'success' : 'warning'" effect="light">
                      {{ reviewAssistMap[row.id]?.suggestedDecision || '处理中' }}
                    </el-tag>
                    <span class="assist-score">评分 {{ reviewAssistMap[row.id]?.priorityScore ?? '--' }}</span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="原因" min-width="220">
                <template #default="{ row }">
                  <div class="tag-wrap">
                    <el-tag v-for="reason in reviewAssistMap[row.id]?.reasons || []" :key="reason" effect="plain">{{ reason }}</el-tag>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="替代时段" min-width="240">
                <template #default="{ row }">
                  <div class="slot-alt-list">
                    <span v-for="item in reviewAssistMap[row.id]?.alternativeSlots || []" :key="`${item.courtId}-${item.startTime}`">
                      {{ item.courtName }} {{ item.startTime.slice(0, 5) }}-{{ item.endTime.slice(0, 5) }}
                    </span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="160" fixed="right">
                <template #default="{ row }">
                  <el-button link type="primary" @click="handleAudit(row, true)">通过</el-button>
                  <el-button link type="danger" @click="handleAudit(row, false)">拒绝</el-button>
                </template>
              </el-table-column>
            </el-table>

            <div class="table-pagination">
              <el-pagination
                background
                layout="prev, pager, next, total"
                :current-page="reviewCurrent"
                :page-size="pageSize"
                :total="reviewTotal"
                @current-change="handleReviewPageChange"
              />
            </div>
          </section>
        </el-tab-pane>

        <el-tab-pane label="异常预约" name="risk">
          <section class="workspace-panel">
            <div class="panel-head">
              <div>
                <h2 class="section-title">异常预约识别</h2>
              </div>
            </div>

            <el-table :data="riskBookings" v-loading="loading.risks || loading.attendance" class="data-table">
              <el-table-column prop="bookingNo" label="预约编号" min-width="170" />
              <el-table-column prop="userName" label="申请人" width="120" />
              <el-table-column prop="courtName" label="场地" min-width="140" />
              <el-table-column prop="bookingDate" label="日期" width="120" />
              <el-table-column label="时段" min-width="150">
                <template #default="{ row }">{{ row.startTime.slice(0, 5) }} - {{ row.endTime.slice(0, 5) }}</template>
              </el-table-column>
              <el-table-column label="风险分" width="100">
                <template #default="{ row }">
                  <el-tag :type="row.riskScore >= 70 ? 'danger' : row.riskScore >= 45 ? 'warning' : 'success'" effect="light">
                    {{ row.riskScore }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="命中标签" min-width="220">
                <template #default="{ row }">
                  <div class="tag-wrap">
                    <el-tag v-for="tag in row.riskTags" :key="tag" effect="plain">{{ tag }}</el-tag>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="suggestion" label="处理建议" min-width="240" show-overflow-tooltip />
              <el-table-column label="出勤复核" width="220" fixed="right">
                <template #default="{ row }">
                  <div class="action-inline">
                    <el-button link type="success" @click="handleAttendance(row, 'CHECKED_IN')">已签到</el-button>
                    <el-button link type="danger" @click="handleAttendance(row, 'NO_SHOW')">爽约</el-button>
                    <el-button link @click="handleAttendance(row, 'NOT_CHECKED_IN')">重置</el-button>
                  </div>
                </template>
              </el-table-column>
            </el-table>

            <div class="table-pagination">
              <el-pagination
                background
                layout="prev, pager, next, total"
                :current-page="riskCurrent"
                :page-size="pageSize"
                :total="riskTotal"
                @current-change="handleRiskPageChange"
              />
            </div>
          </section>
        </el-tab-pane>

        <el-tab-pane label="场地管理" name="courts">
          <section class="workspace-panel">
            <div class="panel-head">
              <div>
                <h2 class="section-title">场地维护</h2>
              </div>
              <el-button type="primary" @click="openCreateCourtDialog">新增场地</el-button>
            </div>

            <el-table :data="courts" v-loading="loading.courts" class="data-table">
              <el-table-column prop="courtNo" label="编号" width="120" />
              <el-table-column prop="courtName" label="名称" min-width="170" />
              <el-table-column prop="location" label="位置" min-width="170" />
              <el-table-column prop="description" label="备注" min-width="220" show-overflow-tooltip />
              <el-table-column label="状态" width="110">
                <template #default="{ row }">
                  <el-tag :type="row.openStatus === 1 ? 'success' : 'danger'" effect="light">
                    {{ row.openStatus === 1 ? '开放' : '关闭' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="180">
                <template #default="{ row }">
                  <el-button link type="primary" @click="openEditCourtDialog(row)">编辑</el-button>
                  <el-button link :type="row.openStatus === 1 ? 'danger' : 'success'" @click="handleToggleCourtStatus(row)">
                    {{ row.openStatus === 1 ? '关闭' : '开放' }}
                  </el-button>
                </template>
              </el-table-column>
            </el-table>

            <div class="table-pagination">
              <el-pagination
                background
                layout="prev, pager, next, total"
                :current-page="courtCurrent"
                :page-size="pageSize"
                :total="courtTotal"
                @current-change="handleCourtPageChange"
              />
            </div>
          </section>
        </el-tab-pane>

        <el-tab-pane label="历史与签到" name="history">
          <section class="workspace-panel">
            <div class="panel-head">
              <div>
                <h2 class="section-title">历史记录与出勤复核</h2>
              </div>
              <div class="toolbar-inline">
                <el-input v-model="historyFilter.userName" placeholder="申请人姓名" clearable />
                <el-select v-model="historyFilter.status" placeholder="状态" clearable>
                  <el-option label="待审核" value="PENDING" />
                  <el-option label="已通过" value="APPROVED" />
                  <el-option label="已拒绝" value="REJECTED" />
                  <el-option label="已取消" value="CANCELLED" />
                </el-select>
                <el-date-picker v-model="historyFilter.bookingDate" type="date" value-format="YYYY-MM-DD" />
                <el-button @click="handleHistorySearch">查询</el-button>
              </div>
            </div>

            <el-table :data="historyBookings" v-loading="loading.bookings || loading.attendance" class="data-table">
              <el-table-column prop="bookingNo" label="预约编号" min-width="170" />
              <el-table-column prop="userName" label="申请人" width="120" />
              <el-table-column prop="courtName" label="场地" min-width="140" />
              <el-table-column prop="bookingDate" label="日期" width="120" />
              <el-table-column label="时段" min-width="150">
                <template #default="{ row }">{{ row.startTime.slice(0, 5) }} - {{ row.endTime.slice(0, 5) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="110">
                <template #default="{ row }">
                  <el-tag :type="getBookingStatusTagType(row.status)" effect="light">{{ getBookingStatusLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="签到" width="110">
                <template #default="{ row }">
                  <el-tag :type="getCheckInStatusTagType(row.checkInStatus)" effect="light">{{ getCheckInStatusLabel(row.checkInStatus) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column prop="auditRemark" label="备注" min-width="220" show-overflow-tooltip />
              <el-table-column label="复核" width="220" fixed="right">
                <template #default="{ row }">
                  <div class="action-inline">
                    <el-button link type="success" @click="handleAttendance(row, 'CHECKED_IN')">已签到</el-button>
                    <el-button link type="danger" @click="handleAttendance(row, 'NO_SHOW')">爽约</el-button>
                    <el-button link @click="handleAttendance(row, 'NOT_CHECKED_IN')">重置</el-button>
                  </div>
                </template>
              </el-table-column>
            </el-table>

            <div class="table-pagination">
              <el-pagination
                background
                layout="prev, pager, next, total"
                :current-page="historyCurrent"
                :page-size="pageSize"
                :total="historyTotal"
                @current-change="handleHistoryPageChange"
              />
            </div>

            <div class="usage-section">
              <div class="usage-copy">
                <span class="eyebrow">Usage Ranking</span>
                <h3>场地使用统计</h3>
              </div>
              <div class="usage-table-wrap">
                <div class="usage-visual">
                  <div class="usage-donut" :style="usageChartStyle">
                    <div class="usage-donut-inner">
                      <strong>{{ usageGrandTotal }}</strong>
                      <span>总使用次数</span>
                    </div>
                  </div>
                  <div class="usage-legend">
                    <div v-for="item in usageChartLegend" :key="item.courtId" class="usage-legend-item">
                      <span class="usage-legend-dot" :style="{ background: item.color }"></span>
                      <div class="usage-legend-copy">
                        <strong>{{ item.courtName }}</strong>
                        <small>{{ item.usageCount }} 次 · {{ item.percent }}%</small>
                      </div>
                    </div>
                  </div>
                </div>

                <el-table :data="usageStats" v-loading="loading.usage" class="data-table">
                  <el-table-column prop="courtNo" label="场地编号" width="120" />
                  <el-table-column prop="courtName" label="场地名称" min-width="180" />
                  <el-table-column prop="usageCount" label="使用次数" width="120" />
                </el-table>

                <div class="table-pagination">
                  <el-pagination
                    background
                    layout="prev, pager, next, total"
                    :current-page="usageCurrent"
                    :page-size="pageSize"
                    :total="usageTotal"
                    @current-change="handleUsagePageChange"
                  />
                </div>
              </div>
            </div>
          </section>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="courtDialogVisible" :title="editingCourtId ? '编辑场地' : '新增场地'" width="520px">
      <el-form label-position="top">
        <el-form-item label="场地编号">
          <el-input v-model="courtForm.courtNo" />
        </el-form-item>
        <el-form-item label="场地名称">
          <el-input v-model="courtForm.courtName" />
        </el-form-item>
        <el-form-item label="场地位置">
          <el-input v-model="courtForm.location" />
        </el-form-item>
        <el-form-item label="开放状态">
          <el-radio-group v-model="courtForm.openStatus">
            <el-radio :value="1">开放</el-radio>
            <el-radio :value="0">关闭</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item label="备注">
          <el-input v-model="courtForm.description" type="textarea" :rows="3" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="courtDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="loading.saveCourt" @click="handleSaveCourt">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<style scoped>
.workspace-page {
  padding: 20px 0 34px;
}

.admin-shell {
  display: grid;
  gap: 18px;
}

.admin-hero,
.workspace-panel {
  padding: 28px;
}

.hero-main,
.panel-head {
  display: flex;
  justify-content: space-between;
  gap: 18px;
  align-items: flex-start;
}

.admin-hero h1 {
  margin: 12px 0 0;
  font-size: clamp(34px, 4vw, 48px);
  color: var(--navy);
  letter-spacing: -0.03em;
}

.hero-actions,
.toolbar-inline,
.action-inline {
  display: flex;
  gap: 12px;
  flex-wrap: wrap;
}

.hero-band {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-top: 26px;
  padding-top: 22px;
  border-top: 1px solid var(--line);
}

.band-item {
  min-height: 112px;
  padding: 8px 0;
  border-right: 1px solid rgba(18, 41, 68, 0.08);
}

.band-item:last-child {
  border-right: 0;
}

.band-item span,
.band-item small {
  display: block;
}

.band-item span {
  color: var(--ink-soft);
  font-size: 13px;
  font-weight: 600;
}

.band-item strong {
  display: block;
  margin-top: 10px;
  color: var(--navy);
  font-size: clamp(28px, 3vw, 40px);
  font-weight: 700;
}

.band-item small {
  margin-top: 8px;
  color: var(--ink-soft);
}

.assist-cell {
  display: grid;
  gap: 8px;
}

.assist-score {
  color: var(--ink-soft);
  font-size: 13px;
}

.tag-wrap,
.slot-alt-list {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.slot-alt-list span {
  color: var(--ink-soft);
  font-size: 13px;
  line-height: 1.6;
}

.usage-section {
  display: grid;
  grid-template-columns: 320px minmax(0, 1fr);
  gap: 22px;
  margin-top: 28px;
  padding-top: 22px;
  border-top: 1px solid rgba(18, 41, 68, 0.08);
}

.usage-copy h3 {
  margin: 14px 0 0;
  color: var(--navy);
  font-size: 28px;
}

.usage-table-wrap {
  display: grid;
  gap: 18px;
}

.usage-visual {
  display: grid;
  grid-template-columns: 220px minmax(0, 1fr);
  gap: 18px;
  align-items: center;
  padding: 18px;
  border: 1px solid rgba(18, 41, 68, 0.08);
  border-radius: 24px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.96) 0%, rgba(247, 243, 235, 0.9) 100%);
}

.usage-donut {
  position: relative;
  width: 190px;
  height: 190px;
  margin: 0 auto;
  border-radius: 50%;
}

.usage-donut::after {
  content: '';
  position: absolute;
  inset: 24px;
  border-radius: 50%;
  background: rgba(255, 252, 248, 0.98);
  box-shadow: inset 0 0 0 1px rgba(18, 41, 68, 0.06);
}

.usage-donut-inner {
  position: absolute;
  inset: 0;
  z-index: 1;
  display: grid;
  place-items: center;
  text-align: center;
}

.usage-donut-inner strong {
  display: block;
  color: var(--navy);
  font-size: 34px;
  line-height: 1;
}

.usage-donut-inner span {
  margin-top: 6px;
  color: var(--ink-soft);
  font-size: 12px;
}

.usage-legend {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 12px 16px;
}

.usage-legend-item {
  display: flex;
  gap: 10px;
  align-items: flex-start;
}

.usage-legend-dot {
  width: 10px;
  height: 10px;
  margin-top: 6px;
  border-radius: 50%;
  flex: 0 0 auto;
}

.usage-legend-copy strong,
.usage-legend-copy small {
  display: block;
}

.usage-legend-copy strong {
  color: var(--navy);
  font-size: 14px;
}

.usage-legend-copy small {
  margin-top: 4px;
  color: var(--ink-soft);
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}

@media (max-width: 1180px) {
  .hero-main,
  .panel-head,
  .usage-section {
    flex-direction: column;
    grid-template-columns: 1fr;
  }

  .usage-visual {
    grid-template-columns: 1fr;
  }

  .hero-band {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 768px) {
  .admin-hero,
  .workspace-panel {
    padding: 22px 18px;
  }

  .hero-band {
    grid-template-columns: 1fr;
  }

  .usage-legend {
    grid-template-columns: 1fr;
  }

  .table-pagination {
    justify-content: center;
  }
}
</style>
