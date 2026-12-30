import { api } from '../../utils/request'
const STATUSES = ['待整改', '待分配', '待审核', '审核通过', '无需整改']
Page({
  data: { tabs: STATUSES, status: '待整改', onlyMe: true, rows: [] as any[], total: 0 },
  onLoad(o: any) { if (o.status) this.setData({ status: o.status }) },
  onShow() { this.load() },
  onPullDownRefresh() { this.load().finally(() => wx.stopPullDownRefresh()) },
  async load() {
    try {
      const res: any = await api.records('hazard', { status: this.data.status, size: 30 })
      this.setData({ rows: res.rows || [], total: res.total || 0 })
    } catch (e) { console.warn(e) }
  },
  pick(e: any) { this.setData({ status: e.currentTarget.dataset.v }); this.load() },
  toggleMe(e: any) {
    this.setData({ onlyMe: e.detail.value })
    this.load()
  },
  open(e: any) { wx.navigateTo({ url: `/pages/hazard-detail/hazard-detail?id=${e.currentTarget.dataset.id}` }) }
})
