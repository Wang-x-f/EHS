"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
const QUESTIONS = [
    { q: '进入受限空间作业前，必须进行的气体检测项目是？', options: ['氧含量、可燃气体、有毒气体', '仅氧含量', '仅温度', '无需检测'], answer: 0 },
    { q: '隐患整改完成后，应由谁进行审核闭环？', options: ['整改人本人', '非整改人/非申请人的审核人', '任意访客', '无需审核'], answer: 1 },
    { q: '动火作业产生火花时，周边可燃物清理距离通常不小于？', options: ['0.5 米', '1 米', '5 米', '10 米'], answer: 1 },
    { q: '发现重大事故隐患时，现场人员首先应？', options: ['继续作业并记录', '立即停止作业并上报', '自行隐瞒', '等待下班处理'], answer: 1 },
    { q: '安全帽的正确佩戴方式是？', options: ['帽衬不贴头、系紧下颏带', '反戴', '不系带子', '随意扣在头上'], answer: 0 }
];
/** 在线考试：倒计时、答题、自动判分、补考次数限制（最多 3 次） */
Page({
    data: {
        detail: null, questions: QUESTIONS, answers: [], answered: 0,
        clock: '10:00', submitted: false, score: 0, result: '', attempts: 0, locked: false
    },
    timer: null,
    left: 600,
    recordId: 0,
    onLoad(o) {
        this.recordId = Number(o.id || 0);
        this.load();
    },
    onUnload() { this.clear(); },
    clear() { if (this.timer) {
        clearInterval(this.timer);
        this.timer = null;
    } },
    async load() {
        try {
            const d = await request_1.api.recordDetail(this.recordId);
            const attempts = Number(d.attempts || 0);
            const locked = d.status !== '进行中';
            this.clear();
            this.setData({ detail: d, attempts, submitted: false, answers: [], answered: 0, locked });
            if (locked) {
                wx.showToast({ title: '仅「进行中」考试可作答', icon: 'none' });
                return;
            }
            this.left = Math.max(60, Number(d.duration || 10) * 60);
            this.tick();
            this.timer = setInterval(() => this.tick(), 1000);
        }
        catch (e) {
            wx.showToast({ title: (e === null || e === void 0 ? void 0 : e.message) || '考试加载失败', icon: 'none' });
        }
    },
    tick() {
        const m = String(Math.floor(this.left / 60)).padStart(2, '0');
        const s = String(this.left % 60).padStart(2, '0');
        this.setData({ clock: `${m}:${s}` });
        if (this.left <= 0) {
            this.clear();
            this.submit(true);
        }
        this.left -= 1;
    },
    pick(e) {
        if (this.data.locked)
            return wx.showToast({ title: '考试未开始或已结束', icon: 'none' });
        const qi = Number(e.currentTarget.dataset.qi);
        const oi = Number(e.currentTarget.dataset.oi);
        const answers = this.data.answers.slice();
        answers[qi] = oi;
        this.setData({ answers, answered: answers.filter((x) => x !== undefined).length });
    },
    async submit(auto = false) {
        if (this.data.locked || this.data.submitted)
            return;
        this.clear();
        if (!auto && this.data.answered < QUESTIONS.length) {
            return wx.showModal({ title: '尚有未答题', content: '仍有题目未作答，确认交卷吗？', success: (r) => {
                    if (r.confirm)
                        this.saveScore();
                } });
        }
        this.saveScore();
    },
    async saveScore() {
        var _a;
        const correct = QUESTIONS.filter((q, i) => this.data.answers[i] === q.answer).length;
        const score = Math.round(correct / QUESTIONS.length * 100);
        const passScore = Number(((_a = this.data.detail) === null || _a === void 0 ? void 0 : _a.passScore) || 80);
        const result = score >= passScore ? '通过' : '未通过';
        const attempts = this.data.attempts + 1;
        try {
            await request_1.api.updateRecord(this.recordId, {
                examScore: score, examResult: result, attempts,
                examSubmitAt: new Date().toISOString()
            });
            this.setData({ submitted: true, score, result, attempts, answered: QUESTIONS.length });
            wx.showToast({ title: `${score} 分 · ${result}`, icon: score >= passScore ? 'success' : 'none' });
        }
        catch (e) {
            wx.showModal({ title: '成绩提交失败', content: (e === null || e === void 0 ? void 0 : e.message) || '请稍后重试', showCancel: false });
        }
    },
    restart() {
        if (this.data.attempts >= 3)
            return wx.showToast({ title: '补考次数已用完', icon: 'none' });
        this.load();
    },
    goBack() { wx.navigateBack(); }
});
