"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.listDrafts = listDrafts;
exports.saveDraft = saveDraft;
exports.removeDraft = removeDraft;
exports.pendingCount = pendingCount;
/**
 * 离线草稿（M-COM-06）：按「人 + 设备」维度最多保存 20 条，断网可保存，恢复网络提示续传
 */
const KEY = 'ehs_offline_drafts';
function deviceId() {
    let id = wx.getStorageSync('ehs_device_id');
    if (!id) {
        id = 'dev-' + Math.random().toString(36).slice(2, 10);
        wx.setStorageSync('ehs_device_id', id);
    }
    return id;
}
function scopeKey() {
    const user = getApp().globalData.user;
    return `${KEY}_${(user === null || user === void 0 ? void 0 : user.id) || 'anon'}_${deviceId()}`;
}
function listDrafts(module) {
    const all = wx.getStorageSync(scopeKey()) || [];
    return module ? all.filter(d => d.module === module) : all;
}
function saveDraft(module, form) {
    const all = listDrafts();
    const draft = {
        id: `d-${Date.now()}`,
        module,
        form,
        createdAt: Date.now(),
        synced: false
    };
    const next = [draft, ...all].slice(0, 20);
    wx.setStorageSync(scopeKey(), next);
    return next;
}
function removeDraft(id) {
    const next = listDrafts().filter(d => d.id !== id);
    wx.setStorageSync(scopeKey(), next);
    return next;
}
function pendingCount() {
    return listDrafts().filter(d => !d.synced).length;
}
