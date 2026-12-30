/**
 * 离线草稿（M-COM-06）：按「人 + 设备」维度最多保存 20 条，断网可保存，恢复网络提示续传
 */
const KEY = 'ehs_offline_drafts'

export interface Draft {
  id: string
  module: string
  form: any
  createdAt: number
  synced: boolean
}

function deviceId(): string {
  let id = wx.getStorageSync('ehs_device_id')
  if (!id) {
    id = 'dev-' + Math.random().toString(36).slice(2, 10)
    wx.setStorageSync('ehs_device_id', id)
  }
  return id
}

function scopeKey(): string {
  const user = getApp<any>().globalData.user
  return `${KEY}_${user?.id || 'anon'}_${deviceId()}`
}

export function listDrafts(module?: string): Draft[] {
  const all: Draft[] = wx.getStorageSync(scopeKey()) || []
  return module ? all.filter(d => d.module === module) : all
}

export function saveDraft(module: string, form: any): Draft[] {
  const all = listDrafts()
  const draft: Draft = {
    id: `d-${Date.now()}`,
    module,
    form,
    createdAt: Date.now(),
    synced: false
  }
  const next = [draft, ...all].slice(0, 20)
  wx.setStorageSync(scopeKey(), next)
  return next
}

export function removeDraft(id: string): Draft[] {
  const next = listDrafts().filter(d => d.id !== id)
  wx.setStorageSync(scopeKey(), next)
  return next
}

export function pendingCount(): number {
  return listDrafts().filter(d => !d.synced).length
}
