import { api, request } from '../../utils/request'

/** 通用单据审批页：先展示单据详情与时间轴，再由人工选择流转状态并填写审批意见 */
Page({
  data: { detail: null as any, actions: [] as any[], statusClass: 'tag-orange', recordId: 0, module: '',
    canApprove: false, roleHint: '' },
  onLoad(o: any) {
    this.setData({ recordId: Number(o.id || 0), module: o.module || '' })
    this.load()
  },
  async load() {
    const id = this.data.recordId
    if (!id) return wx.showToast({ title: '缺少单据编号', icon: 'none' })
    try {
      const [d, me]: any[] = await Promise.all([api.recordDetail(id), api.info()])
      const status = d.status || ''
      const canApprove = ['admin', 'sub_admin', 'ehs'].includes(me?.roleCode || '')
      this.setData({
        detail: d,
        canApprove,
        roleHint: canApprove ? '' : '当前为员工 / 只读视角，无审批权限；仅管理员 / EHS 管理员可审批，您可提交整改或查看单据。',
        statusClass: ['审核通过', '已完成', '已通过', '生效中', '已关闭', '正常'].includes(status) ? 'tag-green' : 'tag-orange'
      })
      if (canApprove) await this.loadActions(d)
    } catch (e: any) {
      wx.showToast({ title: e?.message || '加载单据失败', icon: 'none' })
    }
  },
  async loadActions(d: any) {
    const code = this.data.module || d.module
    let candidates: string[] = []
    try {
      const def: any = await request({ url: `/meta/module/${encodeURIComponent(code)}` })
      candidates = def?.transitions?.[d.status] || (def?.statusTabs || []).filter((s: string) => s !== d.status)
    } catch { candidates = [] }
    candidates = [...new Set(candidates)].filter((s: string) => s !== d.status)
    // 隐患待整改 → 待审核 由指定整改人提交整改材料完成，审批端不直接流转
    if (code === 'hazard' && d.status === '待整改') candidates = candidates.filter((s: string) => s !== '待审核')
    const APPROVE = /通过|完成|生效|关闭|签署|验收|作业/
    const REJECT = /待整改|驳回|不通过|终止|取消|拉黑/
    const actions = candidates.slice(0, 6).map((to) => ({
      to,
      label: APPROVE.test(to) ? `通过 → ${to}` : REJECT.test(to) ? `驳回 → ${to}` : `流转 → ${to}`
    }))
    this.setData({ actions })
  },
  doApprove(e: any) {
    const to = e.currentTarget.dataset.to
    const label = e.currentTarget.dataset.label
    wx.showModal({
      title: label,
      content: `确认将单据流转为「${to}」？审批意见将写入审计日志与时间轴。`,
      editable: true,
      placeholderText: '请输入审批意见（驳回必填）',
      success: async (r) => {
        if (!r.confirm) return
        const current = (this.data.detail && this.data.detail.status) || ''
        // 仅审批环节（待审核 / 待审批）退回整改或驳回时必填意见；待分配 → 待整改属于正常指派流转
        const isReject = ['待审核', '待审批'].includes(current)
          && (to.includes('整改') || to.includes('不通过') || to.includes('驳回') || to.includes('终止'))
        if (isReject && !r.content) {
          return wx.showToast({ title: '驳回必须填写意见', icon: 'none' })
        }
        try {
          await api.transition(this.data.recordId, { toStatus: to, comment: r.content || ('已流转至「' + to + '」') })
          wx.showToast({ title: `已流转至「${to}」`, icon: 'success' })
          this.load()
        } catch (err: any) {
          wx.showModal({ title: '审批未通过', content: err?.message || '请检查权限或四眼原则限制', showCancel: false })
        }
      }
    })
  }
})
