App({
    globalData: {
        baseUrl: 'http://192.168.0.113:8080/api',
        token: '',
        tenantId: 1,
        currentTenantId: 1,
        user: null,
        tenants: [],
        companyName: 'EHS平台',
        memberView: false,
        learningTab: '',
        unreadMessages: 0
    },
    onLaunch() {
        const token = wx.getStorageSync('ehs_token');
        if (token)
            this.globalData.token = token;
        const tenantId = wx.getStorageSync('ehs_tenant_id');
        if (tenantId) {
            this.globalData.tenantId = Number(tenantId);
            this.globalData.currentTenantId = Number(tenantId);
        }
        const memberView = wx.getStorageSync('ehs_member_view');
        if (memberView !== '')
            this.globalData.memberView = Boolean(memberView);
    }
});
