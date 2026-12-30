"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
function normalizeMessage(raw) {
    var _a, _b, _c;
    const type = String((raw === null || raw === void 0 ? void 0 : raw.typeName) || (raw === null || raw === void 0 ? void 0 : raw.type) || (raw === null || raw === void 0 ? void 0 : raw.category) || '系统通知');
    const readValue = (_b = (_a = raw === null || raw === void 0 ? void 0 : raw.read) !== null && _a !== void 0 ? _a : raw === null || raw === void 0 ? void 0 : raw.readFlag) !== null && _b !== void 0 ? _b : raw === null || raw === void 0 ? void 0 : raw.isRead;
    const read = readValue === true || readValue === 1 || readValue === '1' || readValue === '已读';
    const typeTagMap = {
        通知: 'tag-blue',
        公告: 'tag-blue',
        待办: 'tag-orange',
        隐患: 'tag-red',
        预警: 'tag-red',
        培训: 'tag-green',
        系统通知: 'tag-gray'
    };
    return {
        id: (_c = raw === null || raw === void 0 ? void 0 : raw.id) !== null && _c !== void 0 ? _c : raw === null || raw === void 0 ? void 0 : raw.messageId,
        title: String((raw === null || raw === void 0 ? void 0 : raw.title) || '站内消息'),
        content: String((raw === null || raw === void 0 ? void 0 : raw.content) || (raw === null || raw === void 0 ? void 0 : raw.summary) || '暂无消息内容'),
        type,
        time: String((raw === null || raw === void 0 ? void 0 : raw.createTime) || (raw === null || raw === void 0 ? void 0 : raw.createdTime) || (raw === null || raw === void 0 ? void 0 : raw.sentAt) || (raw === null || raw === void 0 ? void 0 : raw.time) || ''),
        channel: String((raw === null || raw === void 0 ? void 0 : raw.channel) || '站内'),
        read,
        typeTagClass: typeTagMap[type] || 'tag-gray'
    };
}
Page({
    data: {
        messages: [],
        unreadCount: 0,
        loading: true,
        marking: false,
        loadError: '',
        detailVisible: false,
        detail: null
    },
    onShow() {
        var _a, _b;
        (_b = (_a = this.getTabBar) === null || _a === void 0 ? void 0 : _a.call(this)) === null || _b === void 0 ? void 0 : _b.setData({ selected: 2 });
        this.loadMessages();
    },
    async loadMessages() {
        this.setData({ loading: true, loadError: '' });
        try {
            const res = await request_1.api.messages();
            const source = Array.isArray(res) ? res : ((res === null || res === void 0 ? void 0 : res.rows) || (res === null || res === void 0 ? void 0 : res.list) || (res === null || res === void 0 ? void 0 : res.records) || []);
            const messages = (Array.isArray(source) ? source : []).map(normalizeMessage);
            this.setData({
                messages,
                unreadCount: messages.filter((item) => !item.read).length
            });
        }
        catch (error) {
            console.warn('加载站内消息失败', error);
            this.setData({ loadError: '消息加载失败，请检查网络后重试' });
        }
        finally {
            this.setData({ loading: false });
        }
    },
    noop() { },
    openDetail(e) {
        const item = this.data.messages.find((message) => String(message.id) === String(e.currentTarget.dataset.id));
        if (!item)
            return;
        this.setData({ detail: item, detailVisible: true });
        if (!item.read)
            this.markItemRead(item);
    },
    closeDetail() {
        this.setData({ detailVisible: false });
    },
    async markItemRead(item) {
        const id = Number(item.id);
        if (!Number.isFinite(id) || id <= 0)
            return;
        try {
            await request_1.api.readMessages([id]);
            const messages = this.data.messages.map((message) => String(message.id) === String(item.id) ? Object.assign(Object.assign({}, message), { read: true }) : message);
            const detail = this.data.detail && String(this.data.detail.id) === String(item.id)
                ? Object.assign(Object.assign({}, this.data.detail), { read: true }) : this.data.detail;
            this.setData({
                messages,
                detail,
                unreadCount: messages.filter((message) => !message.read).length
            });
        }
        catch (error) {
            console.warn('标记消息已读失败', error);
        }
    },
    async markAllRead() {
        if (this.data.marking || this.data.loading || this.data.unreadCount === 0)
            return;
        const ids = this.data.messages
            .filter((item) => !item.read)
            .map((item) => Number(item.id))
            .filter((id) => Number.isFinite(id) && id > 0);
        if (!ids.length)
            return wx.showToast({ title: '没有可标记的消息', icon: 'none' });
        this.setData({ marking: true });
        try {
            await request_1.api.readMessages(ids);
            wx.showToast({ title: '全部消息已读', icon: 'none' });
            await this.loadMessages();
        }
        catch (error) {
            console.warn('全部标记已读失败', error);
        }
        finally {
            this.setData({ marking: false });
        }
    }
});
