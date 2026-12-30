"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
Page({
    data: { all: [], list: [], tab: '待处理', canApprove: false, loading: false },
    onShow() { this.load(); },
    async load() {
        var _a;
        this.setData({ loading: true });
        try {
            const [all, me] = await Promise.all([request_1.api.todos(), request_1.api.info()]);
            const rows = Array.isArray(all) ? all : [];
            this.setData({
                all: rows,
                canApprove: ['admin', 'sub_admin', 'ehs'].includes(((_a = me === null || me === void 0 ? void 0 : me.user) === null || _a === void 0 ? void 0 : _a.roleCode) || (me === null || me === void 0 ? void 0 : me.roleCode) || '')
            });
            this.applyTab(this.data.tab);
        }
        catch (e) {
            console.warn(e);
        }
        finally {
            this.setData({ loading: false });
        }
    },
    applyTab(tab) {
        const list = this.data.all.filter((t) => (tab === '待处理' ? t.status === '待处理' : t.status !== '待处理'));
        this.setData({ tab, list });
    },
    switchTab(e) {
        const tab = e.currentTarget.dataset.tab === '已处理' ? '已处理' : '待处理';
        this.applyTab(tab);
    },
    goApprove(e) {
        const id = Number(e.currentTarget.dataset.id);
        const todo = this.data.list.find((t) => Number(t.id) === id);
        if (!todo)
            return wx.showToast({ title: '待办不存在', icon: 'none' });
        if (!todo.recordId)
            return wx.showToast({ title: '该待办无关联单据', icon: 'none' });
        const module = encodeURIComponent(todo.module || '');
        wx.navigateTo({ url: `/pages/approval/approval?id=${todo.recordId}&module=${module}` });
    }
});
