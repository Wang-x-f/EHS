"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
Page({
    data: { tabs: ['账号密码', '验证码登录', '微信一键登录'], active: '账号密码',
        username: 'admin', password: '123456', code: '', showPwd: false, loading: false },
    switchTab(e) { this.setData({ active: e.currentTarget.dataset.tab }); },
    onUsername(e) { this.setData({ username: e.detail.value }); },
    onPassword(e) { this.setData({ password: e.detail.value }); },
    onCode(e) { this.setData({ code: e.detail.value }); },
    togglePwd() { this.setData({ showPwd: !this.data.showPwd }); },
    sendCode() { wx.showToast({ title: '验证码已发送（演示环境任意6位）', icon: 'none' }); },
    quickLogin(e) {
        this.setData({ active: '账号密码', username: e.currentTarget.dataset.u, password: '123456' });
        this.doLogin();
    },
    async doLogin() {
        const app = getApp();
        if (!this.data.username.trim())
            return wx.showToast({ title: '请输入账号/手机号', icon: 'none' });
        if (this.data.active === '账号密码' && !this.data.password)
            return wx.showToast({ title: '请输入密码', icon: 'none' });
        if (this.data.active === '验证码登录' && this.data.code.length < 6)
            return wx.showToast({ title: '请输入 6 位验证码', icon: 'none' });
        this.setData({ loading: true });
        try {
            const loginType = this.data.active;
            const res = await request_1.api.login({
                username: this.data.username,
                password: loginType === '账号密码' ? this.data.password : undefined,
                loginType
            });
            app.globalData.token = res.token;
            app.globalData.user = res.user;
            app.globalData.tenantId = res.user.tenantId;
            wx.setStorageSync('ehs_token', res.token);
            wx.setStorageSync('ehs_tenant_id', res.user.tenantId);
            wx.showToast({ title: `欢迎，${res.user.realName}`, icon: 'success' });
            setTimeout(() => wx.reLaunch({ url: '/pages/home/home' }), 400);
        }
        catch (e) {
            console.error(e);
        }
        finally {
            this.setData({ loading: false });
        }
    }
});
