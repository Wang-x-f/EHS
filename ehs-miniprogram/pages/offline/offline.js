"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
/** 线下培训：报名参训 + 扫码签到，结果写回服务端台账 */
Page({
    data: { detail: null },
    recordId: 0,
    onLoad(o) { this.recordId = Number(o.id || 0); this.load(); },
    async load() {
        try {
            this.setData({ detail: await request_1.api.recordDetail(this.recordId) });
        }
        catch (e) {
            wx.showToast({ title: (e === null || e === void 0 ? void 0 : e.message) || '培训详情加载失败', icon: 'none' });
        }
    },
    async enroll() {
        var _a, _b;
        if (((_a = this.data.detail) === null || _a === void 0 ? void 0 : _a.status) !== '进行中')
            return wx.showToast({ title: '仅「进行中」培训可报名', icon: 'none' });
        if (((_b = this.data.detail) === null || _b === void 0 ? void 0 : _b.enrollStatus) === '已报名')
            return wx.showToast({ title: '已报名，等待开课', icon: 'none' });
        try {
            await request_1.api.updateRecord(this.recordId, { enrollStatus: '已报名', enrollAt: new Date().toISOString() });
            wx.showToast({ title: '报名成功', icon: 'success' });
            this.load();
        }
        catch (e) {
            wx.showToast({ title: (e === null || e === void 0 ? void 0 : e.message) || '报名失败', icon: 'none' });
        }
    },
    signIn() {
        var _a;
        if (((_a = this.data.detail) === null || _a === void 0 ? void 0 : _a.status) !== '进行中')
            return wx.showToast({ title: '仅「进行中」培训可签到', icon: 'none' });
        wx.scanCode({
            onlyFromCamera: false,
            success: async (res) => {
                try {
                    await request_1.api.updateRecord(this.recordId, {
                        signStatus: '已签到', signCode: res.result || 'MANUAL',
                        signAt: new Date().toISOString(), attendance: 1
                    });
                    wx.showToast({ title: '签到成功', icon: 'success' });
                    this.load();
                }
                catch (e) {
                    wx.showToast({ title: (e === null || e === void 0 ? void 0 : e.message) || '签到失败', icon: 'none' });
                }
            },
            fail: () => wx.showToast({ title: '已取消扫码', icon: 'none' })
        });
    }
});
