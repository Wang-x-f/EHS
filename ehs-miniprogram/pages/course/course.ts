import { api } from '../../utils/request'

/** 课程学习：本机断点续播 + 每 30 秒上报有效进度到服务端 */
Page({
  data: { detail: null as any, progress: 0, playing: false },
  timer: null as any,
  seconds: 0,
  recordId: 0,

  onLoad(o: any) {
    this.recordId = Number(o.id || 0)
    this.load()
  },
  onUnload() { this.stop() },
  onHide() { this.pause() },

  async load() {
    try {
      const d: any = await api.recordDetail(this.recordId)
      const local = Number(wx.getStorageSync('ehs_course_progress_' + this.recordId) || 0)
      const remote = Number(d.watchProgress || 0)
      this.stop()
      this.setData({ detail: d, progress: Math.max(local, remote) })
      if (d.status !== '进行中') wx.showToast({ title: '仅「进行中」课程可学习', icon: 'none' })
    } catch (e: any) {
      wx.showToast({ title: e?.message || '课程加载失败', icon: 'none' })
    }
  },
  saveProgress(progress: number) {
    wx.setStorageSync('ehs_course_progress_' + this.recordId, progress)
    this.setData({ progress })
  },
  report() {
    api.updateRecord(this.recordId, {
      watchProgress: this.data.progress,
      studyStatus: this.data.progress >= 100 ? '已完成' : '进行中',
      lastStudyAt: new Date().toISOString()
    }).catch((e: any) => console.warn('进度上报失败，已保留本机断点', e))
  },
  startPlay() {
    if (this.data.detail?.status !== '进行中') return wx.showToast({ title: '课程未开始或已结束，不可学习', icon: 'none' })
    if (this.data.progress >= 100) return wx.showToast({ title: '课程已完成', icon: 'none' })
    if (this.timer) return
    this.setData({ playing: true })
    wx.showToast({ title: '开始播放（演示进度模拟）', icon: 'none' })
    this.timer = setInterval(() => {
      this.seconds += 1
      const next = Math.min(100, this.data.progress + 1)
      this.saveProgress(next)
      if (this.seconds % 30 === 0 || next >= 100) this.report()
      if (next >= 100) this.stop()
    }, 1000)
  },
  stop() {
    if (this.timer) { clearInterval(this.timer); this.timer = null }
    this.setData({ playing: false })
  },
  pause() {
    if (!this.timer) return
    this.stop()
    this.report()
    wx.showToast({ title: `已保存断点 ${this.data.progress}%`, icon: 'none' })
  },
  complete() {
    if (this.data.detail?.status !== '进行中') return wx.showToast({ title: '课程未开始或已结束，不可完成', icon: 'none' })
    this.stop()
    this.saveProgress(100)
    this.report()
    wx.showToast({ title: '学习完成，进度已同步', icon: 'success' })
    setTimeout(() => this.load(), 400)
  }
})
