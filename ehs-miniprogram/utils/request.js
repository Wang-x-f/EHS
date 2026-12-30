"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.api = void 0;
exports.request = request;
const app = getApp();
/** 统一请求封装：携带 JWT 与租户上下文，401 跳登录，失败降级提示 */
function request(opts) {
    return new Promise((resolve, reject) => {
        const token = app.globalData.token || wx.getStorageSync('ehs_token');
        const header = { 'content-type': 'application/json' };
        if (token)
            header.Authorization = `Bearer ${token}`;
        if (app.globalData.tenantId)
            header['X-Tenant-Id'] = String(app.globalData.tenantId);
        wx.request({
            url: `${app.globalData.baseUrl}${opts.url}`,
            method: opts.method || 'GET',
            data: opts.data,
            header,
            success(res) {
                const body = res.data;
                if (body && body.code === 0)
                    return resolve(body.data);
                if ((body === null || body === void 0 ? void 0 : body.code) === 401) {
                    wx.removeStorageSync('ehs_token');
                    wx.reLaunch({ url: '/pages/login/login' });
                }
                wx.showToast({ title: (body === null || body === void 0 ? void 0 : body.message) || '请求失败', icon: 'none' });
                reject(new Error((body === null || body === void 0 ? void 0 : body.message) || '请求失败'));
            },
            fail(err) {
                wx.showToast({ title: '网络异常，已保存离线草稿', icon: 'none' });
                reject(err);
            }
        });
    });
}
exports.api = {
    login: (data) => request({ url: '/auth/login', method: 'POST', data, skipAuth: true }),
    miniprogramLogin: (data) => request({ url: '/miniprogram/login', method: 'POST', data, skipAuth: true }),
    info: () => request({ url: '/auth/info' }),
    qrcode: () => request({ url: '/auth/qrcode', method: 'POST', data: {} }),
    switchTenant: (tenantId) => request({ url: '/auth/switch-tenant', method: 'POST', data: { tenantId } }),
    logout: () => request({ url: '/auth/logout', method: 'POST', data: {} }),
    changePassword: (data) => request({ url: '/auth/password', method: 'POST', data }),
    dashboard: (params = {}) => request({ url: '/dashboard/overview', data: params }),
    records: (module, params = {}) => request({ url: '/records', data: Object.assign({ module, page: 1, size: 20 }, params) }),
    recordDetail: (id) => request({ url: `/records/${id}` }),
    createRecord: (module, data) => request({ url: `/records?module=${module}`, method: 'POST', data }),
    updateRecord: (id, data) => request({ url: `/records/${id}`, method: 'PUT', data }),
    deleteRecord: (id) => request({ url: `/records/${id}`, method: 'DELETE' }),
    batchRecords: (data) => request({ url: '/records/batch', method: 'POST', data }),
    transition: (id, data) => request({ url: `/records/${id}/transition`, method: 'POST', data }),
    rectifyRecord: (id, data) => request({ url: `/records/${id}/rectify`, method: 'POST', data }),
    todos: () => request({ url: '/todos' }),
    handleTodo: (id) => request({ url: `/todos/${id}/handle`, method: 'POST', data: {} }),
    modules: () => request({ url: '/meta/modules' }),
    moduleMeta: (code) => request({ url: `/meta/module/${code}` }),
    orgTree: () => request({ url: '/org/tree' }),
    users: () => request({ url: '/users' }),
    roles: () => request({ url: '/roles' }),
    messages: () => request({ url: '/messages' }),
    readMessages: (ids) => request({ url: '/messages/read', method: 'POST', data: ids }),
    schedules: () => request({ url: '/schedules' }),
    addSchedule: (data) => request({ url: '/schedules', method: 'POST', data }),
    updateSchedule: (id, data) => request({ url: `/schedules/${id}`, method: 'PUT', data }),
    deleteSchedule: (id) => request({ url: `/schedules/${id}`, method: 'DELETE' })
};
