Component({
    data: {
        selected: 0,
        list: [
            { path: '/pages/home/home', text: '工作台', icon: '/assets/tabs/home.png', activeIcon: '/assets/tabs/home-active.png' },
            { path: '/pages/learning/learning', text: '学习', icon: '/assets/tabs/learning.png', activeIcon: '/assets/tabs/learning-active.png' },
            { path: '/pages/messages/messages', text: '消息', icon: '/assets/tabs/message.png', activeIcon: '/assets/tabs/message-active.png' },
            { path: '/pages/mine/mine', text: '我的', icon: '/assets/tabs/mine.png', activeIcon: '/assets/tabs/mine-active.png' }
        ]
    },
    methods: {
        switchTab(e) {
            const path = e.currentTarget.dataset.path;
            if (!path)
                return;
            wx.switchTab({ url: path });
        },
        report() {
            wx.navigateTo({ url: '/pages/hazard-report/hazard-report' });
        }
    }
});
