"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
const request_1 = require("../../utils/request");
const ALL_STATUS = '';
const APPROVER_ROLES = ['admin', 'sub_admin', 'ehs'];
const READONLY_ROLES = ['manager', 'auditor'];
const MANAGER_ONLY_MODULES = ['org-admin', 'org-invite', 'org-group', 'org-member', 'points', 'law-library'];
const WORKER_WRITABLE_MODULES = ['hazard', 'permit', 'supplies', 'equipment', 'equipment-record', 'responsibility', 'visitor', 'check-plan', 'training-online', 'training-offline', 'training-plan', 'exam', 'exam-plan'];
const APPROVAL_DECISIONS = ['审核通过', '已通过', '已关闭', '已完成', '不通过', '无需整改', '已终止', '已取消', '已失效', '已拉黑'];
const FINAL_STATUSES = ['审核通过', '已通过', '已关闭', '已完成', '不通过', '无需整改', '已终止', '已取消', '已失效', '已拉黑', '已归档'];
const MANAGEMENT_TARGETS = ['待分配', '待整改', '待作业', '待签署', '待签名', '待发布', '待关闭', '生效中', '已发布', '正常运行'];
const WORKER_TARGETS = ['待审核', '待验收', '已签名', '已签署', '已签收', '待审批'];
const COLOR_PRESETS = ['#165DFF', '#00B42A', '#FF7D00', '#F53F3F', '#722ED1', '#14C9C9', '#1D2129', '#86909C'];
function currentRole() {
    const app = getApp();
    return text(((app && app.globalData.user) || {}).roleCode);
}
function roleCanApprove() {
    return APPROVER_ROLES.includes(currentRole());
}
const STANDARD_LABELS = {
    code: '编号', title: '名称 / 描述', status: '状态', groupName: '所属分组', owner: '负责人',
    area: '区域', location: '具体位置', dueDate: '截止日期', createTime: '创建时间', updateTime: '更新时间'
};
let searchTimer = null;
let listRequestId = 0;
let detailRequestId = 0;
function text(value) {
    return value === null || value === undefined ? '' : String(value);
}
function decodeQuery(value) {
    const raw = text(value);
    if (!raw)
        return '';
    try {
        return decodeURIComponent(raw);
    }
    catch (_) {
        return raw;
    }
}
function errorMessage(error, fallback) {
    return error && error.message ? String(error.message) : fallback;
}
function displayValue(value) {
    if (value === null || value === undefined || value === '')
        return '—';
    if (typeof value === 'boolean')
        return value ? '是' : '否';
    if (Array.isArray(value))
        return value.map(displayValue).join('、');
    if (typeof value === 'object') {
        try {
            return JSON.stringify(value);
        }
        catch (_) {
            return String(value);
        }
    }
    return String(value);
}
function isImageUrl(value) {
    return /^https?:\/\/\S+$/i.test(text(value));
}
function statusClass(status) {
    const value = text(status);
    if (/正常|生效|完成|通过|关闭|签收|领取|永久|启用|在职|已加入|已归档/.test(value))
        return 'tag-green';
    if (/终止|拉黑|报废|失效|不通过|拒绝|超期|逾期|停用|冻结|离职|失败|已删除/.test(value))
        return 'tag-red';
    if (/草稿|待|预警|进行中|作业中|签署中|准入中/.test(value))
        return 'tag-orange';
    return 'tag-blue';
}
function normalizeOptions(options) {
    if (!Array.isArray(options))
        return [];
    return options.map((item) => {
        if (item && typeof item === 'object') {
            const value = item.value !== undefined ? item.value : item.id !== undefined ? item.id : item.name;
            return { label: text(item.label || item.name || item.title || value), value: text(value) };
        }
        return { label: text(item), value: text(item) };
    }).filter((item) => item.value !== '');
}
function flattenTree(nodes) {
    const result = [];
    const walk = (list) => {
        list.forEach((node) => {
            if (!node || typeof node !== 'object')
                return;
            const name = text(node.name || node.title || node.label || '');
            const value = node.id !== undefined ? node.id : node.value !== undefined ? node.value : name;
            if (name)
                result.push({ label: name, value: text(value) });
            if (Array.isArray(node.children) && node.children.length)
                walk(node.children);
        });
    };
    walk(nodes || []);
    return result;
}
function normalizeMeta(meta) {
    const source = meta || {};
    const statusTabs = Array.isArray(source.statusTabs)
        ? source.statusTabs.map((item) => typeof item === 'object' ? text(item.value || item.label || item.name) : text(item)).filter(Boolean)
        : [];
    const actions = Array.isArray(source.actions)
        ? source.actions
        : ['create', 'edit', 'delete'];
    return Object.assign(Object.assign({}, source), { name: source.name || '业务台账', statusTabs, formFields: Array.isArray(source.formFields) ? source.formFields : [], transitions: source.transitions || {}, actions });
}
function buildStatusTabs(meta, counts, canApprove) {
    const allStatuses = meta && Array.isArray(meta.statusTabs) ? meta.statusTabs : [];
    // 非审批角色不展示「审核通过/已关闭/不通过」等审批结论专属页签
    const statuses = allStatuses.filter((status) => canApprove || !APPROVAL_DECISIONS.includes(status));
    const total = statuses.reduce((sum, status) => sum + Number(counts[status] || 0), 0);
    return [
        { value: ALL_STATUS, label: '全部', count: total },
        ...statuses.map((status) => ({ value: status, label: status, count: Number(counts[status] || 0) }))
    ];
}
Page({
    data: {
        module: 'permit',
        moduleName: '业务台账',
        recordType: '',
        initialDetailId: 0,
        meta: null,
        statusTabs: [],
        activeStatus: '',
        keyword: '',
        counts: {},
        rows: [],
        total: 0,
        page: 1,
        size: 20,
        hasMore: false,
        loading: false,
        loadingMore: false,
        pageError: '',
        listError: '',
        canCreate: true,
        canEdit: true,
        canDelete: true,
        canApprove: false,
        mineOnly: false,
        range3m: false,
        treeOptions: [],
        detailVisible: false,
        detailId: 0,
        detail: null,
        detailFields: [],
        detailTimeline: [],
        detailActions: [],
        detailLoading: false,
        detailError: '',
        deleting: false,
        transitionTarget: '',
        transitionComment: '',
        transitionRectifier: '',
        transitionDesc: '',
        transitionAfter: '',
        showHazardAssign: false,
        showHazardEvidence: false,
        transitioning: false,
        formVisible: false,
        editingId: 0,
        formFields: [],
        formError: '',
        saving: false,
        colorPresets: COLOR_PRESETS
    },
    onLoad(query) {
        const module = decodeQuery(query.module || query.code) || 'permit';
        this.setData({
            module,
            moduleName: module,
            recordType: decodeQuery(query.recordType || query.type),
            keyword: decodeQuery(query.keyword || query.q),
            activeStatus: decodeQuery(query.status),
            initialDetailId: Number(query.detailId || query.id || 0) || 0
        });
        this.loadPage();
    },
    onUnload() {
        if (searchTimer)
            clearTimeout(searchTimer);
        listRequestId++;
        detailRequestId++;
    },
    onPullDownRefresh() {
        this.loadPage().finally(() => wx.stopPullDownRefresh());
    },
    onReachBottom() {
        if (!this.data.loading && !this.data.loadingMore && !this.data.listError && this.data.hasMore) {
            this.loadRecords(false, true);
        }
    },
    async loadPage() {
        this.setData({ loading: true, pageError: '', listError: '' });
        try {
            const meta = normalizeMeta(await request_1.api.moduleMeta(this.data.module));
            const role = currentRole();
            const approver = APPROVER_ROLES.includes(role);
            const readOnly = READONLY_ROLES.includes(role);
            const managerOnly = MANAGER_ONLY_MODULES.includes(this.data.module);
            const workerWritable = WORKER_WRITABLE_MODULES.includes(this.data.module);
            const validStatus = meta.statusTabs.includes(this.data.activeStatus) ? this.data.activeStatus : '';
            this.setData({
                meta,
                moduleName: meta.name,
                activeStatus: validStatus,
                statusTabs: buildStatusTabs(meta, this.data.counts, approver),
                canApprove: approver,
                canCreate: meta.actions.includes('create') && !readOnly && !managerOnly && (approver || workerWritable),
                canEdit: approver && meta.actions.includes('edit'),
                canDelete: approver && meta.actions.includes('delete')
            });
            wx.setNavigationBarTitle({ title: meta.name });
            await Promise.all([this.loadTreeOptions(), this.loadRecords(false)]);
            if (this.data.initialDetailId) {
                const id = this.data.initialDetailId;
                this.setData({ initialDetailId: 0 });
                this.openDetailById(id);
            }
        }
        catch (error) {
            this.setData({ pageError: errorMessage(error, '模块元数据加载失败') });
        }
        finally {
            this.setData({ loading: false });
        }
    },
    async loadTreeOptions() {
        if (!this.data.meta)
            return;
        const hasTree = this.data.meta.formFields.some((field) => field.type === 'tree' && !normalizeOptions(field.options).length);
        if (!hasTree)
            return;
        try {
            const response = await request_1.api.orgTree();
            const source = response && response.data ? response.data : response;
            this.setData({ treeOptions: flattenTree(Array.isArray(source) ? source : []) });
        }
        catch (_) {
            // 组织树不可用时保留元数据选项，tree 字段降级为文本输入。
        }
    },
    async loadRecords(showLoading = true, append = false) {
        if (!this.data.meta)
            return;
        const requestId = ++listRequestId;
        const page = append ? this.data.page + 1 : 1;
        const params = { page, size: this.data.size };
        if (this.data.activeStatus)
            params.status = this.data.activeStatus;
        if (this.data.keyword.trim())
            params.keyword = this.data.keyword.trim();
        if (this.data.recordType)
            params.recordType = this.data.recordType;
        if (this.data.mineOnly)
            params.mine = '1';
        if (this.data.range3m)
            params.range = '3m';
        if (showLoading)
            this.setData({ loading: true });
        if (append)
            this.setData({ loadingMore: true });
        try {
            const response = await request_1.api.records(this.data.module, params);
            if (requestId !== listRequestId)
                return;
            const source = response && response.data ? response.data : response;
            const incoming = Array.isArray(source.rows) ? source.rows : [];
            const rows = incoming.map((row) => (Object.assign(Object.assign({}, row), { statusClass: statusClass(row.status) })));
            const counts = source.counts && typeof source.counts === 'object' ? source.counts : {};
            const total = Number(source.total || 0);
            this.setData({
                rows: append ? this.data.rows.concat(rows) : rows,
                total,
                page: Number(source.page || page),
                size: Number(source.size || this.data.size),
                hasMore: page * Number(source.size || this.data.size) < total,
                counts,
                statusTabs: buildStatusTabs(this.data.meta, counts, roleCanApprove()),
                listError: ''
            });
        }
        catch (error) {
            if (requestId === listRequestId) {
                this.setData({ listError: append ? '加载更多失败，请下拉刷新重试' : errorMessage(error, '台账加载失败') });
            }
        }
        finally {
            if (requestId === listRequestId) {
                this.setData({ loading: false, loadingMore: false });
            }
        }
    },
    toggleMine() {
        this.setData({ mineOnly: !this.data.mineOnly, page: 1 });
        this.loadRecords();
    },
    toggleRange() {
        this.setData({ range3m: !this.data.range3m, page: 1 });
        this.loadRecords();
    },
    handleKeywordInput(event) {
        this.setData({ keyword: event.detail.value });
        if (searchTimer)
            clearTimeout(searchTimer);
        searchTimer = setTimeout(() => {
            this.setData({ page: 1 });
            this.loadRecords();
        }, 350);
    },
    applySearch() {
        if (searchTimer)
            clearTimeout(searchTimer);
        this.setData({ page: 1 });
        this.loadRecords();
    },
    clearSearch() {
        if (searchTimer)
            clearTimeout(searchTimer);
        this.setData({ keyword: '', page: 1 });
        this.loadRecords();
    },
    selectStatus(event) {
        const status = text(event.currentTarget.dataset.value);
        if (status === this.data.activeStatus)
            return;
        this.setData({ activeStatus: status, page: 1 });
        this.loadRecords();
    },
    retryPage() {
        this.loadPage();
    },
    retryList() {
        this.loadRecords();
    },
    async openDetailById(id) {
        if (!id)
            return;
        this.setData({
            detailVisible: true,
            detailId: id,
            detail: null,
            detailFields: [],
            detailTimeline: [],
            detailActions: [],
            detailError: '',
            transitionTarget: '',
            transitionComment: ''
        });
        await this.loadDetail(id);
    },
    openDetail(event) {
        this.openDetailById(Number(event.currentTarget.dataset.id));
    },
    async loadDetail(id, silent = false) {
        const requestId = ++detailRequestId;
        if (!silent)
            this.setData({ detailLoading: true, detailError: '' });
        try {
            const detail = await request_1.api.recordDetail(id);
            if (requestId !== detailRequestId)
                return;
            const timeline = Array.isArray(detail.timeline) ? detail.timeline.map((item, index) => (Object.assign(Object.assign({}, item), { key: item.id || index, time: text(item.createTime || item.time).replace('T', ' ').slice(0, 16) }))) : [];
            const transitions = this.data.meta.transitions[text(detail.status)] || [];
            const canApprove = roleCanApprove();
            const readOnly = READONLY_ROLES.includes(currentRole());
            const currentStatus = text(detail.status);
            const actions = (Array.isArray(transitions) ? transitions : []).map((item) => {
                const to = typeof item === 'object' ? text(item.value || item.to || item.toStatus) : text(item);
                const hazardSubmit = this.data.module === 'hazard' && currentStatus === '待整改' && to === '待审核' && !canApprove;
                return {
                    to,
                    label: hazardSubmit ? '提交整改' : (typeof item === 'object' && item.label ? text(item.label) : `流转至 ${to}`),
                    primary: hazardSubmit || /通过|完成|关闭|签收|验收/.test(to),
                    danger: /终止|取消|拉黑|废止/.test(to)
                };
            }).filter((item) => {
                if (!item.to)
                    return false;
                // 隐患待整改 → 待审核 由整改人通过「提交整改」完成；审批人侧不提供该流转
                if (canApprove && this.data.module === 'hazard' && currentStatus === '待整改' && item.to === '待审核')
                    return false;
                if (canApprove)
                    return true;
                // 员工 / 成员视角：只读角色与已办结记录不可流转，且仅开放整改 / 验收 / 签署类执行动作
                if (readOnly || FINAL_STATUSES.includes(currentStatus))
                    return false;
                return !APPROVAL_DECISIONS.includes(item.to) && !MANAGEMENT_TARGETS.includes(item.to) && WORKER_TARGETS.includes(item.to);
            });
            this.setData({
                detail: Object.assign(Object.assign({}, detail), { statusClass: statusClass(detail.status) }),
                detailFields: this.buildDetailFields(detail),
                detailTimeline: timeline,
                detailActions: actions,
                detailLoading: false,
                detailError: ''
            });
        }
        catch (error) {
            if (requestId === detailRequestId) {
                this.setData({ detailLoading: false, detailError: errorMessage(error, '详情加载失败') });
            }
        }
    },
    buildDetailFields(detail) {
        const fields = [];
        const used = {};
        const definitions = this.data.meta.formFields || [];
        definitions.forEach((field) => {
            const key = text(field.key);
            if (!key)
                return;
            used[key] = true;
            const value = detail[key];
            fields.push({
                key,
                label: field.label || key,
                type: field.type || 'input',
                value: displayValue(value),
                preview: field.type === 'image' && isImageUrl(value)
            });
        });
        Object.keys(STANDARD_LABELS).forEach((key) => {
            if (used[key])
                return;
            fields.push({ key, label: STANDARD_LABELS[key], type: 'text', value: displayValue(detail[key]), preview: false });
        });
        return fields;
    },
    closeDetail() {
        detailRequestId++;
        this.setData({
            detailVisible: false, detailId: 0, detailLoading: false,
            transitionTarget: '', transitionComment: '', transitionRectifier: '', transitionDesc: '', transitionAfter: '',
            showHazardAssign: false, showHazardEvidence: false
        });
    },
    retryDetail() {
        if (this.data.detailId)
            this.loadDetail(this.data.detailId);
    },
    selectTransition(event) {
        const target = text(event.currentTarget.dataset.to);
        const detail = this.data.detail || {};
        const current = text(detail.status);
        const isHazard = this.data.module === 'hazard';
        const showHazardAssign = isHazard && current === '待分配' && target === '待整改';
        const showHazardEvidence = isHazard && current === '待整改' && target === '待审核';
        this.setData({
            transitionTarget: target,
            transitionComment: '',
            transitionRectifier: text(detail.rectifier || detail.owner),
            transitionDesc: '',
            transitionAfter: '',
            showHazardAssign,
            showHazardEvidence,
            detailError: ''
        });
    },
    cancelTransition() {
        this.setData({ transitionTarget: '', transitionComment: '', showHazardAssign: false, showHazardEvidence: false });
    },
    handleTransitionComment(event) {
        this.setData({ transitionComment: event.detail.value, detailError: '' });
    },
    handleRectifierInput(event) {
        this.setData({ transitionRectifier: event.detail.value, detailError: '' });
    },
    handleDescInput(event) {
        this.setData({ transitionDesc: event.detail.value, detailError: '' });
    },
    handleAfterInput(event) {
        this.setData({ transitionAfter: event.detail.value, detailError: '' });
    },
    async doTransition() {
        if (this.data.transitioning || !this.data.detail || !this.data.transitionTarget)
            return;
        const target = this.data.transitionTarget;
        const comment = this.data.transitionComment.trim();
        const current = text(this.data.detail.status);
        // 仅驳回 / 终止类流转必填意见；待分配 → 待整改属于正常指派流转
        const isReject = /不通过|已拒绝|已终止|已取消|已作废|已拉黑/.test(target)
            || (target.includes('整改') && ['待审核', '待审批', '审核通过', '无需整改'].includes(current));
        if (isReject && !comment) {
            this.setData({ detailError: '请填写驳回 / 流转原因' });
            return;
        }
        const rectifier = this.data.transitionRectifier.trim();
        if (this.data.showHazardAssign && !rectifier) {
            this.setData({ detailError: '请指定整改责任人' });
            return;
        }
        if (this.data.showHazardEvidence) {
            if (!rectifier || !this.data.transitionDesc.trim() || !this.data.transitionAfter.trim()) {
                this.setData({ detailError: '提交审核前必须填写整改人、整改描述并上传整改后照片' });
                return;
            }
        }
        const body = { toStatus: target, comment };
        if (this.data.showHazardAssign || this.data.showHazardEvidence)
            body.rectifier = rectifier;
        if (this.data.showHazardEvidence) {
            body.rectifyDesc = this.data.transitionDesc.trim();
            body.rectifyAfter = this.data.transitionAfter.trim();
        }
        const id = this.data.detail.id;
        this.setData({ transitioning: true, detailError: '' });
        try {
            await request_1.api.transition(id, body);
            this.setData({ transitionTarget: '', transitionComment: '', showHazardAssign: false, showHazardEvidence: false });
            wx.showToast({ title: '状态流转成功', icon: 'success' });
            await Promise.all([this.loadDetail(id, true), this.loadRecords(false)]);
        }
        catch (error) {
            this.setData({ detailError: errorMessage(error, '状态流转失败') });
        }
        finally {
            this.setData({ transitioning: false });
        }
    },
    openCreate() {
        if (!this.data.meta || !this.data.canCreate)
            return;
        const initial = {
            status: this.data.activeStatus || (this.data.meta.statusTabs[0] || ''),
            recordType: this.data.recordType || ''
        };
        this.openForm(initial, 0);
    },
    openEdit(event) {
        if (!this.data.canEdit)
            return;
        const row = event && event.currentTarget ? event.currentTarget.dataset.row : event;
        if (!row || !row.id)
            return;
        this.openForm(row, Number(row.id));
    },
    editDetail() {
        if (this.data.detail)
            this.openEdit(this.data.detail);
    },
    openForm(initial, editingId) {
        this.setData({
            detailVisible: false,
            formVisible: true,
            editingId,
            formFields: this.buildFormFields(initial),
            formError: ''
        });
    },
    buildFormFields(initial) {
        const definitions = this.data.meta.formFields || [];
        return definitions.map((field) => {
            const key = text(field.key);
            const type = text(field.type) || 'input';
            let value = initial && initial[key] !== undefined && initial[key] !== null ? initial[key] : '';
            if (value === '') {
                if (type === 'switch')
                    value = false;
                else if (key === 'status')
                    value = this.data.activeStatus || (this.data.meta.statusTabs[0] || '');
                else if (key === 'recordType')
                    value = this.data.recordType || '';
                else if (field.defaultValue !== undefined)
                    value = field.defaultValue;
            }
            if (type === 'switch')
                value = value === true || value === 1 || value === 'true' || value === '1';
            if (type === 'date' && value)
                value = text(value).slice(0, 10);
            let options = normalizeOptions(field.options);
            if (!options.length && key === 'status') {
                options = (this.data.meta.statusTabs || []).map((status) => ({ label: status, value: status }));
            }
            if (!options.length && type === 'tree' && (key === 'groupId' || key === 'parentName')) {
                options = this.data.treeOptions.map((option) => ({
                    label: option.label,
                    value: key === 'parentName' ? option.label : option.value
                }));
            }
            const optionIndex = options.findIndex((option) => option.value === text(value));
            const selected = optionIndex >= 0 ? options[optionIndex] : null;
            return {
                key,
                label: field.label || key,
                type,
                required: Boolean(field.required),
                value,
                options,
                optionIndex,
                displayValue: selected ? selected.label : displayValue(value),
                placeholder: field.placeholder || (type === 'image' ? '图片地址或说明' : type === 'color' ? '#165DFF' : `请输入${field.label || key}`),
                preview: type === 'image' && isImageUrl(value)
            };
        }).filter((field) => field.key);
    },
    closeForm() {
        if (this.data.saving)
            return;
        this.setData({ formVisible: false, formError: '' });
    },
    handleFieldInput(event) {
        const key = text(event.currentTarget.dataset.field);
        const value = event.detail.value;
        const index = this.data.formFields.findIndex((field) => field.key === key);
        if (index < 0)
            return;
        this.setData({
            [`formFields[${index}].value`]: value,
            [`formFields[${index}].preview`]: this.data.formFields[index].type === 'image' && isImageUrl(value),
            formError: ''
        });
    },
    handlePickerChange(event) {
        const index = Number(event.currentTarget.dataset.index);
        const field = this.data.formFields[index];
        if (!field)
            return;
        const option = field.options[Number(event.detail.value)];
        if (!option)
            return;
        const patch = {
            [`formFields[${index}].value`]: option.value,
            [`formFields[${index}].optionIndex`]: Number(event.detail.value),
            [`formFields[${index}].displayValue`]: option.label,
            formError: ''
        };
        if (field.key === 'groupId') {
            const groupIndex = this.data.formFields.findIndex((item) => item.key === 'groupName');
            if (groupIndex >= 0)
                patch[`formFields[${groupIndex}].value`] = option.label;
        }
        this.setData(patch);
    },
    handleDateChange(event) {
        const key = text(event.currentTarget.dataset.field);
        const index = this.data.formFields.findIndex((field) => field.key === key);
        if (index < 0)
            return;
        this.setData({ [`formFields[${index}].value`]: event.detail.value, formError: '' });
    },
    handleSwitchChange(event) {
        const key = text(event.currentTarget.dataset.field);
        const index = this.data.formFields.findIndex((field) => field.key === key);
        if (index < 0)
            return;
        this.setData({ [`formFields[${index}].value`]: Boolean(event.detail.value), formError: '' });
    },
    chooseColor(event) {
        if (this.data.saving)
            return;
        const key = text(event.currentTarget.dataset.field);
        const color = text(event.currentTarget.dataset.color);
        const index = this.data.formFields.findIndex((field) => field.key === key);
        if (index < 0 || !color)
            return;
        this.setData({ [`formFields[${index}].value`]: color, formError: '' });
    },
    async saveForm() {
        if (this.data.saving)
            return;
        const payload = {};
        for (const field of this.data.formFields) {
            let value = field.value;
            if (field.required && (value === '' || value === null || value === undefined)) {
                this.setData({ formError: `请填写或选择${field.label}` });
                return;
            }
            if (field.type === 'number' && value !== '' && value !== null && value !== undefined) {
                value = Number(value);
                if (!Number.isFinite(value)) {
                    this.setData({ formError: `${field.label}必须是有效数值` });
                    return;
                }
            }
            payload[field.key] = value;
        }
        const groupField = this.data.formFields.find((field) => field.key === 'groupId');
        const nameField = this.data.formFields.find((field) => field.key === 'groupName');
        if (groupField && !nameField && groupField.optionIndex >= 0) {
            const option = groupField.options[groupField.optionIndex];
            if (option)
                payload.groupName = option.label;
        }
        if (!this.data.editingId && this.data.module === 'hazard') {
            const status = text(payload.status || (this.data.meta && this.data.meta.statusTabs && this.data.meta.statusTabs[0]));
            if (status === '待分配' && !text(payload.rectifyBefore).trim()) {
                this.setData({ formError: '创建待分配隐患必须上传整改前照片' });
                return;
            }
        }
        this.setData({ saving: true, formError: '' });
        try {
            if (this.data.editingId)
                await request_1.api.updateRecord(this.data.editingId, payload);
            else
                await request_1.api.createRecord(this.data.module, payload);
            this.setData({ formVisible: false });
            wx.showToast({ title: this.data.editingId ? '保存成功' : '新增成功', icon: 'success' });
            await this.loadRecords(false);
        }
        catch (error) {
            this.setData({ formError: errorMessage(error, '保存失败，请稍后重试') });
        }
        finally {
            this.setData({ saving: false });
        }
    },
    confirmDelete() {
        if (!this.data.detail || !this.data.canDelete || this.data.deleting)
            return;
        const id = this.data.detail.id;
        const title = this.data.detail.title || this.data.detail.code || '该记录';
        wx.showModal({
            title: '确认删除',
            content: `确定删除「${title}」吗？此操作不可撤销。`,
            confirmText: '删除',
            confirmColor: '#F53F3F',
            success: async (result) => {
                if (!result.confirm)
                    return;
                this.setData({ deleting: true, detailError: '' });
                try {
                    await request_1.api.deleteRecord(id);
                    this.setData({ detailVisible: false, detailId: 0, detail: null });
                    wx.showToast({ title: '删除成功', icon: 'success' });
                    await this.loadRecords(false);
                }
                catch (error) {
                    this.setData({ detailError: errorMessage(error, '删除失败') });
                    wx.showModal({ title: '删除失败', content: errorMessage(error, '请稍后重试'), showCancel: false });
                }
                finally {
                    this.setData({ deleting: false });
                }
            }
        });
    },
    previewImage(event) {
        const url = text(event.currentTarget.dataset.url);
        if (isImageUrl(url))
            wx.previewImage({ current: url, urls: [url] });
    },
    noop() { }
});
