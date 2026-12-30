import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import { api } from '@/api'

const APPROVER_ROLES = ['admin', 'sub_admin', 'ehs']
const READONLY_ROLES = ['manager', 'auditor']

export interface TabItem { route: string; name: string; title: string; module: string }
export interface MenuItem { code: string; name: string; route: string; domain: string }
export interface MenuGroup { name: string; domain: string; icon: string; children: MenuItem[] }

export const useAppStore = defineStore('app', () => {
  const token = ref(localStorage.getItem('ehs_token') || '')
  const user = ref<any>(null)
  const tenants = ref<any[]>([])
  const currentTenantId = ref<number>(Number(localStorage.getItem('ehs_tenant_id') || 1))
  const menus = ref<MenuGroup[]>([])
  const modules = ref<any[]>([])
  const dicts = ref<Record<string, any[]>>({})
  const tabs = ref<TabItem[]>(JSON.parse(localStorage.getItem('ehs_tabs') || '[]'))
  const activeTab = ref('')
  const colorWeak = ref(localStorage.getItem('ehs_color_weak') === '1')
  const unread = ref(0)
  const collapsed = ref(false)
  const drawerDomain = ref('')
  // 成员视角（普通员工权限）：本地持久化，通过 X-View-Mode 请求头让后端同步降权
  const memberView = ref(localStorage.getItem('ehs_member_view') === '1')
  const isApproverRole = computed(() => APPROVER_ROLES.includes(user.value?.roleCode || ''))
  const isReadOnlyRole = computed(() => READONLY_ROLES.includes(user.value?.roleCode || ''))
  const isApprover = computed(() => isApproverRole.value && !memberView.value)

  function setMemberView(v: boolean) {
    memberView.value = v
    localStorage.setItem('ehs_member_view', v ? '1' : '0')
  }

  const persistTabs = () => localStorage.setItem('ehs_tabs', JSON.stringify(tabs.value))

  async function loadMeta() {
    const [m, d] = await Promise.all([api.modules(), api.dicts()])
    modules.value = m.data || []
    dicts.value = d.data || {}
    await loadMenus()
  }

  async function loadMenus() {
    const res = await api.menus()
    menus.value = res.data || []
  }

  async function refreshUser() {
    const res = await api.info()
    user.value = res.data
    tenants.value = res.data?.tenants || []
    currentTenantId.value = res.data?.currentTenantId || 1
    localStorage.setItem('ehs_tenant_id', String(currentTenantId.value))
    return res.data
  }

  async function init() {
    await Promise.all([refreshUser(), loadMeta()])
    applyColorWeak()
  }

  function applyColorWeak() {
    document.body.classList.toggle('color-weak', colorWeak.value)
    localStorage.setItem('ehs_color_weak', colorWeak.value ? '1' : '0')
  }

  /** 右上角角标 = 未读站内消息数（读消息 / 审批后调用以即时刷新） */
  async function refreshUnread() {
    try {
      const res = await api.messages()
      unread.value = (res.data || []).filter((m: any) => !m.readFlag).length
    } catch { }
  }

  function addTab(tab: TabItem) {
    if (!tabs.value.some(t => t.route === tab.route)) tabs.value.push(tab)
    activeTab.value = tab.route
    persistTabs()
  }

  function closeTab(route: string) {
    const idx = tabs.value.findIndex(t => t.route === route)
    if (idx === -1) return
    tabs.value.splice(idx, 1)
    if (activeTab.value === route) {
      activeTab.value = tabs.value[Math.max(0, idx - 1)]?.route || '/dashboard'
    }
    persistTabs()
  }

  function closeOtherTabs(route: string) {
    tabs.value = tabs.value.filter(t => t.route === route || t.name === 'dashboard')
    activeTab.value = route
    persistTabs()
  }

  function closeAllTabs() {
    tabs.value = []
    persistTabs()
  }

  function moduleByCode(code: string) {
    return modules.value.find((m: any) => m.code === code)
  }

  function menuByRoute(route: string) {
    for (const g of menus.value) {
      const c = g.children.find(x => x.route === route)
      if (c) return { group: g, item: c }
    }
    return null
  }

  function logout() {
    token.value = ''
    user.value = null
    localStorage.removeItem('ehs_token')
    localStorage.removeItem('ehs_tabs')
    tabs.value = []
  }

  return {
    token, user, tenants, currentTenantId, menus, modules, dicts, tabs, activeTab,
    colorWeak, unread, collapsed, drawerDomain, memberView, isApproverRole, isReadOnlyRole, isApprover,
    setMemberView,
    init, loadMeta, loadMenus, refreshUser, applyColorWeak, refreshUnread, addTab, closeTab,
    closeOtherTabs, closeAllTabs, moduleByCode, menuByRoute, logout
  }
})
