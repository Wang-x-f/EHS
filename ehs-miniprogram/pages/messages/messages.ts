import { api } from '../../utils/request'

interface MessageItem {
  id: number | string
  title: string
  content: string
  type: string
  time: string
  channel: string
  read: boolean
  typeTagClass: string
}

function normalizeMessage(raw: any): MessageItem {
  const type = String(raw?.typeName || raw?.type || raw?.category || '系统通知')
  const readValue = raw?.read ?? raw?.readFlag ?? raw?.isRead
  const read = readValue === true || readValue === 1 || readValue === '1' || readValue === '已读'
  const typeTagMap: Record<string, string> = {
    通知: 'tag-blue',
    公告: 'tag-blue',
    待办: 'tag-orange',
    隐患: 'tag-red',
    预警: 'tag-red',
    培训: 'tag-green',
    系统通知: 'tag-gray'
  }

  return {
    id: raw?.id ?? raw?.messageId,
    title: String(raw?.title || '站内消息'),
    content: String(raw?.content || raw?.summary || '暂无消息内容'),
    type,
    time: String(raw?.createTime || raw?.createdTime || raw?.sentAt || raw?.time || ''),
    channel: String(raw?.channel || '站内'),
    read,
    typeTagClass: typeTagMap[type] || 'tag-gray'
  }
}

Page({
  data: {
    messages: [] as MessageItem[],
    unreadCount: 0,
    loading: true,
    marking: false,
    loadError: '',
    detailVisible: false,
    detail: null as MessageItem | null
  },

  onShow() {
    this.getTabBar?.()?.setData({ selected: 2 })
    this.loadMessages()
  },

  async loadMessages() {
    this.setData({ loading: true, loadError: '' })
    try {
      const res: any = await api.messages()
      const source = Array.isArray(res) ? res : (res?.rows || res?.list || res?.records || [])
      const messages = (Array.isArray(source) ? source : []).map(normalizeMessage)
      this.setData({
        messages,
        unreadCount: messages.filter((item: MessageItem) => !item.read).length
      })
    } catch (error) {
      console.warn('加载站内消息失败', error)
      this.setData({ loadError: '消息加载失败，请检查网络后重试' })
    } finally {
      this.setData({ loading: false })
    }
  },

  noop() {},

  openDetail(e: any) {
    const item = this.data.messages.find((message: MessageItem) => String(message.id) === String(e.currentTarget.dataset.id))
    if (!item) return
    this.setData({ detail: item, detailVisible: true })
    if (!item.read) this.markItemRead(item)
  },

  closeDetail() {
    this.setData({ detailVisible: false })
  },

  async markItemRead(item: MessageItem) {
    const id = Number(item.id)
    if (!Number.isFinite(id) || id <= 0) return
    try {
      await api.readMessages([id])
      const messages = this.data.messages.map((message: MessageItem) =>
        String(message.id) === String(item.id) ? { ...message, read: true } : message
      )
      const detail = this.data.detail && String(this.data.detail.id) === String(item.id)
        ? { ...this.data.detail, read: true }
        : this.data.detail
      this.setData({
        messages,
        detail,
        unreadCount: messages.filter((message: MessageItem) => !message.read).length
      })
    } catch (error) {
      console.warn('标记消息已读失败', error)
    }
  },

  async markAllRead() {
    if (this.data.marking || this.data.loading || this.data.unreadCount === 0) return
    const ids = this.data.messages
      .filter((item: MessageItem) => !item.read)
      .map((item: MessageItem) => Number(item.id))
      .filter((id: number) => Number.isFinite(id) && id > 0)
    if (!ids.length) return wx.showToast({ title: '没有可标记的消息', icon: 'none' })

    this.setData({ marking: true })
    try {
      await api.readMessages(ids)
      wx.showToast({ title: '全部消息已读', icon: 'none' })
      await this.loadMessages()
    } catch (error) {
      console.warn('全部标记已读失败', error)
    } finally {
      this.setData({ marking: false })
    }
  }
})
