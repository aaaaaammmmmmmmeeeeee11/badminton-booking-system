<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import QRCode from 'qrcode'
import {
  studentApi,
  type BookingItem,
  type CheckInTokenResult,
  type CourtItem,
  type NoticeItem,
  type RecommendationItem,
} from '../api/modules'
import {
  getBookingStatusLabel,
  getBookingStatusTagType,
  getCheckInStatusLabel,
  getCheckInStatusTagType,
} from '../constants/booking'
import { useAuthStore } from '../stores/auth'
import { formatDateTime, formatPercent, normalizeTime, splitRiskTags } from '../utils/format'

const router = useRouter()
const authStore = useAuthStore()

const activeTab = ref('courts')
const selectedDate = ref(new Date().toISOString().slice(0, 10))
const bookingStatusFilter = ref('')
const courtAreaFilter = ref('')

const courtCurrent = ref(1)
const courtSize = ref(10)
const courtTotal = ref(0)

const bookingCurrent = ref(1)
const bookingSize = ref(10)
const bookingTotal = ref(0)

const noticeCurrent = ref(1)
const noticeSize = ref(10)
const noticeTotal = ref(0)

const loading = reactive({
  courts: false,
  bookings: false,
  notices: false,
  recommendations: false,
  submit: false,
  checkIn: false,
})

const courts = ref<CourtItem[]>([])
const bookings = ref<BookingItem[]>([])
const notices = ref<NoticeItem[]>([])
const recommendations = ref<RecommendationItem[]>([])
const unreadCount = ref(0)

const checkInDialogVisible = ref(false)
const checkInQrDataUrl = ref('')
const checkInScanUrl = ref('')
const activeCheckInBooking = ref<BookingItem | null>(null)
const activeCheckInToken = ref<CheckInTokenResult | null>(null)

const bookingForm = reactive({
  courtId: undefined as number | undefined,
  bookingDate: selectedDate.value,
  startTime: '18:00:00',
  endTime: '19:00:00',
})

const canCreateBooking = computed(() => Boolean(bookingForm.courtId && bookingForm.bookingDate && bookingForm.startTime && bookingForm.endTime))
const selectedCourt = computed(() => courts.value.find((item) => item.id === bookingForm.courtId))
const approvedBookingCount = computed(() => bookings.value.filter((item) => item.status === 'APPROVED').length)
const pendingBookingCount = computed(() => bookings.value.filter((item) => item.status === 'PENDING').length)
const checkedInCount = computed(() => bookings.value.filter((item) => item.checkInStatus === 'CHECKED_IN').length)

const extractArea = (location?: string) => {
  if (!location) {
    return ''
  }
  const match = location.match(/^[^一二三四五六七八九十0-9A-Za-z]+(?:校区|馆|楼|层)/)
  return match?.[0] || location
}

const areaOptions = computed(() => Array.from(new Set(courts.value.map((item) => extractArea(item.location)).filter(Boolean))))
const filteredCourts = computed(() => {
  if (!courtAreaFilter.value) {
    return courts.value
  }
  return courts.value.filter((item) => extractArea(item.location) === courtAreaFilter.value)
})

const heroStats = computed(() => [
  { label: '开放场地', value: `${courtTotal.value} 片`, note: '按日期分页查看' },
  { label: '待处理预约', value: `${pendingBookingCount.value} 条`, note: '等待审核' },
  { label: '已通过预约', value: `${approvedBookingCount.value} 条`, note: '可按时到场' },
  { label: '已签到', value: `${checkedInCount.value} 条`, note: '完成出勤' },
])

const loadCourts = async () => {
  loading.courts = true
  try {
    const page = await studentApi.courts({
      current: courtCurrent.value,
      size: courtSize.value,
      bookingDate: selectedDate.value,
    })
    courts.value = page.records
    courtTotal.value = Number(page.total || 0)
    if (!bookingForm.courtId || !courts.value.some((item) => item.id === bookingForm.courtId && item.openStatus === 1)) {
      bookingForm.courtId = courts.value.find((item) => item.openStatus === 1)?.id
    }
  } finally {
    loading.courts = false
  }
}

const loadRecommendations = async () => {
  loading.recommendations = true
  try {
    recommendations.value = await studentApi.recommendations({ bookingDate: selectedDate.value })
    if (!bookingForm.courtId && recommendations.value.length > 0) {
      applyRecommendation(recommendations.value[0])
    }
  } finally {
    loading.recommendations = false
  }
}

const loadBookings = async () => {
  loading.bookings = true
  try {
    const page = await studentApi.bookings({
      current: bookingCurrent.value,
      size: bookingSize.value,
      status: bookingStatusFilter.value || undefined,
    })
    bookings.value = page.records
    bookingTotal.value = Number(page.total || 0)
  } finally {
    loading.bookings = false
  }
}

const loadNotices = async () => {
  loading.notices = true
  try {
    const [page, count] = await Promise.all([
      studentApi.notices({ current: noticeCurrent.value, size: noticeSize.value }),
      studentApi.unreadCount(),
    ])
    notices.value = page.records
    noticeTotal.value = Number(page.total || 0)
    unreadCount.value = count
  } finally {
    loading.notices = false
  }
}

const applyRecommendation = (item: RecommendationItem) => {
  bookingForm.courtId = item.courtId
  bookingForm.bookingDate = item.bookingDate
  bookingForm.startTime = item.startTime
  bookingForm.endTime = item.endTime
}

const handleCreateBooking = async () => {
  if (!canCreateBooking.value) {
    ElMessage.warning('请完整填写预约信息')
    return
  }
  loading.submit = true
  try {
    await studentApi.createBooking({
      courtId: bookingForm.courtId!,
      bookingDate: bookingForm.bookingDate,
      startTime: bookingForm.startTime,
      endTime: bookingForm.endTime,
    })
    ElMessage.success('预约申请已提交')
    bookingCurrent.value = 1
    noticeCurrent.value = 1
    await Promise.all([loadBookings(), loadCourts(), loadRecommendations(), loadNotices()])
    activeTab.value = 'bookings'
  } finally {
    loading.submit = false
  }
}

const handleCancelBooking = async (row: BookingItem) => {
  await ElMessageBox.confirm(`确认取消预约 ${row.bookingNo} 吗？`, '取消预约', { type: 'warning' })
  await studentApi.cancelBooking(row.id)
  ElMessage.success('预约已取消')
  await Promise.all([loadBookings(), loadNotices()])
}

const handleGenerateCheckInCode = async (row: BookingItem) => {
  loading.checkIn = true
  try {
    const tokenResult = await studentApi.generateCheckInToken(row.id)
    const scanUrl = `${window.location.origin}/student/check-in/scan?token=${encodeURIComponent(tokenResult.token)}`
    checkInQrDataUrl.value = await QRCode.toDataURL(scanUrl, {
      margin: 1,
      width: 240,
      color: {
        dark: '#0f2a44',
        light: '#ffffff',
      },
    })
    activeCheckInBooking.value = row
    activeCheckInToken.value = tokenResult
    checkInScanUrl.value = scanUrl
    checkInDialogVisible.value = true
  } finally {
    loading.checkIn = false
  }
}

const handleCopyCheckInLink = async () => {
  if (!checkInScanUrl.value) {
    return
  }
  await navigator.clipboard.writeText(checkInScanUrl.value)
  ElMessage.success('签到链接已复制')
}

const handleMarkRead = async (id: number) => {
  await studentApi.markNoticeRead(id)
  await loadNotices()
}

const handleMarkAllRead = async () => {
  await studentApi.markAllNoticesRead()
  noticeCurrent.value = 1
  await loadNotices()
}

const handleCourtPageChange = async (page: number) => {
  courtCurrent.value = page
  await loadCourts()
}

const handleBookingPageChange = async (page: number) => {
  bookingCurrent.value = page
  await loadBookings()
}

const handleNoticePageChange = async (page: number) => {
  noticeCurrent.value = page
  await loadNotices()
}

const logout = () => {
  authStore.clear()
  router.push('/login')
}

watch(selectedDate, async (value) => {
  bookingForm.bookingDate = value
  courtCurrent.value = 1
  await Promise.all([loadCourts(), loadRecommendations()])
})

watch(bookingStatusFilter, async () => {
  bookingCurrent.value = 1
  await loadBookings()
})

watch(courtAreaFilter, () => {
  if (!bookingForm.courtId || filteredCourts.value.some((item) => item.id === bookingForm.courtId)) {
    return
  }
  bookingForm.courtId = filteredCourts.value.find((item) => item.openStatus === 1)?.id
})

onMounted(async () => {
  authStore.restore()
  await Promise.all([loadCourts(), loadRecommendations(), loadBookings(), loadNotices()])
})
</script>

<template>
  <div class="workspace-page student-page">
    <div class="page-shell workspace-shell">
      <header class="workspace-hero student-hero">
        <div class="hero-main">
          <div>
            <p class="eyebrow">Student Console</p>
            <h1>预约推荐、场地查看与签到</h1>
          </div>
          <div class="hero-actions">
            <el-badge :value="unreadCount" :hidden="unreadCount === 0">
              <el-button plain @click="activeTab = 'notices'">查看通知</el-button>
            </el-badge>
            <el-button type="primary" plain @click="logout">退出登录</el-button>
          </div>
        </div>

        <div class="hero-band">
          <article v-for="item in heroStats" :key="item.label" class="band-item">
            <span>{{ item.label }}</span>
            <strong>{{ item.value }}</strong>
            <small>{{ item.note }}</small>
          </article>
        </div>
      </header>

      <el-tabs v-model="activeTab" class="workspace-tabs">
        <el-tab-pane label="场地预约" name="courts">
          <section class="workspace-panel">
            <div class="panel-head">
              <div>
                <h2 class="section-title">AI 推荐时段</h2>
              </div>
              <el-date-picker v-model="selectedDate" type="date" value-format="YYYY-MM-DD" />
            </div>

            <div class="recommend-grid" v-loading="loading.recommendations">
              <article v-for="item in recommendations" :key="`${item.courtId}-${item.startTime}`" class="recommend-card">
                <div class="recommend-top">
                  <div>
                    <strong>{{ item.courtName }}</strong>
                    <span>{{ item.courtNo }}</span>
                  </div>
                  <el-tag type="success" effect="light">{{ formatPercent(item.successProbability) }} 成功率</el-tag>
                </div>
                <h3>{{ normalizeTime(item.startTime) }} - {{ normalizeTime(item.endTime) }}</h3>
                <p class="recommend-meta">推荐分 {{ item.score }} · 冲突风险 {{ formatPercent(item.conflictRisk) }}</p>
                <ul class="reason-list">
                  <li v-for="reason in item.reasons" :key="reason">{{ reason }}</li>
                </ul>
                <el-button type="primary" plain @click="applyRecommendation(item)">一键回填</el-button>
              </article>
            </div>

            <div class="student-grid">
              <div class="court-board">
                <div class="board-toolbar">
                  <div class="toolbar-title">
                    <strong>场馆列表</strong>
                    <span>{{ courtTotal }} 片场地</span>
                  </div>
                  <el-select v-model="courtAreaFilter" clearable placeholder="按场馆筛选">
                    <el-option v-for="item in areaOptions" :key="item" :label="item" :value="item" />
                  </el-select>
                </div>

                <article v-for="court in filteredCourts" :key="court.id" class="court-row">
                  <div class="court-row-main">
                    <div class="court-row-title">
                      <h3>{{ court.courtName }}</h3>
                      <span class="court-no">{{ court.courtNo }}</span>
                    </div>
                    <p>{{ court.location || '位置待补充' }}</p>
                  </div>
                  <div class="court-row-state">
                    <el-tag :type="court.openStatus === 1 ? 'success' : 'danger'" effect="light">
                      {{ court.openStatus === 1 ? '开放' : '关闭' }}
                    </el-tag>
                  </div>
                  <div class="court-row-slots">
                    <span class="slots-label">已占用时段</span>
                    <div class="slot-tags">
                      <template v-if="court.occupiedSlots.length">
                        <el-tag v-for="slot in court.occupiedSlots" :key="slot" effect="plain">{{ slot }}</el-tag>
                      </template>
                      <span v-else class="muted-note">当前日期暂无已通过预约</span>
                    </div>
                  </div>
                </article>

                <div class="table-pagination">
                  <el-pagination
                    background
                    layout="prev, pager, next, total"
                    :current-page="courtCurrent"
                    :page-size="courtSize"
                    :total="courtTotal"
                    @current-change="handleCourtPageChange"
                  />
                </div>
              </div>

              <aside class="compose-panel">
                <div class="compose-head">
                  <span class="eyebrow">Quick Booking</span>
                  <h3>提交预约申请</h3>
                  <p class="muted-note">{{ selectedCourt ? `当前选择：${selectedCourt.courtName}` : '先从左侧选择场地，再提交预约。' }}</p>
                </div>

                <el-form label-position="top">
                  <el-form-item label="选择场地">
                    <el-select v-model="bookingForm.courtId" placeholder="请选择场地">
                      <el-option
                        v-for="court in filteredCourts.filter((item) => item.openStatus === 1)"
                        :key="court.id"
                        :label="court.courtName"
                        :value="court.id"
                      />
                    </el-select>
                  </el-form-item>
                  <el-form-item label="预约日期">
                    <el-date-picker v-model="bookingForm.bookingDate" type="date" value-format="YYYY-MM-DD" />
                  </el-form-item>
                  <el-form-item label="开始时间">
                    <el-time-picker v-model="bookingForm.startTime" value-format="HH:mm:ss" format="HH:mm:ss" />
                  </el-form-item>
                  <el-form-item label="结束时间">
                    <el-time-picker v-model="bookingForm.endTime" value-format="HH:mm:ss" format="HH:mm:ss" />
                  </el-form-item>
                  <el-button type="primary" class="compose-submit" :loading="loading.submit" @click="handleCreateBooking">
                    提交预约申请
                  </el-button>
                </el-form>
              </aside>
            </div>
          </section>
        </el-tab-pane>

        <el-tab-pane label="我的预约" name="bookings">
          <section class="workspace-panel">
            <div class="panel-head">
              <div>
                <h2 class="section-title">预约记录与签到状态</h2>
              </div>
              <div class="toolbar-inline">
                <el-select v-model="bookingStatusFilter" clearable placeholder="按状态筛选">
                  <el-option label="待审核" value="PENDING" />
                  <el-option label="已通过" value="APPROVED" />
                  <el-option label="已拒绝" value="REJECTED" />
                  <el-option label="已取消" value="CANCELLED" />
                </el-select>
                <el-button @click="loadBookings">刷新</el-button>
              </div>
            </div>

            <el-table :data="bookings" v-loading="loading.bookings" class="data-table">
              <el-table-column prop="bookingNo" label="预约编号" min-width="170" />
              <el-table-column prop="courtName" label="场地" min-width="150" />
              <el-table-column prop="bookingDate" label="日期" width="120" />
              <el-table-column label="时段" min-width="160">
                <template #default="{ row }">{{ normalizeTime(row.startTime) }} - {{ normalizeTime(row.endTime) }}</template>
              </el-table-column>
              <el-table-column label="状态" width="120">
                <template #default="{ row }">
                  <el-tag :type="getBookingStatusTagType(row.status)" effect="light">{{ getBookingStatusLabel(row.status) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="签到" width="120">
                <template #default="{ row }">
                  <el-tag :type="getCheckInStatusTagType(row.checkInStatus)" effect="light">{{ getCheckInStatusLabel(row.checkInStatus) }}</el-tag>
                </template>
              </el-table-column>
              <el-table-column label="风险标签" min-width="180">
                <template #default="{ row }">
                  <div class="risk-tags">
                    <el-tag v-for="tag in splitRiskTags(row.aiRiskTags)" :key="tag" effect="plain">{{ tag }}</el-tag>
                    <span v-if="!splitRiskTags(row.aiRiskTags).length" class="muted-note">无</span>
                  </div>
                </template>
              </el-table-column>
              <el-table-column prop="auditRemark" label="备注" min-width="220" show-overflow-tooltip />
              <el-table-column label="操作" width="180" fixed="right">
                <template #default="{ row }">
                  <el-button
                    link
                    type="primary"
                    :disabled="row.status !== 'APPROVED' || row.checkInStatus === 'CHECKED_IN'"
                    @click="handleGenerateCheckInCode(row)"
                  >
                    生成签到码
                  </el-button>
                  <el-button
                    link
                    type="danger"
                    :disabled="!['PENDING', 'APPROVED'].includes(row.status) || row.checkInStatus === 'CHECKED_IN'"
                    @click="handleCancelBooking(row)"
                  >
                    取消
                  </el-button>
                </template>
              </el-table-column>
            </el-table>

            <div class="table-pagination">
              <el-pagination
                background
                layout="prev, pager, next, total"
                :current-page="bookingCurrent"
                :page-size="bookingSize"
                :total="bookingTotal"
                @current-change="handleBookingPageChange"
              />
            </div>
          </section>
        </el-tab-pane>

        <el-tab-pane :label="`通知中心${unreadCount ? ` (${unreadCount})` : ''}`" name="notices">
          <section class="workspace-panel">
            <div class="panel-head">
              <div>
                <h2 class="section-title">站内通知</h2>
              </div>
              <div class="toolbar-inline">
                <el-button plain :disabled="unreadCount === 0" @click="handleMarkAllRead">全部标记已读</el-button>
                <el-button @click="loadNotices">刷新</el-button>
              </div>
            </div>

            <el-table :data="notices" v-loading="loading.notices" class="data-table">
              <el-table-column prop="noticeTitle" label="标题" min-width="180" />
              <el-table-column prop="noticeContent" label="内容" min-width="340" show-overflow-tooltip />
              <el-table-column prop="createdAt" label="时间" min-width="180" />
              <el-table-column label="状态" width="110">
                <template #default="{ row }">
                  <el-tag :type="row.isRead ? 'info' : 'warning'" effect="light">
                    {{ row.isRead ? '已读' : '未读' }}
                  </el-tag>
                </template>
              </el-table-column>
              <el-table-column label="操作" width="120">
                <template #default="{ row }">
                  <el-button link type="primary" :disabled="row.isRead === 1" @click="handleMarkRead(row.id)">
                    标记已读
                  </el-button>
                </template>
              </el-table-column>
            </el-table>

            <div class="table-pagination">
              <el-pagination
                background
                layout="prev, pager, next, total"
                :current-page="noticeCurrent"
                :page-size="noticeSize"
                :total="noticeTotal"
                @current-change="handleNoticePageChange"
              />
            </div>
          </section>
        </el-tab-pane>
      </el-tabs>
    </div>

    <el-dialog v-model="checkInDialogVisible" title="签到二维码" width="420px">
      <div class="checkin-dialog" v-if="activeCheckInBooking && activeCheckInToken">
        <img class="checkin-qr-image" :src="checkInQrDataUrl" alt="签到二维码" />
        <h3>{{ activeCheckInBooking.courtName }}</h3>
        <p>{{ activeCheckInBooking.bookingDate }} {{ normalizeTime(activeCheckInBooking.startTime) }} - {{ normalizeTime(activeCheckInBooking.endTime) }}</p>
        <p class="muted-note">
          允许签到时间：{{ formatDateTime(activeCheckInToken.allowedStartAt) }} 至 {{ formatDateTime(activeCheckInToken.allowedEndAt) }}
        </p>
        <p class="muted-note">二维码内容已加密，Redis 中只保留当前这一枚有效令牌。</p>
        <div class="checkin-link-box">{{ checkInScanUrl }}</div>
        <el-button type="primary" plain @click="handleCopyCheckInLink">复制扫码链接</el-button>
      </div>
    </el-dialog>
  </div>
</template>

<style scoped>
.workspace-page {
  padding: 20px 0 34px;
}

.workspace-shell {
  display: grid;
  gap: 18px;
}

.student-hero,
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

.student-hero h1 {
  margin: 12px 0 0;
  font-size: clamp(34px, 4vw, 48px);
  color: var(--navy);
  letter-spacing: -0.03em;
}

.hero-actions,
.toolbar-inline {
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

.recommend-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 22px;
}

.recommend-card {
  padding: 18px;
  border: 1px solid rgba(18, 41, 68, 0.08);
  border-radius: 22px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.94) 0%, rgba(247, 243, 235, 0.9) 100%);
}

.recommend-top {
  display: flex;
  justify-content: space-between;
  gap: 10px;
  align-items: center;
}

.recommend-top strong {
  display: block;
  color: var(--navy);
}

.recommend-top span {
  color: var(--amber);
  font-size: 12px;
  letter-spacing: 0.08em;
}

.recommend-card h3 {
  margin: 16px 0 0;
  color: var(--navy);
  font-size: 26px;
}

.recommend-meta {
  margin: 8px 0 0;
  color: var(--ink-soft);
}

.reason-list {
  margin: 14px 0 18px;
  padding-left: 18px;
  color: var(--ink-soft);
  line-height: 1.7;
}

.student-grid {
  display: grid;
  grid-template-columns: minmax(0, 1.45fr) minmax(320px, 0.75fr);
  gap: 22px;
}

.court-board {
  display: grid;
  gap: 14px;
  max-height: 720px;
  overflow: auto;
  padding-right: 6px;
}

.board-toolbar {
  position: sticky;
  top: 0;
  z-index: 2;
  display: flex;
  justify-content: space-between;
  gap: 16px;
  align-items: center;
  padding: 0 0 10px;
  background: linear-gradient(180deg, rgba(255, 252, 248, 0.96) 0%, rgba(255, 252, 248, 0.84) 100%);
}

.toolbar-title {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  white-space: nowrap;
}

:deep(.board-toolbar .el-select) {
  width: 180px;
}

.court-row {
  display: grid;
  grid-template-columns: minmax(0, 1fr) auto;
  gap: 14px 18px;
  padding: 18px 0;
  border-top: 1px solid rgba(18, 41, 68, 0.08);
}

.court-row:first-child {
  padding-top: 0;
  border-top: 0;
}

.court-row-title {
  display: flex;
  gap: 12px;
  align-items: baseline;
  flex-wrap: wrap;
}

.court-row-title h3 {
  margin: 0;
  color: var(--navy);
  font-size: 22px;
}

.court-no {
  color: var(--amber);
  font-size: 13px;
  font-weight: 700;
  letter-spacing: 0.08em;
}

.court-row-main p {
  margin: 8px 0 0;
  color: var(--ink-soft);
}

.court-row-state {
  display: flex;
  align-items: flex-start;
}

.court-row-slots {
  grid-column: 1 / -1;
}

.slots-label {
  display: inline-block;
  margin-bottom: 10px;
  color: var(--ink-soft);
  font-size: 13px;
  font-weight: 600;
}

.slot-tags,
.risk-tags {
  display: flex;
  gap: 8px;
  flex-wrap: wrap;
}

.checkin-dialog {
  display: grid;
  gap: 14px;
  justify-items: center;
  text-align: center;
}

.checkin-dialog h3 {
  margin: 0;
  color: var(--navy);
}

.checkin-dialog p {
  margin: 0;
}

.checkin-qr-image {
  width: 240px;
  height: 240px;
  padding: 12px;
  border-radius: 24px;
  background: white;
  box-shadow: 0 16px 32px rgba(15, 42, 68, 0.12);
}

.checkin-link-box {
  width: 100%;
  padding: 12px 14px;
  border-radius: 16px;
  background: rgba(15, 42, 68, 0.06);
  color: var(--ink-soft);
  word-break: break-all;
  text-align: left;
}

.compose-panel {
  position: sticky;
  top: 18px;
  align-self: start;
  padding: 24px;
  border-radius: 26px;
  background: linear-gradient(180deg, rgba(12, 31, 51, 0.97) 0%, rgba(17, 44, 71, 0.95) 100%);
  color: rgba(248, 244, 236, 0.96);
}

.compose-head h3 {
  margin: 12px 0 0;
  font-size: 28px;
}

.compose-head .muted-note,
.muted-note {
  color: var(--ink-soft);
}

.compose-submit {
  width: 100%;
  height: 44px;
  margin-top: 8px;
}

.table-pagination {
  display: flex;
  justify-content: flex-end;
  margin-top: 18px;
}

:deep(.compose-panel .el-form-item__label) {
  color: rgba(248, 244, 236, 0.92);
}

:deep(.compose-panel .el-input__wrapper),
:deep(.compose-panel .el-select__wrapper) {
  background: rgba(255, 255, 255, 0.94);
}

@media (max-width: 1200px) {
  .recommend-grid {
    grid-template-columns: 1fr 1fr;
  }

  .student-grid {
    grid-template-columns: 1fr;
  }

  .compose-panel {
    position: static;
  }
}

@media (max-width: 768px) {
  .student-hero,
  .workspace-panel {
    padding: 22px 18px;
  }

  .hero-main,
  .panel-head,
  .board-toolbar {
    flex-direction: column;
  }

  .hero-band,
  .recommend-grid {
    grid-template-columns: 1fr;
  }

  :deep(.board-toolbar .el-select) {
    width: 100%;
  }

  .table-pagination {
    justify-content: center;
  }
}
</style>
