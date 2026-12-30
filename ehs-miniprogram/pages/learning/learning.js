"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
Page({
    data: {
        tabs: ['课程学习', '考试', '线下培训'],
        tab: '课程学习',
        rows: [],
        allRows: [],
        statusFilter: '全部',
        statusTabs: []
    },
    onShow() {
        var _a, _b;
        (_b = (_a = this.getTabBar) === null || _a === void 0 ? void 0 : _a.call(this)) === null || _b === void 0 ? void 0 : _b.setData({ selected: 1 });
        const app = getApp();
        const tab = app.globalData.learningTab;
        app.globalData.learningTab = '';
        if (tab && this.data.tabs.includes(tab) && tab !== this.data.tab) {
            this.setData({ tab }, () => this.load());
        }
        else {
            this.load();
        }
    },
    async load() {
        const map = { '课程学习': 'training-online', '考试': 'exam', '线下培训': 'training-offline' };
        try {
            const res = await request_1.api.records(map[this.data.tab], { size: 100 });
            const allRows = res.rows || [];
            this.setData({ allRows });
            this.applyFilter();
        }
        catch (e) {
            console.warn(e);
        }
    },
    applyFilter() {
        const allRows = this.data.allRows || [];
        const labels = ['全部', '未开始', '进行中', '已结束', '已过期', '已归档'];
        const statusTabs = labels.map(label => ({
            label,
            value: label,
            count: label === '全部'
                ? allRows.length
                : allRows.filter((item) => item.status === label).length
        }));
        const statusFilter = this.data.statusFilter === '待学习' ? '全部' : this.data.statusFilter;
        const rows = statusFilter === '全部'
            ? allRows
            : allRows.filter((item) => item.status === statusFilter);
        this.setData({ statusTabs, rows });
    },
    pick(e) {
        this.setData({ tab: e.currentTarget.dataset.v, statusFilter: '全部' }, () => this.load());
    },
    filterStatus(e) {
        this.setData({ statusFilter: e.currentTarget.dataset.value });
        this.applyFilter();
    },
    open(e) {
        const item = e.currentTarget.dataset.item;
        if (!(item === null || item === void 0 ? void 0 : item.id))
            return wx.showToast({ title: '课程编号缺失', icon: 'none' });
        if (item.status !== '进行中')
            return wx.showToast({ title: '仅「进行中」可学习 / 考试 / 签到', icon: 'none' });
        const tab = this.data.tab;
        const page = tab === '课程学习' ? 'course' : tab === '考试' ? 'exam' : 'offline';
        wx.navigateTo({ url: `/pages/${page}/${page}?id=${item.id}` });
    }
});
