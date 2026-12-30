const PRESET_QUESTIONS = [
    '《安全生产法》对隐患治理有哪些要求？',
    '发现隐患后如何闭环整改？',
    '作业票办理需要哪些步骤？',
    '安全培训考试有什么要求？',
    '证书到期前应该怎么做？'
];
const RULE_ANSWERS = [
    {
        keywords: ['法规', '法律', '安全生产法', '标准', '条款'],
        answer: '法规查询可按“行业 → 作业活动 → 风险类型 → 法规条款”逐步定位。\n建议同时核对现行法律原文、国家标准、属地监管要求及企业制度，并记录法规名称、条款号和适用条件。\n本助手仅提供演示性查询思路，具体以现行法规原文和专业人员意见为准。'
    },
    {
        keywords: ['隐患', '整改', '闭环', '排查'],
        answer: '隐患整改建议形成闭环：排查登记 → 风险研判 → 明确责任人、措施和期限 → 实施整改 → 复查验收 → 销号归档。\n对不能立即消除的风险，应落实临时管控措施；发现重大事故隐患时，应立即停止相关作业并按规定报告，由专业人员评估处置。'
    },
    {
        keywords: ['作业票', '动火', '受限', '高处', '票证', '许可'],
        answer: '作业票办理通常包括：确认作业类别与风险 → 现场核查 → 落实隔离、通风、检测、监护等措施 → 审批签发 → 安全交底和签字 → 作业过程监护 → 完工验收与关闭。\n作业条件、人员或环境发生变化时，应暂停作业并重新评估，严禁无票作业和擅自扩大作业范围。'
    },
    {
        keywords: ['培训', '考试', '学习', '学时'],
        answer: '安全培训应结合岗位风险开展，并保留培训记录、签到和考核结果。\n培训学时、考核合格标准及补训补考要求，以适用法规、行业要求和企业制度为准。\n未经培训考核或考核不合格的人员，不应独立从事相应危险作业。'
    },
    {
        keywords: ['证书', '证照', '到期', '复审', '换证'],
        answer: '建议建立证书台账，设置到期前 60 天、30 天等提醒，并提前核对证书有效期、复审或换证要求。\n证书到期前应安排复审、继续教育或重新取证；未取得有效证书的人员，不得安排其从事依法需要持证的作业。'
    }
];
const FALLBACK_ANSWER = '我可以演示回答法规查询、隐患整改、作业票、培训考试和证书到期等问题。\n请补充行业、作业类型或具体风险，以便进一步梳理。\n本问答由本地规则生成，不替代专业安全判断；涉及具体处置时，请咨询企业安全管理人员或相关主管部门。';
let messageSequence = 0;
let answerTimer = null;
function createMessage(role, text) {
    messageSequence += 1;
    return { id: `msg-${Date.now()}-${messageSequence}`, role, text };
}
function answerQuestion(question) {
    const matched = RULE_ANSWERS.find((rule) => rule.keywords.some((keyword) => question.includes(keyword)));
    return matched ? matched.answer : FALLBACK_ANSWER;
}
Page({
    data: {
        messages: [],
        presets: PRESET_QUESTIONS,
        inputValue: '',
        canSend: false,
        answering: false,
        scrollIntoView: '',
        companyName: 'EHS平台',
        userName: '',
        userAvatar: '我'
    },
    onLoad() {
        var _a;
        const app = getApp();
        const userName = ((_a = app.globalData.user) === null || _a === void 0 ? void 0 : _a.realName) || '';
        this.setData({
            companyName: app.globalData.companyName || 'EHS平台',
            userName,
            userAvatar: userName ? userName[0] : '我'
        });
    },
    onUnload() {
        if (answerTimer)
            clearTimeout(answerTimer);
        answerTimer = null;
    },
    onInput(e) {
        const inputValue = String(e.detail.value || '');
        this.setData({ inputValue, canSend: Boolean(inputValue.trim()) && !this.data.answering });
    },
    onSend(e) {
        var _a;
        const value = (_a = e === null || e === void 0 ? void 0 : e.detail) === null || _a === void 0 ? void 0 : _a.value;
        this.sendQuestion(value === undefined ? this.data.inputValue : String(value || ''));
    },
    onPreset(e) {
        this.sendQuestion(String(e.currentTarget.dataset.question || ''));
    },
    sendQuestion(value) {
        const question = String(value || '').trim();
        if (!question)
            return wx.showToast({ title: '请输入安全问题', icon: 'none' });
        if (this.data.answering)
            return wx.showToast({ title: '正在生成回答，请稍候', icon: 'none' });
        const userMessage = createMessage('user', question.slice(0, 200));
        this.setData({
            messages: [...this.data.messages, userMessage],
            inputValue: '',
            canSend: false,
            answering: true,
            scrollIntoView: `message-${userMessage.id}`
        });
        answerTimer = setTimeout(() => {
            const assistantMessage = createMessage('assistant', answerQuestion(question));
            this.setData({
                messages: [...this.data.messages, assistantMessage],
                canSend: false,
                answering: false,
                scrollIntoView: `message-${assistantMessage.id}`
            });
            answerTimer = null;
        }, 500);
    },
    clearChat() {
        if (this.data.answering)
            return wx.showToast({ title: '回答生成中，请稍候', icon: 'none' });
        if (!this.data.messages.length)
            return wx.showToast({ title: '当前没有对话记录', icon: 'none' });
        wx.showModal({
            title: '清空对话',
            content: '确定清空当前演示对话吗？',
            confirmText: '清空',
            confirmColor: '#F53F3F',
            success: (res) => {
                if (!res.confirm)
                    return;
                this.setData({ messages: [], inputValue: '', canSend: false, scrollIntoView: '' });
            }
        });
    }
});
