import http from './http'

export const api = {
  login: (data: any) => http.post('/auth/login', data),
  qrcode: () => http.post('/auth/qrcode', {}),
  info: () => http.get('/auth/info'),
  switchTenant: (tenantId: number) => http.post('/auth/switch-tenant', { tenantId }),
  logout: () => http.post('/auth/logout'),

  modules: () => http.get('/meta/modules'),
  menus: (hidden?: string) => http.get('/meta/menus', { params: { hidden } }),
  dicts: () => http.get('/meta/dicts'),

  dashboard: (scope = 'all', unitId?: number) => http.get('/dashboard/overview', { params: { scope, unitId } }),

  records: (module: string, params: any) => http.get('/records', { params: { module, ...params } }),
  recordDetail: (id: number) => http.get(`/records/${id}`),
  createRecord: (module: string, data: any) => http.post(`/records?module=${module}`, data),
  updateRecord: (id: number, data: any) => http.put(`/records/${id}`, data),
  deleteRecord: (id: number) => http.delete(`/records/${id}`),
  batchRecords: (data: any) => http.post('/records/batch', data),
  transition: (id: number, data: any) => http.post(`/records/${id}/transition`, data),
  rectifyRecord: (id: number, data: any) => http.post(`/records/${id}/rectify`, data),
  exportRecords: (data: any) => http.post('/records/export', data),

  orgTree: () => http.get('/org/tree'),
  users: () => http.get('/users'),
  roles: () => http.get('/roles'),
  todos: () => http.get('/todos'),
  handleTodo: (id: number) => http.post(`/todos/${id}/handle`, {}),
  messages: () => http.get('/messages'),
  readMessages: (ids?: number[]) => http.post('/messages/read', ids || []),
  audit: (module?: string) => http.get('/audit', { params: { module } }),
  schedules: () => http.get('/schedules'),
  addSchedule: (data: any) => http.post('/schedules', data),
  updateSchedule: (id: number, data: any) => http.put(`/schedules/${id}`, data),
  deleteSchedule: (id: number) => http.delete(`/schedules/${id}`),
  exportJobs: () => http.get('/export-jobs')
}
