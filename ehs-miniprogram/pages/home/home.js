"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
const ADMIN_APPS = [
    { code: 'hazard', name: '隐患中心', icon: '隐', bg: '#F53F3F', route: '/pages/hazard-list/hazard-list' },
    { code: 'permit', name: '作业票', icon: '票', bg: '#165DFF', route: '/pages/module-list/module-list?module=permit' },
    { code: 'equipment', name: '设备管理', icon: '设', bg: '#00B42A', route: '/pages/module-list/module-list?module=equipment' },
    { code: 'training', name: '培训管理', icon: '学', bg: '#FF7D00', route: '/pages/module-list/module-list?module=training-online' },
    { code: 'exam', name: '考试管理', icon: '考', bg: '#14C9C9', route: '/pages/module-list/module-list?module=exam' },
    { code: 'certificate', name: '证书管理', icon: '证', bg: '#EB0AA4', route: '/pages/module-list/module-list?module=certificate' },
    { code: 'visitor', name: '访客管理', icon: '访', bg: '#722ED1', route: '/pages/module-list/module-list?module=visitor' },
    { code: 'more', name: '更多应用', icon: '⋮', bg: '#86909C', action: 'more' }
];
const MORE_APPS = [
    { code: 'check-plan', name: '检查计划', icon: '检', bg: '#00B42A', route: '/pages/module-list/module-list?module=check-plan' },
    { code: 'contractor', name: '承包商', icon: '承', bg: '#0E1A2E', route: '/pages/module-list/module-list?module=contractor' },
    { code: 'supplies', name: '用品管理', icon: '用', bg: '#165DFF', route: '/pages/module-list/module-list?module=supplies' },
    { code: 'responsibility', name: '责任书', icon: '签', bg: '#00B42A', route: '/pages/module-list/module-list?module=responsibility' },
    { code: 'equipment-record', name: '设备工单', icon: '工', bg: '#FF7D00', route: '/pages/module-list/module-list?module=equipment-record&recordType=工单' },
    { code: 'org-invite', name: '邀请成员', icon: '邀', bg: '#722ED1', route: '/pages/module-list/module-list?module=org-invite' },
    { code: 'org-admin', name: '管理员', icon: '管', bg: '#165DFF', route: '/pages/module-list/module-list?module=org-admin' },
    { code: 'org-group', name: '分组设置', icon: '组', bg: '#14C9C9', route: '/pages/module-list/module-list?module=org-group' },
    { code: 'org-member', name: '成员设置', icon: '员', bg: '#00B42A', route: '/pages/module-list/module-list?module=org-member' },
    { code: 'points', name: '积分管理', icon: '分', bg: '#FFC72C', route: '/pages/module-list/module-list?module=points' },
    { code: 'law-library', name: '法规库', icon: '法', bg: '#86909C', route: '/pages/module-list/module-list?module=law-library' },
    { code: 'ai', name: 'AI 助手', icon: 'AI', bg: '#165DFF', route: '/pages/ai/ai' }
];
const MEMBER_APPS = [
    { code: 'report', name: '隐患上报', icon: '隐', bg: '#F53F3F', route: '/pages/hazard-report/hazard-report' },
    { code: 'permit', name: '作业票', icon: '票', bg: '#165DFF', route: '/pages/module-list/module-list?module=permit' },
    { code: 'todo', name: '我的待办', icon: '办', bg: '#FF7D00', route: '/pages/todo/todo' },
    { code: 'training', name: '培训学习', icon: '学', bg: '#00B42A', route: '/pages/learning/learning', tab: '课程学习' },
    { code: 'exam', name: '在线考试', icon: '考', bg: '#14C9C9', route: '/pages/learning/learning', tab: '考试' },
    { code: 'certificate', name: '我的证书', icon: '证', bg: '#EB0AA4', route: '/pages/module-list/module-list?module=certificate' },
    { code: 'visitor', name: '访客预约', icon: '访', bg: '#722ED1', route: '/pages/module-list/module-list?module=visitor' },
    { code: 'supplies', name: '用品领用', icon: '用', bg: '#165DFF', route: '/pages/module-list/module-list?module=supplies' },
    { code: 'equipment', name: '设备点检', icon: '设', bg: '#00B42A', route: '/pages/module-list/module-list?module=equipment' },
    { code: 'check-plan', name: '检查计划', icon: '检', bg: '#FF7D00', route: '/pages/module-list/module-list?module=check-plan' },
    { code: 'responsibility', name: '责任书', icon: '签', bg: '#14C9C9', route: '/pages/module-list/module-list?module=responsibility' },
    { code: 'points', name: '积分排行', icon: '分', bg: '#FFC72C', route: '/pages/module-list/module-list?module=points' },
    { code: 'law', name: '法规查询', icon: '法', bg: '#86909C', route: '/pages/module-list/module-list?module=law-library' },
    { code: 'ai', name: 'AI 助手', icon: 'AI', bg: '#165DFF', route: '/pages/ai/ai' }
];
const TAB_PAGES = ['/pages/home/home', '/pages/learning/learning', '/pages/messages/messages', '/pages/mine/mine'];
Page({
    data: {
        viewMode: 'admin',
        isApprover: false,
        user: {},
        companyName: 'EHS平台',
        tenants: [],
        adminApps: ADMIN_APPS,
        moreApps: MORE_APPS,
        quickApps: MORE_APPS.slice(0, 4),
        memberApps: MEMBER_APPS,
        stats: [],
        schedules: [],
        unread: 0,
        keyword: '',
        showMore: false,
        loading: false
    },
    onShow() {
        var _a, _b;
        const app = getApp();
        if (!app.globalData.token)
            return wx.reLaunch({ url: '/pages/login/login' });
        (_b = (_a = this.getTabBar) === null || _a === void 0 ? void 0 : _a.call(this)) === null || _b === void 0 ? void 0 : _b.setData({ selected: 0 });
        this.initView();
        this.refresh();
    },
    onPullDownRefresh() {
        this.refresh().finally(() => wx.stopPullDownRefresh());
    },
    initView() {
        const app = getApp();
        const user = app.globalData.user || {};
        const isAdmin = ['admin', 'sub_admin', 'ehs'].includes(user.roleCode);
        const viewMode = !isAdmin ? 'member' : (app.globalData.memberView ? 'member' : 'admin');
        this.setData({ user, isApprover: isAdmin, companyName: app.globalData.companyName || 'EHS平台', tenants: app.globalData.tenants || [], viewMode });
    },
    async refresh() {
        var _a, _b;
        this.setData({ loading: true });
        try {
            const [info, dashboard, todoList] = await Promise.all([
                request_1.api.info(), request_1.api.dashboard(), request_1.api.todos().catch(() => [])
            ]);
            const app = getApp();
            const user = info.user || info;
            const tenants = info.tenants || [];
            const currentTenantId = info.currentTenantId || user.tenantId || app.globalData.tenantId;
            const companyName = ((_a = tenants.find((t) => Number(t.id) === Number(currentTenantId))) === null || _a === void 0 ? void 0 : _a.shortName)
                || ((_b = tenants.find((t) => Number(t.id) === Number(currentTenantId))) === null || _b === void 0 ? void 0 : _b.name)
                || app.globalData.companyName;
            app.globalData.user = user;
            app.globalData.tenants = tenants;
            app.globalData.currentTenantId = currentTenantId;
            app.globalData.companyName = companyName;
            const todoCards = dashboard.todoCards || [];
            const countOf = (code) => { var _a; return ((_a = todoCards.find((x) => x.module === code)) === null || _a === void 0 ? void 0 : _a.count) || 0; };
            const certBuckets = dashboard.certBuckets || {};
            const certWarning = Object.entries(certBuckets).reduce((sum, [key, value]) => {
                return sum + (/预警|失效|expire|warning/i.test(key) ? Number(value || 0) : 0);
            }, 0);
            this.setData(Object.assign({ user,
                tenants,
                companyName, unread: dashboard.unreadMessages || 0, stats: [
                    { label: '待办事项', value: todoCards.reduce((s, x) => s + Number(x.count || 0), 0), color: '#165DFF', icon: '办' },
                    { label: '隐患治理', value: countOf('hazard'), color: '#F53F3F', icon: '隐' },
                    { label: '进行中作业票', value: dashboard.permitActive || 0, color: '#FF7D00', icon: '票' },
                    { label: '证书预警', value: certWarning, color: '#EB0AA4', icon: '证' }
                ], schedules: dashboard.schedules || [] }, this.withPendingCounts(Array.isArray(todoList) ? todoList : [])));
            this.initView();
        }
        catch (e) {
            console.warn(e);
        }
        finally {
            this.setData({ loading: false });
        }
    },
    withPendingCounts(todos) {
        const pendingByModule = {};
        todos.filter((t) => t.status === '待处理').forEach((t) => {
            const key = String(t.module || '');
            pendingByModule[key] = (pendingByModule[key] || 0) + 1;
        });
        const countFor = (app) => {
            if (app.code === 'training')
                return pendingByModule['training-online'] || pendingByModule['training-offline'] || pendingByModule['training-plan'] || 0;
            if (app.code === 'exam')
                return pendingByModule['exam'] || pendingByModule['exam-plan'] || 0;
            return pendingByModule[app.code] || 0;
        };
        return {
            memberApps: MEMBER_APPS.map((a) => (Object.assign(Object.assign({}, a), { pending: countFor(a) }))),
            adminApps: ADMIN_APPS.map((a) => (Object.assign(Object.assign({}, a), { pending: countFor(a) })))
        };
    },
    switchView() {
        const app = getApp();
        const user = app.globalData.user || {};
        if (!['admin', 'sub_admin', 'ehs'].includes(user.roleCode)) {
            return wx.showToast({ title: '当前账号为员工视角', icon: 'none' });
        }
        app.globalData.memberView = !app.globalData.memberView;
        wx.setStorageSync('ehs_member_view', app.globalData.memberView);
        this.setData({ viewMode: app.globalData.memberView ? 'member' : 'admin' });
    },
    switchCompany() {
        const tenants = this.data.tenants || [];
        if (!tenants.length)
            return wx.showToast({ title: '暂无其他企业', icon: 'none' });
        wx.showActionSheet({
            itemList: tenants.map((t) => t.shortName || t.name),
            success: async (res) => {
                const tenant = tenants[res.tapIndex];
                try {
                    wx.showLoading({ title: '切换中', mask: true });
                    const data = await request_1.api.switchTenant(Number(tenant.id));
                    const app = getApp();
                    app.globalData.token = data.token || app.globalData.token;
                    app.globalData.tenantId = Number(tenant.id);
                    app.globalData.currentTenantId = Number(tenant.id);
                    app.globalData.companyName = tenant.shortName || tenant.name;
                    wx.setStorageSync('ehs_token', app.globalData.token);
                    wx.setStorageSync('ehs_tenant_id', app.globalData.tenantId);
                    wx.hideLoading();
                    wx.showToast({ title: '已切换企业', icon: 'success' });
                    this.refresh();
                }
                catch (e) {
                    wx.hideLoading();
                    console.warn(e);
                }
            }
        });
    },
    openApp(e) {
        const item = e.currentTarget.dataset.item;
        if (!item)
            return;
        if (item.action === 'more')
            return this.setData({ showMore: true });
        const url = String(item.route || '');
        if (!url)
            return;
        const path = url.split('?')[0];
        if (item.tab)
            getApp().globalData.learningTab = item.tab;
        if (TAB_PAGES.includes(path))
            return wx.switchTab({ url: path });
        wx.navigateTo({ url });
    },
    openMore(e) {
        this.setData({ showMore: false });
        this.openApp(e);
    },
    closeMore() { this.setData({ showMore: false }); },
    noop() { },
    goLearning(e) {
        getApp().globalData.learningTab = e.currentTarget.dataset.tab || '课程学习';
        wx.switchTab({ url: '/pages/learning/learning' });
    },
    goMessages() { wx.switchTab({ url: '/pages/messages/messages' }); },
    goTodo() { wx.navigateTo({ url: '/pages/todo/todo' }); },
    onKeyword(e) { this.setData({ keyword: e.detail.value }); },
    search() {
        const keyword = this.data.keyword.trim();
        if (!keyword)
            return wx.showToast({ title: '请输入要查询的功能', icon: 'none' });
        const all = [...ADMIN_APPS, ...MORE_APPS, ...MEMBER_APPS];
        const found = all.find((x) => x.name.includes(keyword));
        if (!found)
            return wx.showToast({ title: '未找到相关功能', icon: 'none' });
        this.openApp({ currentTarget: { dataset: { item: found } } });
    }
});
