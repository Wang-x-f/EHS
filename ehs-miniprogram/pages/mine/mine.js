"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
Page({
    data: {
        user: {},
        isApprover: false,
        companyName: 'EHS平台',
        expireDate: '',
        tenants: [],
        archive: [],
        menus: [],
        showPwd: false,
        oldPwd: '',
        newPwd: '',
        confirmPwd: '',
        pwdError: '',
        pwdSaving: false
    },
    onShow() {
        var _a, _b;
        (_b = (_a = this.getTabBar) === null || _a === void 0 ? void 0 : _a.call(this)) === null || _b === void 0 ? void 0 : _b.setData({ selected: 3 });
        this.load();
    },
    async load() {
        const app = getApp();
        try {
            const info = await request_1.api.info();
            const user = info.user || info;
            const tenants = info.tenants || [];
            const currentTenantId = info.currentTenantId || user.tenantId || app.globalData.tenantId;
            const currentTenant = tenants.find((t) => Number(t.id) === Number(currentTenantId)) || {};
            const companyName = currentTenant.shortName || currentTenant.name || app.globalData.companyName;
            const isApprover = ['admin', 'sub_admin', 'ehs'].includes(user.roleCode);
            app.globalData.user = user;
            app.globalData.tenants = tenants;
            app.globalData.currentTenantId = currentTenantId;
            app.globalData.companyName = companyName;
            this.setData({
                user,
                isApprover,
                tenants,
                companyName,
                expireDate: currentTenant.expireDate || '',
                archive: [
                    { label: '培训学时', value: `${user.studyHours || 32}h`, icon: '学', color: '#165DFF' },
                    { label: '有效证书', value: `${user.certCount || 3} 张`, icon: '证', color: '#00B42A' },
                    { label: '职业健康', value: '合格', icon: '健', color: '#14C9C9' },
                    { label: '安全积分', value: `${user.points || 120}`, icon: '分', color: '#FF7D00' },
                    { label: '作业资格', value: '具备', icon: '票', color: '#722ED1' },
                    { label: '风险等级', value: user.riskLevel || '低风险', icon: '险', color: '#F53F3F' }
                ],
                menus: this.buildMenus(isApprover)
            });
        }
        catch (e) {
            console.warn(e);
        }
    },
    buildMenus(isApprover) {
        const menus = [
            { name: '培训与考试', desc: '课程、考试、线下培训', icon: '学', route: '/pages/learning/learning', tab: true },
            { name: '我的证书', desc: '证书有效期与年审提醒', icon: '证', route: '/pages/module-list/module-list?module=certificate' },
            { name: '用品申领', desc: '申领、签名与核销', icon: '用', route: '/pages/module-list/module-list?module=supplies' },
            { name: '责任书签署', desc: '安全生产责任书', icon: '签', route: '/pages/module-list/module-list?module=responsibility' },
            { name: 'AI 安全助手', desc: '法规问答与安全建议', icon: 'AI', route: '/pages/ai/ai' }
        ];
        // 组织管理 / 企业设置类入口仅管理员与审批角色可见，员工端不下发越权入口
        if (isApprover) {
            menus.push({ name: '邀请成员', desc: '邀请同事加入企业', icon: '邀', route: '/pages/module-list/module-list?module=org-invite' }, { name: '企业设置', desc: '管理员、分组与成员', icon: '设', route: '/pages/module-list/module-list?module=org-group' });
        }
        menus.push({ name: '修改密码', desc: '定期更换登录密码', icon: '密', action: 'password' }, { name: '联系客服', desc: 'EHS 平台服务支持', icon: '客', action: 'service' });
        return menus;
    },
    go(e) {
        const item = e.currentTarget.dataset.item;
        if ((item === null || item === void 0 ? void 0 : item.action) === 'password')
            return this.setData({ showPwd: true, oldPwd: '', newPwd: '', confirmPwd: '', pwdError: '' });
        if ((item === null || item === void 0 ? void 0 : item.action) === 'service') {
            return wx.showModal({ title: '联系客服', content: '服务热线：400-888-2026\n工作日 09:00-18:00', showCancel: false });
        }
        if (!(item === null || item === void 0 ? void 0 : item.route))
            return;
        if (item.tab)
            return wx.switchTab({ url: item.route });
        wx.navigateTo({ url: item.route });
    },
    closePwd() { this.setData({ showPwd: false, pwdError: '' }); },
    onOldPwd(e) { this.setData({ oldPwd: e.detail.value, pwdError: '' }); },
    onNewPwd(e) { this.setData({ newPwd: e.detail.value, pwdError: '' }); },
    onConfirmPwd(e) { this.setData({ confirmPwd: e.detail.value, pwdError: '' }); },
    async savePwd() {
        if (this.data.pwdSaving)
            return;
        const { oldPwd, newPwd, confirmPwd } = this.data;
        if (!oldPwd)
            return this.setData({ pwdError: '请输入原密码' });
        if (!newPwd || newPwd.length < 6)
            return this.setData({ pwdError: '新密码至少 6 位' });
        if (newPwd !== confirmPwd)
            return this.setData({ pwdError: '两次输入的新密码不一致' });
        this.setData({ pwdSaving: true, pwdError: '' });
        try {
            await request_1.api.changePassword({ oldPassword: oldPwd, newPassword: newPwd });
            wx.showToast({ title: '密码已修改', icon: 'success' });
            this.setData({ showPwd: false, oldPwd: '', newPwd: '', confirmPwd: '' });
        }
        catch (error) {
            this.setData({ pwdError: (error === null || error === void 0 ? void 0 : error.message) || '修改失败，请稍后重试' });
        }
        finally {
            this.setData({ pwdSaving: false });
        }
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
                    this.load();
                }
                catch (e) {
                    wx.hideLoading();
                    console.warn(e);
                }
            }
        });
    },
    switchView() {
        const app = getApp();
        const user = app.globalData.user || {};
        if (!['admin', 'sub_admin', 'ehs'].includes(user.roleCode)) {
            return wx.showToast({ title: '当前账号为员工视角', icon: 'none' });
        }
        app.globalData.memberView = !app.globalData.memberView;
        wx.setStorageSync('ehs_member_view', app.globalData.memberView);
        wx.showToast({ title: app.globalData.memberView ? '已切换员工视角' : '已切换管理员视角', icon: 'success' });
        setTimeout(() => wx.switchTab({ url: '/pages/home/home' }), 350);
    },
    noop() { },
    logout() {
        wx.showModal({
            title: '退出登录',
            content: '确定要退出当前账号吗？',
            confirmColor: '#F53F3F',
            success: (res) => {
                if (!res.confirm)
                    return;
                wx.removeStorageSync('ehs_token');
                wx.removeStorageSync('ehs_tenant_id');
                const app = getApp();
                app.globalData.token = '';
                app.globalData.user = null;
                app.globalData.memberView = false;
                wx.reLaunch({ url: '/pages/login/login' });
            }
        });
    }
});
