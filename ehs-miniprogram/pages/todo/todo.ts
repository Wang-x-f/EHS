import { api } from '../../utils/request'
Page({
  data: { all: [] as any[], list: [] as any[], tab: '待处理', canApprove: false, loading: false },
  onShow() { this.load() },
  async load() {
    this.setData({ loading: true })
    try {
      const [all, me]: any[] = await Promise.all([api.todos(), api.info()])
      const rows = Array.isArray(all) ? all : []
      this.setData({
        all: rows,
        canApprove: ['admin', 'sub_admin', 'ehs'].includes(me?.user?.roleCode || me?.roleCode || '')
      })
      this.applyTab(this.data.tab)
    } catch (e) { console.warn(e) } finally { this.setData({ loading: false }) }
  },
  applyTab(tab: string) {
    const list = this.data.all.filter((t: any) => (tab === '待处理' ? t.status === '待处理' : t.status !== '待处理'))
    this.setData({ tab, list })
  },
  switchTab(e: any) {
    const tab = e.currentTarget.dataset.tab === '已处理' ? '已处理' : '待处理'
    this.applyTab(tab)
  },
  goApprove(e: any) {
    const id = Number(e.currentTarget.dataset.id)
    const todo = this.data.list.find((t: any) => Number(t.id) === id)
    if (!todo) return wx.showToast({ title: '待办不存在', icon: 'none' })
    if (!todo.recordId) return wx.showToast({ title: '该待办无关联单据', icon: 'none' })
    const module = encodeURIComponent(todo.module || '')
    wx.navigateTo({ url: `/pages/approval/approval?id=${todo.recordId}&module=${module}` })
  }
})
