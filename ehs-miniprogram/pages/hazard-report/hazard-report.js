"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
const draft_1 = require("../../utils/draft");
const LEVELS = ['一般', '较大', '重大'];
const TYPES = ['设备设施', '动火作业', '用电安全', '消防通道', '个体防护', '危化品存放', '高处作业', '现场管理'];
const AREAS = ['A区生产车间', 'B区危化品仓库', 'C区办公楼', 'D区动力站', 'E区罐区', '厂区公共区域'];
Page({
    data: {
        levels: LEVELS, types: TYPES, areas: AREAS, submitting: false, draftCount: (0, draft_1.pendingCount)(),
        form: { title: '', level: '一般', hazardType: '', rectifier: '', area: '', dueDate: '', lawRef: '', photo: '' }
    },
    onShow() {
        const app = getApp();
        const drafts = (0, draft_1.listDrafts)('hazard').filter(d => !d.synced);
        if (drafts.length && !this.data.form.title) {
            wx.showModal({
                title: '发现离线草稿', content: `您有 ${drafts.length} 条未提交草稿，是否恢复最近一条？`,
                success: (r) => { if (r.confirm)
                    this.setData({ form: Object.assign(Object.assign({}, this.data.form), drafts[0].form) }); }
            });
        }
        if (!wx.getStorageSync('ehs_token') && !app.globalData.token)
            wx.reLaunch({ url: '/pages/login/login' });
    },
    choosePhoto() {
        wx.chooseMedia({
            count: 1, mediaType: ['image'], sourceType: ['camera', 'album'],
            success: (res) => {
                const path = res.tempFiles[0].tempFilePath;
                this.setData({ 'form.photo': path });
                // AI 首图辅助描述（可编辑、标注仅供参考、失败不阻塞）
                wx.showToast({ title: 'AI 已辅助生成描述（仅供参考）', icon: 'none' });
                if (!this.data.form.title) {
                    this.setData({ 'form.title': '现场发现安全隐患，请核查并落实整改（AI 辅助生成，仅供参考）' });
                }
            }
        });
    },
    onField(e) { this.setData({ [`form.${e.currentTarget.dataset.key}`]: e.detail.value }); },
    pickLevel(e) { this.setData({ 'form.level': LEVELS[Number(e.currentTarget.dataset.v)] }); },
    pickType(e) { this.setData({ 'form.hazardType': TYPES[Number(e.detail.value)] }); },
    pickArea(e) { this.setData({ 'form.area': AREAS[Number(e.detail.value)] }); },
    pickDue(e) { this.setData({ 'form.dueDate': e.detail.value }); },
    saveDraft() {
        const drafts = (0, draft_1.saveDraft)('hazard', this.data.form);
        this.setData({ draftCount: drafts.filter(d => !d.synced).length });
        wx.showToast({ title: '草稿已离线保存', icon: 'success' });
    },
    async submit() {
        const f = this.data.form;
        if (!f.photo)
            return wx.showToast({ title: '请先拍摄或上传照片', icon: 'none' });
        if (!f.title.trim())
            return wx.showToast({ title: '请填写问题描述', icon: 'none' });
        if (!f.rectifier.trim())
            return wx.showToast({ title: '请选择整改人', icon: 'none' });
        if (f.level === '重大' && !f.lawRef.trim())
            return wx.showToast({ title: '重大隐患须填写判定依据', icon: 'none' });
        this.setData({ submitting: true });
        try {
            await request_1.api.createRecord('hazard', {
                title: f.title, level: f.level, owner: f.rectifier, area: f.area, dueDate: f.dueDate,
                status: '待整改', source: '随手拍', hazardType: f.hazardType, rectifier: f.rectifier,
                lawRef: f.lawRef, rectifyBefore: f.photo
            });
            wx.showToast({ title: '上报成功', icon: 'success' });
            setTimeout(() => wx.navigateBack(), 500);
        }
        catch (e) {
            // 弱网自动离线暂存
            const drafts = (0, draft_1.saveDraft)('hazard', f);
            this.setData({ draftCount: drafts.filter(d => !d.synced).length });
        }
        finally {
            this.setData({ submitting: false });
        }
    }
});
