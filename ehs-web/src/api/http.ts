import axios from 'axios'
import { Message } from '@arco-design/web-vue'

const http = axios.create({ baseURL: '/api', timeout: 30000 })

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('ehs_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  const tenantId = localStorage.getItem('ehs_tenant_id')
  if (tenantId) config.headers['X-Tenant-Id'] = tenantId
  // 成员视角按普通员工角色在后端降权
  if (localStorage.getItem('ehs_member_view') === '1') config.headers['X-View-Mode'] = 'member'
  return config
})

http.interceptors.response.use(
  (res) => {
    const body = res.data
    if (body && body.code && body.code !== 0) {
      Message.error(body.message || '请求失败')
      if (body.code === 401) {
        localStorage.removeItem('ehs_token')
        if (location.hash !== '#/login') location.hash = '#/login'
      }
      return Promise.reject(new Error(body.message))
    }
    return body
  },
  (err) => {
    Message.error(err?.response?.data?.message || err?.message || '网络异常')
    return Promise.reject(err)
  }
)

export default http
