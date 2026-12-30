const app = getApp<any>()

export interface RequestOptions {
  url: string
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  data?: any
  skipAuth?: boolean
}

/** 统一请求封装：携带 JWT 与租户上下文，401 跳登录，失败降级提示 */
export function request<T = any>(opts: RequestOptions): Promise<T> {
  return new Promise((resolve, reject) => {
    const token = app.globalData.token || wx.getStorageSync('ehs_token')
    const header: any = { 'content-type': 'application/json' }
    if (token) header.Authorization = `Bearer ${token}`
    if (app.globalData.tenantId) header['X-Tenant-Id'] = String(app.globalData.tenantId)

    wx.request({
      url: `${app.globalData.baseUrl}${opts.url}`,
      method: opts.method || 'GET',
      data: opts.data,
      header,
      success(res: any) {
        const body = res.data
        if (body && body.code === 0) return resolve(body.data)
        if (body?.code === 401) {
          wx.removeStorageSync('ehs_token')
          wx.reLaunch({ url: '/pages/login/login' })
        }
        wx.showToast({ title: body?.message || '请求失败', icon: 'none' })
        reject(new Error(body?.message || '请求失败'))
      },
      fail(err: any) {
        wx.showToast({ title: '网络异常，已保存离线草稿', icon: 'none' })
        reject(err)
      }
    })
  })
}

export const api = {
  login: (data: any) => request({ url: '/auth/login', method: 'POST', data, skipAuth: true }),
  miniprogramLogin: (data: any) => request({ url: '/miniprogram/login', method: 'POST', data, skipAuth: true }),
  info: () => request({ url: '/auth/info' }),
  qrcode: () => request({ url: '/auth/qrcode', method: 'POST', data: {} }),
  switchTenant: (tenantId: number) => request({ url: '/auth/switch-tenant', method: 'POST', data: { tenantId } }),
  logout: () => request({ url: '/auth/logout', method: 'POST', data: {} }),
  changePassword: (data: { oldPassword: string; newPassword: string }) => request({ url: '/auth/password', method: 'POST', data }),
  dashboard: (params: any = {}) => request({ url: '/dashboard/overview', data: params }),
  records: (module: string, params: any = {}) =>
    request({ url: '/records', data: { module, page: 1, size: 20, ...params } }),
  recordDetail: (id: number) => request({ url: `/records/${id}` }),
  createRecord: (module: string, data: any) =>
    request({ url: `/records?module=${module}`, method: 'POST', data }),
  updateRecord: (id: number, data: any) =>
    request({ url: `/records/${id}`, method: 'PUT', data }),
  deleteRecord: (id: number) => request({ url: `/records/${id}`, method: 'DELETE' }),
  batchRecords: (data: any) => request({ url: '/records/batch', method: 'POST', data }),
  transition: (id: number, data: any) => request({ url: `/records/${id}/transition`, method: 'POST', data }),
  rectifyRecord: (id: number, data: any) => request({ url: `/records/${id}/rectify`, method: 'POST', data }),
  todos: () => request({ url: '/todos' }),
  handleTodo: (id: number) => request({ url: `/todos/${id}/handle`, method: 'POST', data: {} }),
  modules: () => request({ url: '/meta/modules' }),
  moduleMeta: (code: string) => request({ url: `/meta/module/${code}` }),
  orgTree: () => request({ url: '/org/tree' }),
  users: () => request({ url: '/users' }),
  roles: () => request({ url: '/roles' }),
  messages: () => request({ url: '/messages' }),
  readMessages: (ids: number[]) => request({ url: '/messages/read', method: 'POST', data: ids }),
  schedules: () => request({ url: '/schedules' }),
  addSchedule: (data: any) => request({ url: '/schedules', method: 'POST', data }),
  updateSchedule: (id: number, data: any) => request({ url: `/schedules/${id}`, method: 'PUT', data }),
  deleteSchedule: (id: number) => request({ url: `/schedules/${id}`, method: 'DELETE' })
}
