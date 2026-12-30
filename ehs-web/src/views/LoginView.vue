<template>
  <div class="login-page">
    <div class="login-left">
      <div class="login-brand">
        <div class="logo"><icon-shield-check /></div>
        <div>
          <h1>EHS平台</h1>
          <p>SAFEMA ENVIRONMENT · HEALTH · SAFETY</p>
        </div>
      </div>
      <div class="login-hero">
        <h2>与您一同开启<br/>数字化安全的新篇章</h2>
        <p>以「人 · 机 · 物 · 法 · 环」为核心，覆盖隐患排查、特殊作业、培训考试、设备点检与风险管控全生命周期，让每份安全数据可追溯、可统计、可举证。</p>
        <div class="login-features">
          <div><strong>H</strong><span>职业健康</span></div>
          <div><strong>S</strong><span>安全生产</span></div>
          <div><strong>E</strong><span>环境保护</span></div>
          <div><strong>3 端</strong><span>Web · 小程序 · 大屏</span></div>
        </div>
      </div>
      <div style="z-index:2;opacity:.6;font-size:12px">© 2026 EHS平台 · W-V1.0</div>
    </div>

    <div class="login-right">
      <div class="login-card">
        <h3>欢迎使用</h3>
        <div class="sub">EHS平台企业管理后台</div>
        <a-tabs v-model:active-key="loginType" :animation="false">
          <a-tab-pane key="password" title="账号密码登录">
            <a-form :model="form" layout="vertical" @submit-success="doLogin">
              <a-form-item field="username" label="账号/手机号" :rules="[{ required: true, message: '请输入账号/手机号' }]">
                <a-input v-model="form.username" placeholder="账号/手机号" size="large" allow-clear>
                  <template #prefix><icon-user /></template>
                </a-input>
              </a-form-item>
              <a-form-item field="password" label="密码" :rules="[{ required: true, message: '请输入密码' }]">
                <a-input-password v-model="form.password" placeholder="密码" size="large" allow-clear>
                  <template #prefix><icon-lock /></template>
                </a-input-password>
              </a-form-item>
              <a-form-item>
                <a-button type="primary" long size="large" :loading="loading" html-type="submit">登录</a-button>
              </a-form-item>
            </a-form>
          </a-tab-pane>
          <a-tab-pane key="qrcode" title="微信扫码登录">
            <div style="text-align:center;padding:8px 0 16px">
              <div class="qr-box">
                <icon-qrcode :size="96" style="color:#165DFF" />
              </div>
              <div style="margin:12px 0 4px;font-weight:600">请扫码关注公众号</div>
              <div class="muted" style="font-size:12px">扫码关注后微信一键登录（演示环境可直接点击登录）</div>
              <a-button type="primary" long size="large" style="margin-top:20px" :loading="loading" @click="qrLogin">我已关注，一键登录</a-button>
            </div>
          </a-tab-pane>
        </a-tabs>

        <div class="login-demo">
          <div style="font-weight:600;margin-bottom:2px">演示账号（密码统一 <code>123456</code>）</div>
          <div>
            <a-link @click="quick('admin')">admin · 企业主管理员</a-link>　
            <a-link @click="quick('ehs')">ehs · EHS 管理员</a-link>　
            <a-link @click="quick('subadmin')">subadmin · 子管理员</a-link>
          </div>
          <div>
            <a-link @click="quick('worker')">worker · 成员</a-link>　
            <a-link @click="quick('manager')">manager · 管理层</a-link>　
            <a-link @click="quick('auditor')">auditor · 外部审核</a-link>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, reactive } from 'vue'
import { useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { api } from '@/api'
import { useAppStore } from '@/stores/app'

const router = useRouter()
const store = useAppStore()
const loading = ref(false)
const loginType = ref('password')
const form = reactive({ username: 'admin', password: '123456' })

async function finish(res: any) {
  store.token = res.data.token
  localStorage.setItem('ehs_token', res.data.token)
  if (res.data.user?.tenantId) {
    store.currentTenantId = res.data.user.tenantId
    localStorage.setItem('ehs_tenant_id', String(res.data.user.tenantId))
  }
  await store.init()
  Message.success(`欢迎回来，${res.data.user?.realName}`)
  router.push('/dashboard')
}

async function doLogin() {
  loading.value = true
  try {
    const res = await api.login({ ...form, loginType: '密码登录' })
    await finish(res)
  } finally { loading.value = false }
}

async function quick(username: string) {
  loginType.value = 'password'
  form.username = username
  form.password = '123456'
  await doLogin()
}

async function qrLogin() {
  loading.value = true
  try {
    const res = await api.login({ loginType: '微信扫码登录' })
    await finish(res)
  } finally { loading.value = false }
}
</script>

<style scoped>
.qr-box { width: 160px; height: 160px; margin: 0 auto; border: 1px solid var(--ehs-border); border-radius: 10px;
  display: flex; align-items: center; justify-content: center; background: #F7FAFF; }
</style>
