import { api } from '../../utils/request'
Page({
  data: { detail: null as any, desc: '', afterPhoto: '' },
  onLoad(o: any) { this.load(Number(o.id)) },
  async load(id: number) {
    try {
      const d: any = await api.recordDetail(id)
      this.setData({ detail: d })
    } catch (e) { console.warn(e) }
  },
  onDesc(e: any) { this.setData({ desc: e.detail.value }) },
  chooseAfter() {
    wx.chooseMedia({ count: 1, mediaType: ['image'], sourceType: ['camera', 'album'],
      success: (r: any) => this.setData({ afterPhoto: r.tempFiles[0].tempFilePath }) })
  },
  async submitRectify() {
    const d = this.data.detail
    if (!this.data.afterPhoto) return wx.showToast({ title: '请至少上传 1 张整改后照片', icon: 'none' })
    await api.transition(d.id, { toStatus: '待审核', comment: this.data.desc || '已完成现场整改' })
    wx.showToast({ title: '整改已提交，进入待审核', icon: 'success' })
    this.load(d.id)
  },
  audit(e: any) {
    const to = e.currentTarget.dataset.to
    const d = this.data.detail
    wx.showModal({
      title: to === '审核通过' ? '审核通过' : '驳回整改',
      editable: true, placeholderText: '请输入审核意见（驳回必填）',
      success: async (r) => {
        if (!r.confirm) return
        if (to === '待整改' && !r.content) return wx.showToast({ title: '驳回必须填写意见', icon: 'none' })
        await api.transition(d.id, { toStatus: to, comment: r.content || '审核通过' })
        wx.showToast({ title: '处理成功', icon: 'success' })
        this.load(d.id)
      }
    })
  }
})
