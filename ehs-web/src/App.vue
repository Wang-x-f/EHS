<template>
  <router-view v-if="route.path === '/login'" />
  <a-layout v-else class="ehs-layout" style="height:100vh">
    <a-layout-sider :width="collapsed ? 64 : 232" :collapsible="false" style="height:100vh;overflow:hidden">
      <div class="ehs-sider">
        <div class="ehs-logo" @click="router.push('/dashboard')">
          <div class="mark"><icon-shield-check /></div>
          <div v-if="!collapsed" class="txt">EHS平台<small>EHS PLATFORM</small></div>
        </div>
        <div class="ehs-menu-scroll">
          <div class="ehs-menu-domain" v-if="!collapsed">工作台</div>
          <div class="ehs-menu-group-title" :class="{ active: route.path === '/dashboard' }"
            @click="router.push('/dashboard')">
            <span class="flex aic gap8"><icon-dashboard :size="16" /> <span v-if="!collapsed">工作台</span></span>
          </div>

          <template v-for="(g, gi) in visibleMenus" :key="g.name">
            <div class="ehs-menu-domain" v-if="!collapsed && (gi === 0 || g.domain !== visibleMenus[gi - 1].domain)">
              {{ g.domain }}
            </div>
            <div class="ehs-menu-group-title" :class="{ active: openGroup === g.name || hasActive(g) }"
              @click="toggleGroup(g)">
              <span class="flex aic gap8">
                <component :is="g.icon" :size="16" />
                <span v-if="!collapsed">{{ g.name }}</span>
              </span>
              <span v-if="!collapsed" class="flex aic gap8" @click.stop="openDrawer(g)">
                <span style="font-size:10px;opacity:.65">{{ g.children.length }}</span>
                <icon-right :size="12" />
              </span>
            </div>
            <div class="ehs-menu-children" v-if="!collapsed && openGroup === g.name">
              <div v-for="c in g.children" :key="c.code" class="ehs-menu-child"
                :class="{ active: route.path === c.route }" @click="go(c.route)">
                <span>{{ c.name }}</span>
              </div>
            </div>
          </template>
        </div>
        <div v-if="!collapsed" style="padding:10px 16px;border-top:1px solid rgba(255,255,255,.08);font-size:11px;color:#6F86A8">
          W-V1.0 · 多租户 / 色弱模式可切换
        </div>
      </div>
    </a-layout-sider>

    <a-layout>
      <a-layout-header class="ehs-header">
        <div class="flex aic gap12" style="min-width:0">
          <a-button shape="square" type="text" @click="collapsed = !collapsed">
            <template #icon><icon-menu /></template>
          </a-button>
          <a-breadcrumb class="container-breadcrumb">
            <a-breadcrumb-item><icon-apps /></a-breadcrumb-item>
            <a-breadcrumb-item>{{ currentGroupName || '工作台' }}</a-breadcrumb-item>
            <a-breadcrumb-item v-if="currentItemName">{{ currentItemName }}</a-breadcrumb-item>
          </a-breadcrumb>
        </div>

        <div class="flex aic gap12">
          <a-input-search v-model="globalSearch" placeholder="全局搜索：菜单 / 编号 / 名称" style="width:250px"
            allow-clear @search="onGlobalSearch">
            <template #prefix><icon-search /></template>
          </a-input-search>
          <a-select v-model="tenantId" :options="tenantOptions" size="small" style="width:180px"
            @change="switchTenant" title="切换企业 / 多租户视角" />
          <a-tooltip content="色弱模式（高对比边框+文字标识）">
            <a-switch v-model="store.colorWeak" size="small" @change="store.applyColorWeak()">
              <template #checked-text>色弱</template>
            </a-switch>
          </a-tooltip>
          <a-badge :count="store.unread" :max="99">
            <a-button shape="circle" type="text" @click="router.push('/message-center')">
              <template #icon><icon-notification /></template>
            </a-button>
          </a-badge>
          <a-dropdown>
            <a-button type="text">
              <icon-user /> {{ store.user?.realName || '管理员' }} <icon-down />
            </a-button>
            <template #content>
              <a-doption @click="router.push('/todo-center')">待办中心</a-doption>
              <a-doption v-if="store.isApprover" @click="router.push('/audit-log')">审计日志</a-doption>
              <a-doption v-if="store.isApprover" @click="router.push('/monitor/screen')">数据大屏</a-doption>
              <a-doption v-if="store.isApproverRole" @click="toggleMemberView">
                {{ store.memberView ? '切换管理员视角' : '切换成员身份（员工视角）' }}
              </a-doption>
              <a-doption @click="doLogout">退出登录</a-doption>
            </template>
          </a-dropdown>
        </div>
      </a-layout-header>

      <div class="ehs-tabs-bar">
        <a-tabs type="card" size="small" :active-key="route.path" :editable="true" @change="go"
          @delete="closeTab" @edit="onTabEdit" :animation="false">
          <a-tab-pane v-for="t in store.tabs" :key="t.route" :title="t.title" />
        </a-tabs>
      </div>

      <a-layout-content class="ehs-content">
        <router-view :key="route.fullPath" />
      </a-layout-content>
    </a-layout>

    <!-- 线上同款：320px 管理域抽屉 -->
    <a-drawer :visible="!!store.drawerDomain" :width="320" :title="`${store.drawerDomain} · 二级入口`"
      @cancel="store.drawerDomain = ''" :footer="false">
      <a-input-search v-model="drawerKeyword" placeholder="筛选二级菜单" allow-clear style="margin-bottom:12px" />
      <div v-for="g in drawerGroups" :key="g.name" style="margin-bottom:16px">
        <div class="section-title">{{ g.name }}</div>
        <div v-for="c in g.children" :key="c.code" class="todo-chip mb12" @click="go(c.route); store.drawerDomain = ''">
          <span>{{ c.name }}</span><icon-right />
        </div>
      </div>
    </a-drawer>
  </a-layout>
</template>

<script setup lang="ts">
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { Message, Modal } from '@arco-design/web-vue'
import { api } from '@/api'
import { useAppStore } from '@/stores/app'

const route = useRoute()
const router = useRouter()
const store = useAppStore()
const collapsed = ref(false)
const openGroup = ref('')
const globalSearch = ref('')
const drawerKeyword = ref('')
const tenantId = ref(store.currentTenantId)

const tenantOptions = computed(() => store.tenants.map((t: any) => ({
  label: Number(t.id) === 1 ? 'EHS平台' : (t.shortName || t.name), value: t.id
})))
const currentMatch = computed(() => store.menuByRoute(route.path))
const currentGroupName = computed(() => currentMatch.value?.group?.name || (['/dashboard','/todo-center','/message-center','/audit-log'].includes(route.path) ? '工作台' : '业务模块'))
const currentItemName = computed(() => currentMatch.value?.item?.name || '')
// 成员视角隐藏组织管理 / 积分审核等管理类菜单，仅保留员工可用业务入口
const MANAGER_ONLY_MENU_CODES = ['org-admin', 'org-invite', 'org-group', 'org-member', 'points', 'law-library']
const visibleMenus = computed(() => {
  if (store.isApprover) return store.menus
  return store.menus
    .map(g => ({ ...g, children: g.children.filter((c: any) => !MANAGER_ONLY_MENU_CODES.includes(c.code)) }))
    .filter(g => g.children.length > 0)
})
const drawerGroups = computed(() => {
  const q = drawerKeyword.value.trim()
  return store.menus.filter(g => g.name === store.drawerDomain).map(g => ({
    ...g,
    children: q ? g.children.filter((c: any) => c.name.includes(q)) : g.children
  }))
})

function hasActive(g: any) { return g.children.some((c: any) => c.route === route.path) }
function toggleGroup(g: any) {
  openGroup.value = openGroup.value === g.name ? '' : g.name
  if (openGroup.value) store.drawerDomain = ''
}
function openDrawer(g: any) { store.drawerDomain = g.name; openGroup.value = g.name }
function go(path: string) {
  if (path && path !== route.path) router.push(path)
}
function closeTab(key: string) {
  store.closeTab(key)
  if (route.path === key) router.push(store.activeTab || '/dashboard')
}
function onTabEdit(_: any, action: string) {
  if (action === 'close-others') store.closeOtherTabs(route.path)
  if (action === 'close-all') { store.closeAllTabs(); router.push('/dashboard') }
}
function onGlobalSearch() {
  const q = globalSearch.value.trim().toLowerCase()
  if (!q) return
  const hit = store.menus.flatMap(g => g.children).find((c: any) => c.name.toLowerCase().includes(q))
  if (hit) { go(hit.route); Message.success(`已定位菜单：${hit.name}`); return }
  const mod = store.modules.find((m: any) => m.name.toLowerCase().includes(q))
  if (mod) { go(mod.route); Message.success(`已定位业务模块：${mod.name}`); return }
  const first = store.menus[0]?.children?.[0]
  if (first) go(first.route)
  Message.info(`未匹配菜单，已按关键字「${globalSearch.value}」进入台账检索`)
}
async function switchTenant(id: number) {
  const res = await api.switchTenant(id)
  store.token = res.data.token
  localStorage.setItem('ehs_token', res.data.token)
  localStorage.setItem('ehs_tenant_id', String(id))
  await store.refreshUser()
  Message.success('已切换企业数据域，工作台与全部台账同步刷新')
  router.push('/dashboard')
}
function toggleMemberView() {
  const cur = store.memberView
  Modal.confirm({
    title: cur ? '切换为管理员视角' : '切换为成员视角',
    content: cur
      ? '恢复管理员权限：可编辑、审核、删除与查看全量数据。'
      : '切换后按普通员工权限执行：不可编辑、审核、删除，仅可查看本人数据与上报业务。',
    onOk: () => {
      store.setMemberView(!cur)
      Message.success(`已切换为${cur ? '管理员' : '成员'}视角`)
      setTimeout(() => location.reload(), 200)
    }
  })
}
function doLogout() {
  store.logout()
  router.push('/login')
}

onMounted(async () => {
  try {
    if (store.token) {
      await store.init()
      tenantId.value = store.currentTenantId
      // 默认展开第一个含二级入口的菜单
      openGroup.value = store.menus[0]?.name || ''
      const res = await api.todos()
      store.unread = (res.data || []).filter((t: any) => t.status === '待处理').length
    }
  } catch (e) { console.warn(e) }
})
watch(() => route.path, () => {
  const m = store.menuByRoute(route.path)
  if (m) openGroup.value = m.group.name
})
</script>
