import { api } from '../../utils/request'

/** 线下培训：报名参训 + 扫码签到，结果写回服务端台账 */
Page({
  data: { detail: null as any },
  recordId: 0,
  onLoad(o: any) { this.recordId = Number(o.id || 0); this.load() },
  async load() {
    try {
      this.setData({ detail: await api.recordDetail(this.recordId) })
    } catch (e: any) {
      wx.showToast({ title: e?.message || '培训详情加载失败', icon: 'none' })
    }
  },
  async enroll() {
    if (this.data.detail?.status !== '进行中') return wx.showToast({ title: '仅「进行中」培训可报名', icon: 'none' })
    if (this.data.detail?.enrollStatus === '已报名') return wx.showToast({ title: '已报名，等待开课', icon: 'none' })
    try {
      await api.updateRecord(this.recordId, { enrollStatus: '已报名', enrollAt: new Date().toISOString() })
      wx.showToast({ title: '报名成功', icon: 'success' })
      this.load()
    } catch (e: any) {
      wx.showToast({ title: e?.message || '报名失败', icon: 'none' })
    }
  },
  signIn() {
    if (this.data.detail?.status !== '进行中') return wx.showToast({ title: '仅「进行中」培训可签到', icon: 'none' })
    wx.scanCode({
      onlyFromCamera: false,
      success: async (res) => {
        try {
          await api.updateRecord(this.recordId, {
            signStatus: '已签到', signCode: res.result || 'MANUAL',
            signAt: new Date().toISOString(), attendance: 1
          })
          wx.showToast({ title: '签到成功', icon: 'success' })
          this.load()
        } catch (e: any) {
          wx.showToast({ title: e?.message || '签到失败', icon: 'none' })
        }
      },
      fail: () => wx.showToast({ title: '已取消扫码', icon: 'none' })
    })
  }
})
