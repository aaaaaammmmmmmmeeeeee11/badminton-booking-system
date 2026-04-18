<script setup lang="ts">
import { reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { authApi } from '../api/modules'
import { useVerificationCountdown } from '../composables/useVerificationCountdown'
import { useAuthStore } from '../stores/auth'

type ActiveTab = 'login' | 'register'
type LoginMode = 'password' | 'phoneCode' | 'emailCode'
type RegisterMode = 'PHONE' | 'EMAIL'
const countdownKeys = ['loginPhone', 'loginEmail', 'registerPhone', 'registerEmail'] as const
type CountdownKey = (typeof countdownKeys)[number]

const router = useRouter()
const route = useRoute()
const authStore = useAuthStore()

const activeTab = ref<ActiveTab>('login')
const loginMode = ref<LoginMode>('password')
const registerMode = ref<RegisterMode>('PHONE')

const loginLoading = ref(false)
const codeLoginLoading = ref(false)
const registerLoading = ref(false)

const { sendLoading, countdowns, start: startCountdown, reset: resetCountdowns } =
  useVerificationCountdown(countdownKeys)

const passwordLoginForm = reactive({
  identifier: '',
  password: '',
})

const codeLoginForm = reactive({
  phone: '',
  email: '',
  verificationCode: '',
})

const registerForm = reactive({
  username: '',
  password: '',
  realName: '',
  studentNo: '',
  phone: '',
  email: '',
  verificationCode: '',
})

const PHONE_PATTERN = /^1\d{10}$/
const EMAIL_PATTERN = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/
const CODE_PATTERN = /^\d{6}$/

watch([activeTab, loginMode, registerMode], () => {
  resetVerificationState()
})

function resolveAfterLoginPath(role: 'STUDENT' | 'ADMIN') {
  const redirect = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  if (redirect) {
    return redirect
  }
  return role === 'ADMIN' ? '/admin' : '/student'
}

function resetVerificationState() {
  codeLoginForm.verificationCode = ''
  registerForm.verificationCode = ''
  resetCountdowns()
}

function isPhone(value: string) {
  return PHONE_PATTERN.test(value.trim())
}

function isEmail(value: string) {
  return EMAIL_PATTERN.test(value.trim())
}

function isCode(value: string) {
  return CODE_PATTERN.test(value.trim())
}

function activeCodeLoginTarget() {
  return loginMode.value === 'phoneCode' ? codeLoginForm.phone.trim() : codeLoginForm.email.trim().toLowerCase()
}

function activeRegisterTarget() {
  return registerMode.value === 'PHONE' ? registerForm.phone.trim() : registerForm.email.trim().toLowerCase()
}

function validatePasswordLogin() {
  if (!passwordLoginForm.identifier.trim()) {
    ElMessage.warning('请输入用户名、手机号或邮箱')
    return false
  }
  if (!passwordLoginForm.password.trim()) {
    ElMessage.warning('请输入密码')
    return false
  }
  return true
}

function validateCodeLogin() {
  const target = activeCodeLoginTarget()
  if (loginMode.value === 'phoneCode' && !isPhone(target)) {
    ElMessage.warning('请输入正确的手机号')
    return false
  }
  if (loginMode.value === 'emailCode' && !isEmail(target)) {
    ElMessage.warning('请输入正确的邮箱')
    return false
  }
  if (!isCode(codeLoginForm.verificationCode)) {
    ElMessage.warning('请输入 6 位验证码')
    return false
  }
  return true
}

function validateRegister() {
  if (!registerForm.username.trim()) {
    ElMessage.warning('请输入登录账号')
    return false
  }
  if (registerForm.password.trim().length < 6) {
    ElMessage.warning('密码至少需要 6 位')
    return false
  }
  if (!registerForm.realName.trim()) {
    ElMessage.warning('请输入真实姓名')
    return false
  }
  if (!registerForm.studentNo.trim()) {
    ElMessage.warning('请输入学号')
    return false
  }
  if (registerMode.value === 'PHONE' && !isPhone(registerForm.phone)) {
    ElMessage.warning('请输入正确的手机号')
    return false
  }
  if (registerMode.value === 'EMAIL' && !isEmail(registerForm.email)) {
    ElMessage.warning('请输入正确的邮箱')
    return false
  }
  if (!isCode(registerForm.verificationCode)) {
    ElMessage.warning('请输入 6 位验证码')
    return false
  }
  return true
}

async function handlePasswordLogin() {
  if (!validatePasswordLogin()) {
    return
  }
  loginLoading.value = true
  try {
    const result = await authApi.login({
      identifier: passwordLoginForm.identifier.trim(),
      password: passwordLoginForm.password,
    })
    authStore.setAuth(result.token, result.user)
    ElMessage.success('登录成功')
    router.push(resolveAfterLoginPath(result.user.role))
  } finally {
    loginLoading.value = false
  }
}

async function handleCodeLogin() {
  if (!validateCodeLogin()) {
    return
  }
  codeLoginLoading.value = true
  try {
    const target = activeCodeLoginTarget()
    const channel = loginMode.value === 'phoneCode' ? 'PHONE' : 'EMAIL'
    const result = await authApi.loginByCode({
      channel,
      target,
      verificationCode: codeLoginForm.verificationCode.trim(),
    })
    authStore.setAuth(result.token, result.user)
    ElMessage.success('登录成功')
    router.push(resolveAfterLoginPath(result.user.role))
  } finally {
    codeLoginLoading.value = false
  }
}

async function handleRegister() {
  if (!validateRegister()) {
    return
  }
  registerLoading.value = true
  try {
    const target = activeRegisterTarget()
    await authApi.register({
      username: registerForm.username.trim(),
      password: registerForm.password,
      realName: registerForm.realName.trim(),
      studentNo: registerForm.studentNo.trim(),
      registerChannel: registerMode.value,
      phone: registerMode.value === 'PHONE' ? target : undefined,
      email: registerMode.value === 'EMAIL' ? target : undefined,
      verificationCode: registerForm.verificationCode.trim(),
    })
    ElMessage.success('注册成功，请使用新账号登录')
    activeTab.value = 'login'
    loginMode.value = 'password'
    passwordLoginForm.identifier = target
    passwordLoginForm.password = registerForm.password
    registerForm.username = ''
    registerForm.password = ''
    registerForm.realName = ''
    registerForm.studentNo = ''
    registerForm.phone = ''
    registerForm.email = ''
    registerForm.verificationCode = ''
  } finally {
    registerLoading.value = false
  }
}

async function handleSendCode(kind: CountdownKey) {
  if (countdowns.value[kind] > 0 || sendLoading.value[kind]) {
    return
  }

  const config = {
    loginPhone: { scene: 'LOGIN' as const, channel: 'PHONE' as const, target: codeLoginForm.phone.trim(), valid: isPhone(codeLoginForm.phone) },
    loginEmail: { scene: 'LOGIN' as const, channel: 'EMAIL' as const, target: codeLoginForm.email.trim().toLowerCase(), valid: isEmail(codeLoginForm.email) },
    registerPhone: { scene: 'REGISTER' as const, channel: 'PHONE' as const, target: registerForm.phone.trim(), valid: isPhone(registerForm.phone) },
    registerEmail: { scene: 'REGISTER' as const, channel: 'EMAIL' as const, target: registerForm.email.trim().toLowerCase(), valid: isEmail(registerForm.email) },
  }[kind]

  if (!config.valid) {
    ElMessage.warning(config.channel === 'PHONE' ? '请输入正确的手机号' : '请输入正确的邮箱')
    return
  }

  sendLoading.value[kind] = true
  try {
    await authApi.sendVerificationCode(config)
    startCountdown(kind)
    ElMessage.success('验证码已发送，请注意查收')
  } finally {
    sendLoading.value[kind] = false
  }
}
</script>

<template>
  <div class="login-page">
    <div class="page-shell login-stage">
      <section class="login-hero">
        <div class="hero-top">
          <p class="eyebrow">Campus Sports Center</p>
          <span class="status-pill">正式运行中</span>
        </div>

        <div class="hero-main">
          <h1>校园羽毛球场在线预约</h1>

          <div class="hero-image" aria-hidden="true">
            <div class="shuttle-art">
              <div class="shuttle-feathers">
                <span class="feather feather-left"></span>
                <span class="feather feather-mid-left"></span>
                <span class="feather feather-mid"></span>
                <span class="feather feather-mid-right"></span>
                <span class="feather feather-right"></span>
              </div>
              <div class="shuttle-band"></div>
              <div class="shuttle-core"></div>
              <div class="shuttle-shadow"></div>
            </div>
          </div>
        </div>
      </section>

      <aside class="glass-panel auth-panel">

        <div class="auth-head">
          <p class="eyebrow">Student Access</p>
          <h2>登录与注册</h2>
        </div>

        <div class="form-shell">
          <el-tabs v-model="activeTab" stretch class="auth-tabs">
            <el-tab-pane label="登录" name="login">
              <div class="mode-switch">
                <el-radio-group v-model="loginMode" size="large">
                  <el-radio-button label="password">密码登录</el-radio-button>
                  <el-radio-button label="phoneCode">手机验证码</el-radio-button>
                  <el-radio-button label="emailCode">邮箱验证码</el-radio-button>
                </el-radio-group>
              </div>

              <el-form label-position="top"
                @submit.prevent="loginMode === 'password' ? handlePasswordLogin() : handleCodeLogin()">
                <template v-if="loginMode === 'password'">
                  <el-form-item label="用户名 / 手机号 / 邮箱">
                    <el-input v-model="passwordLoginForm.identifier" placeholder="用户名 / 手机号 / 邮箱" />
                  </el-form-item>
                  <el-form-item label="密码">
                    <el-input v-model="passwordLoginForm.password" type="password" show-password placeholder="请输入密码" />
                  </el-form-item>
                  <el-button type="primary" class="submit-button" :loading="loginLoading" @click="handlePasswordLogin">
                    进入系统
                  </el-button>
                </template>

                <template v-else-if="loginMode === 'phoneCode'">
                  <el-form-item label="手机号">
                    <el-input v-model="codeLoginForm.phone" placeholder="请输入手机号" />
                  </el-form-item>
                  <el-form-item label="验证码">
                    <el-input v-model="codeLoginForm.verificationCode" maxlength="6" placeholder="请输入 6 位验证码">
                      <template #append>
                        <el-button class="send-button" :loading="sendLoading.loginPhone"
                          :disabled="countdowns.loginPhone > 0" @click="handleSendCode('loginPhone')">
                          {{ countdowns.loginPhone > 0 ? `${countdowns.loginPhone}s` : '发送验证码' }}
                        </el-button>
                      </template>
                    </el-input>
                  </el-form-item>
                  <el-button type="primary" class="submit-button" :loading="codeLoginLoading" @click="handleCodeLogin">
                    验证码登录
                  </el-button>
                </template>

                <template v-else>
                  <el-form-item label="邮箱">
                    <el-input v-model="codeLoginForm.email" placeholder="请输入邮箱" />
                  </el-form-item>
                  <el-form-item label="验证码">
                    <el-input v-model="codeLoginForm.verificationCode" maxlength="6" placeholder="请输入 6 位验证码">
                      <template #append>
                        <el-button class="send-button" :loading="sendLoading.loginEmail"
                          :disabled="countdowns.loginEmail > 0" @click="handleSendCode('loginEmail')">
                          {{ countdowns.loginEmail > 0 ? `${countdowns.loginEmail}s` : '发送验证码' }}
                        </el-button>
                      </template>
                    </el-input>
                  </el-form-item>
                  <el-button type="primary" class="submit-button" :loading="codeLoginLoading" @click="handleCodeLogin">
                    验证码登录
                  </el-button>
                </template>
              </el-form>
            </el-tab-pane>

            <el-tab-pane label="注册" name="register">
              <div class="mode-switch">
                <el-radio-group v-model="registerMode" size="large">
                  <el-radio-button label="PHONE">手机号注册</el-radio-button>
                  <el-radio-button label="EMAIL">邮箱注册</el-radio-button>
                </el-radio-group>
              </div>

              <el-form label-position="top" @submit.prevent="handleRegister">
                <el-form-item label="登录账号">
                  <el-input v-model="registerForm.username" placeholder="例如：student05" />
                </el-form-item>
                <el-form-item label="登录密码">
                  <el-input v-model="registerForm.password" type="password" show-password placeholder="至少 6 位" />
                </el-form-item>
                <el-form-item label="真实姓名">
                  <el-input v-model="registerForm.realName" placeholder="请输入真实姓名" />
                </el-form-item>
                <el-form-item label="学号">
                  <el-input v-model="registerForm.studentNo" placeholder="请输入学号" />
                </el-form-item>

                <el-form-item v-if="registerMode === 'PHONE'" label="手机号">
                  <el-input v-model="registerForm.phone" placeholder="请输入手机号" />
                </el-form-item>
                <el-form-item v-else label="邮箱">
                  <el-input v-model="registerForm.email" placeholder="请输入邮箱" />
                </el-form-item>

                <el-form-item label="验证码">
                  <el-input v-model="registerForm.verificationCode" maxlength="6" placeholder="请输入 6 位验证码">
                    <template #append>
                      <el-button class="send-button"
                        :loading="sendLoading[registerMode === 'PHONE' ? 'registerPhone' : 'registerEmail']"
                        :disabled="countdowns[registerMode === 'PHONE' ? 'registerPhone' : 'registerEmail'] > 0"
                        @click="handleSendCode(registerMode === 'PHONE' ? 'registerPhone' : 'registerEmail')">
                        {{
                          countdowns[registerMode === 'PHONE' ? 'registerPhone' : 'registerEmail'] > 0
                            ? `${countdowns[registerMode === 'PHONE' ? 'registerPhone' : 'registerEmail']}s`
                            : '发送验证码'
                        }}
                      </el-button>
                    </template>
                  </el-input>
                </el-form-item>
                <el-button type="primary" class="submit-button" :loading="registerLoading" @click="handleRegister">
                  提交注册
                </el-button>
              </el-form>
            </el-tab-pane>
          </el-tabs>
        </div>
      </aside>
    </div>
  </div>
</template>

<style scoped>
.login-page {
  min-height: 100svh;
  padding: 14px 0;
  display: flex;
  align-items: flex-start;
  overflow-y: auto;
}

.login-stage {
  display: grid;
  grid-template-columns: minmax(0, 1.18fr) minmax(380px, 500px);
  gap: 24px;
  width: 100%;
  min-height: calc(100svh - 28px);
  align-items: stretch;
}

.login-hero {
  position: relative;
  overflow: hidden;
  display: grid;
  grid-template-rows: auto 1fr;
  padding: 30px 34px;
  border-radius: 36px;
  background: linear-gradient(135deg, rgba(8, 23, 40, 0.98) 0%, rgba(12, 34, 58, 0.97) 55%, rgba(18, 54, 89, 0.96) 100%);
  color: rgba(247, 244, 238, 0.96);
  box-shadow: 0 30px 80px rgba(7, 19, 34, 0.24);
  animation: rise-in 0.8s ease;
}

.hero-top,
.hero-main {
  position: relative;
  z-index: 1;
}

.hero-top {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 18px;
}

.status-pill {
  display: inline-flex;
  align-items: center;
  justify-content: center;
  min-width: 96px;
  height: 34px;
  padding: 0 14px;
  border-radius: 999px;
  background: rgba(255, 245, 225, 0.12);
  border: 1px solid rgba(255, 240, 210, 0.22);
  color: #f2d49f;
  font-size: 13px;
  font-weight: 700;
}

.hero-main {
  display: grid;
  align-content: center;
  gap: 34px;
  min-height: 0;
}

.login-hero h1 {
  margin: 0;
  max-width: 760px;
  font-size: clamp(40px, 4.3vw, 62px);
  line-height: 1.06;
  letter-spacing: -0.04em;
}

.hero-image {
  display: flex;
  align-items: center;
  justify-content: center;
  min-height: 360px;
  border-radius: 32px;
  background: linear-gradient(180deg, rgba(255, 245, 225, 0.06), rgba(255, 245, 225, 0.02));
  border: 1px solid rgba(255, 239, 207, 0.12);
}

.shuttle-art {
  position: relative;
  width: min(62%, 360px);
  aspect-ratio: 0.84;
  transform: rotate(-6deg);
}

.shuttle-feathers {
  position: absolute;
  inset: 0 0 34% 0;
}

.feather {
  position: absolute;
  bottom: 0;
  width: 58px;
  height: 76%;
  border: 3px solid rgba(247, 241, 229, 0.9);
  border-bottom: 0;
  border-radius: 60px 60px 16px 16px;
  background: linear-gradient(180deg, rgba(255, 255, 255, 0.1), rgba(255, 255, 255, 0.02));
}

.feather::after {
  content: '';
  position: absolute;
  left: 50%;
  top: 12%;
  bottom: 12%;
  width: 2px;
  transform: translateX(-50%);
  background: rgba(247, 241, 229, 0.88);
}

.feather-left {
  left: 4%;
  transform: rotate(-17deg);
}

.feather-mid-left {
  left: 24%;
  transform: rotate(-8deg);
}

.feather-mid {
  left: calc(50% - 29px);
}

.feather-mid-right {
  right: 24%;
  transform: rotate(8deg);
}

.feather-right {
  right: 4%;
  transform: rotate(17deg);
}

.shuttle-band {
  position: absolute;
  left: 22%;
  right: 22%;
  bottom: 24%;
  height: 22px;
  border-radius: 999px;
  background: linear-gradient(180deg, rgba(250, 243, 229, 0.96), rgba(232, 217, 188, 0.92));
  box-shadow: 0 10px 24px rgba(5, 15, 28, 0.18);
}

.shuttle-core {
  position: absolute;
  left: 30%;
  right: 30%;
  bottom: 0;
  height: 34%;
  border-radius: 45% 45% 54% 54%;
  background: linear-gradient(180deg, #e5c58d 0%, #cf9f57 100%);
  box-shadow: 0 18px 34px rgba(5, 15, 28, 0.22);
}

.shuttle-shadow {
  position: absolute;
  left: 18%;
  right: 18%;
  bottom: -6%;
  height: 12%;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(5, 16, 29, 0.34), transparent 70%);
}

.auth-panel {
  display: grid;
  gap: 14px;
  align-content: start;
  min-height: 0;
  max-height: calc(100svh - 28px);
  overflow-y: auto;
  padding: 18px 18px 16px;
  border-radius: 36px;
  background: linear-gradient(180deg, rgba(255, 252, 247, 0.96) 0%, rgba(250, 245, 237, 0.92) 100%);
  border: 1px solid rgba(18, 41, 68, 0.12);
  animation: rise-in 0.9s ease;
}

.auth-topbar {
  display: flex;
  justify-content: space-between;
  gap: 12px;
  align-items: center;
}

.access-chip,
.access-state {
  display: inline-flex;
  align-items: center;
  min-height: 32px;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 700;
}

.access-chip {
  padding: 0 12px;
  background: rgba(185, 133, 56, 0.12);
  color: #9f6f29;
  letter-spacing: 0.08em;
  text-transform: uppercase;
}

.access-state {
  padding: 0 10px;
  color: var(--navy);
  background: rgba(14, 39, 66, 0.05);
}

.auth-head h2 {
  margin: 10px 0 0;
  font-size: 30px;
  color: var(--navy);
}

.form-shell {
  padding: 14px 14px 12px;
  border-radius: 28px;
  background: rgba(255, 255, 255, 0.56);
  border: 1px solid rgba(18, 41, 68, 0.08);
}

.auth-tabs {
  margin-top: 2px;
}

.mode-switch {
  margin: 6px 0 18px;
}

.submit-button {
  width: 100%;
  height: 46px;
  margin-top: 10px;
}

.send-button {
  min-width: 110px;
  font-weight: 700;
}

:deep(.el-form-item__label) {
  color: var(--navy);
  font-weight: 600;
}

:deep(.el-input__wrapper),
:deep(.el-textarea__wrapper) {
  border-radius: 16px;
  background: rgba(255, 255, 255, 0.92);
  box-shadow: 0 0 0 1px rgba(18, 41, 68, 0.08) inset;
}

:deep(.el-input-group__append) {
  padding: 0;
  border-radius: 0 16px 16px 0;
  overflow: hidden;
  background: rgba(245, 239, 229, 0.92);
}

:deep(.el-radio-group) {
  display: flex;
  width: 100%;
}

:deep(.el-radio-button) {
  flex: 1;
}

:deep(.el-radio-button__inner) {
  width: 100%;
  border-radius: 14px;
  border: 1px solid rgba(18, 41, 68, 0.08);
  background: rgba(255, 255, 255, 0.8);
  box-shadow: none;
  font-weight: 700;
}

:deep(.el-radio-button:first-child .el-radio-button__inner),
:deep(.el-radio-button:last-child .el-radio-button__inner) {
  border-radius: 14px;
}

:deep(.el-radio-button__original-radio:checked + .el-radio-button__inner) {
  background: rgba(14, 39, 66, 0.96);
  border-color: rgba(14, 39, 66, 0.96);
  box-shadow: none;
}

:deep(.el-tabs__item) {
  font-weight: 700;
}

@media (max-width: 1160px) {
  .login-stage {
    grid-template-columns: 1fr;
    min-height: auto;
  }

  .auth-panel {
    max-height: none;
    overflow: visible;
  }

  .hero-top {
    flex-direction: column;
    align-items: flex-start;
  }
}

@media (max-width: 768px) {
  .login-page {
    padding: 12px 0;
  }

  .login-hero,
  .auth-panel {
    padding: 24px 20px;
    border-radius: 28px;
  }

  .login-hero h1 {
    font-size: 36px;
  }

  .hero-image {
    min-height: 280px;
  }

  .shuttle-art {
    width: min(78%, 280px);
  }

  :deep(.el-radio-group) {
    flex-direction: column;
    gap: 8px;
  }
}
</style>
