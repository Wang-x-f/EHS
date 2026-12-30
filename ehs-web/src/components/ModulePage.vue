<template>
  <div>
    <!-- 状态 Tab（含计数） -->
    <div class="list-tabs">
      <a-tabs :active-key="activeStatus" @change="onStatusChange" type="line" size="small">
        <a-tab-pane key="__ALL__" :title="`全部 (${totalAll})`" />
        <a-tab-pane v-for="s in visibleStatuses" :key="s"
          :title="`${s} (${counts[s] || 0})`" />
      </a-tabs>
    </div>

    <!-- 工具栏 -->
    <div class="list-toolbar">
      <a-input-search v-model="query.keyword" placeholder="编号 / 名称 / 负责人" style="width:230px" allow-clear
        @search="load" @clear="load" />
      <a-select v-model="query.level" placeholder="等级" style="width:110px" allow-clear @change="load">
        <a-option v-for="l in ['重大','较大','一般','低风险']" :key="l" :value="l">{{ l }}</a-option>
      </a-select>
      <a-select v-model="query.groupId" placeholder="所属分组" style="width:150px" allow-clear @change="load">
        <a-option v-for="g in flatGroups" :key="g.id" :value="String(g.id)">{{ g.name }}</a-option>
      </a-select>
      <a-checkbox v-model="query.overdue" @change="load">仅看超期</a-checkbox>
      <a-button type="primary" @click="load"><template #icon><icon-search /></template>查询</a-button>
      <a-button @click="resetQuery"><template #icon><icon-refresh /></template>重置</a-button>
      <div style="flex:1"></div>
      <a-space>
        <a-button type="primary" @click="openCreate" v-if="can('create')">
          <template #icon><icon-plus /></template>新增
        </a-button>
        <a-button v-if="store.isApprover" @click="doExport">
          <template #icon><icon-download /></template>导出台账
        </a-button>
        <a-tooltip content="批量导入 Excel / Word，含错误行报告与重复策略">
          <a-button @click="Message.info('批量导入模板下载与错误行校验已在导出中心配套提供')">
            <template #icon><icon-upload /></template>批量导入
          </a-button>
        </a-tooltip>
      </a-space>
    </div>

    <div class="table-wrap">
      <div class="batch-bar" v-if="selectedKeys.length && store.isApprover">
        <div>已选择 <strong>{{ selectedKeys.length }}</strong> 项</div>
        <a-space wrap>
          <a-button size="small" type="primary" @click="batchAction('audit', { status: '审核通过' })">批量审核通过</a-button>
          <a-button size="small" @click="batchAction('assign')">指定整改人</a-button>
          <a-button size="small" @click="batchAction('remind')">一键提醒</a-button>
          <a-button size="small" @click="batchAction('changeGroup')">变更分组</a-button>
          <a-button size="small" @click="batchAction('annualReview')">批量年审</a-button>
          <a-button size="small" status="danger" @click="batchAction('delete')">批量删除</a-button>
          <a-link @click="selectedKeys = []">清空</a-link>
        </a-space>
      </div>

      <a-table :columns="tableColumns" :data="rows" :loading="loading" :pagination="pagination"
        :row-selection="store.isApprover ? { type: 'checkbox', selectedRowKeys: selectedKeys } : undefined"
        :scroll="{ x: 'max-content' }" row-key="id" :bordered="{ cell: false }" size="small"
        @selection-change="selectedKeys = $event as number[]"
        @page-change="p = $event; load()" @page-size-change="size = $event; p = 1; load()">
        <template #status="{ record }"><StatusTag :value="record.status" dot /></template>
        <template #level="{ record }"><StatusTag v-if="record.level" :value="record.level" type="level" /></template>
        <template #dueDate="{ record }">
          <span :class="{ 'overdue-badge': record.overdue }">{{ record.dueDate }}</span>
        </template>
        <template #tags="{ record }">
          <a-tag v-if="record.tags" size="small" color="arcoblue">{{ record.tags }}</a-tag>
          <span v-else class="muted">-</span>
        </template>
        <template #source="{ record }">
          <a-tag v-if="record.source" size="small" bordered>{{ record.source }}</a-tag>
          <span v-else class="muted">-</span>
        </template>
        <template #actions="{ record }">
          <a-space :size="4">
            <a-link @click="openDetail(record.id)">详情</a-link>
            <a-link v-if="can('edit')" @click="openEdit(record)">编辑</a-link>
            <a-link v-if="can('delete')" @click="removeOne(record)">删除</a-link>
          </a-space>
        </template>
      </a-table>
    </div>

    <!-- 新增 / 编辑抽屉 -->
    <a-drawer :visible="formVisible" :width="680" :title="`${editId ? '编辑' : '新增'}${def?.name}`"
      @cancel="formVisible = false" unmount-on-close>
      <div class="panel-pad">
        <DynamicForm ref="formComp" :fields="def?.formFields || []" :initial="formInitial"
          :submitting="saving" @submit="save" @cancel="formVisible = false" />
      </div>
    </a-drawer>

    <!-- 详情与审批抽屉 -->
    <RecordDetailDrawer :visible="detailVisible" :detail="detail" :def="def"
      @close="detailVisible = false" @changed="onDetailChanged" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { Message, Modal } from '@arco-design/web-vue'
import StatusTag from './StatusTag.vue'
import DynamicForm from './DynamicForm.vue'
import RecordDetailDrawer from './RecordDetailDrawer.vue'
import { api } from '@/api'
import { useAppStore } from '@/stores/app'

const props = defineProps<{ moduleCode: string }>()
const route = useRoute()
const store = useAppStore()
const def = computed(() => store.moduleByCode(props.moduleCode))
const loading = ref(false)
const saving = ref(false)
const rows = ref<any[]>([])
const counts = ref<Record<string, number>>({})
const totalAll = ref(0)
const p = ref(1)
const size = ref(10)
const total = ref(0)
const activeStatus = ref('__ALL__')
const selectedKeys = ref<number[]>([])
const query = reactive<any>({ keyword: '', level: '', groupId: '', overdue: false })
const flatGroups = ref<any[]>([])
const formVisible = ref(false)
const formInitial = ref<any>(null)
const editId = ref<number | null>(null)
const formComp = ref()
const detailVisible = ref(false)
const detail = ref<any>(null)

const pagination = computed(() => ({ current: p.value, pageSize: size.value, total: total.value, showTotal: true,
  showPageSize: true, pageSizeOptions: [10, 20, 50] }))

const tableColumns = computed(() => [
  ...(def.value?.columns || []).map((c: any) => ({ title: c.title, dataIndex: c.key, slotName: c.key,
    width: c.width || 120, ellipsis: true, tooltip: true })),
  { title: '操作', slotName: 'actions', width: 130, fixed: 'right' }
])

const APPROVAL_DECISIONS = ['审核通过', '已通过', '已关闭', '已完成', '不通过', '无需整改', '已终止', '已取消', '已失效', '已拉黑']
const WORKER_WRITABLE_MODULES = ['hazard', 'permit', 'supplies', 'equipment', 'equipment-record', 'responsibility', 'visitor', 'check-plan', 'training-online', 'training-offline', 'training-plan', 'exam', 'exam-plan']

/** 状态页签：员工 / 成员视角不展示审批结论专属页签 */
const visibleStatuses = computed(() => {
  const list = def.value?.statusTabs || []
  return store.isApprover ? list : list.filter((s: string) => !APPROVAL_DECISIONS.includes(s))
})

/**
 * 操作权限：普通员工 / 成员视角 / 只读角色 一律无编辑、删除权限；
 * 普通员工仅可在业务白名单模块新增上报，其余管理类模块仅管理员可维护
 */
function can(action: string) {
  if (!def.value?.actions || !def.value.actions.includes(action)) return false
  if (store.isApprover) return true
  if (store.isReadOnlyRole || !WORKER_WRITABLE_MODULES.includes(props.moduleCode)) return false
  return action === 'create'
}

async function load() {
  loading.value = true
  try {
    const params: any = { page: p.value, size: size.value }
    if (activeStatus.value !== '__ALL__') params.status = activeStatus.value
    Object.entries(query).forEach(([k, v]) => { if (v !== '' && v !== false && v != null) params[k] = v })
    const res = await api.records(props.moduleCode, params)
    rows.value = res.data?.rows || []
    total.value = res.data?.total || 0
    counts.value = res.data?.counts || {}
    totalAll.value = visibleStatuses.value.reduce((sum: number, s: string) => sum + Number(counts.value[s] || 0), 0)
  } finally { loading.value = false }
}

function resetQuery() {
  query.keyword = ''; query.level = ''; query.groupId = ''; query.overdue = false
  activeStatus.value = '__ALL__'; p.value = 1
  load()
}
function onStatusChange(k: string) { activeStatus.value = k; p.value = 1; load() }

function openCreate() {
  editId.value = null
  formInitial.value = { status: def.value?.statusTabs?.[0] || '待处理' }
  formVisible.value = true
}
function openEdit(r: any) {
  editId.value = r.id
  formInitial.value = { ...r }
  formVisible.value = true
}
async function save(data: any) {
  // 隐患创建前提：待分配状态必须已有整改前照片
  if (props.moduleCode === 'hazard' && !editId.value
      && (data.status || def.value?.statusTabs?.[0]) === '待分配' && !String(data.rectifyBefore || '').trim()) {
    Message.warning('创建待分配隐患必须填写整改前照片')
    return
  }
  saving.value = true
  try {
    if (editId.value) { await api.updateRecord(editId.value, data); Message.success('更新成功') }
    else { await api.createRecord(props.moduleCode, data); Message.success('创建成功，已写入待办与审计日志') }
    formVisible.value = false
    load()
  } finally { saving.value = false }
}
async function removeOne(r: any) {
  Modal.confirm({ title: '确认删除', content: `确定删除「${r.title}」吗？删除后可在回收/审计中追溯。`,
    onOk: async () => { await api.deleteRecord(r.id); Message.success('已删除'); load() } })
}
async function openDetail(id: number) {
  const res = await api.recordDetail(id)
  detail.value = res.data
  detailVisible.value = true
}
function onDetailChanged() {
  load()
  if (detail.value?.id) openDetail(detail.value.id)
}

async function batchAction(action: string, extra: any = {}) {
  if (!selectedKeys.value.length) return Message.warning('请先勾选记录')
  const LABEL: Record<string, string> = {
    audit: '批量审核通过', assign: '指定整改人', remind: '一键提醒',
    changeGroup: '变更分组', annualReview: '批量年审', delete: '批量删除'
  }
  const body: any = { ids: selectedKeys.value, action, ...extra }
  if (action === 'assign') {
    Modal.confirm({ title: `批量指定整改人（影响 ${selectedKeys.value.length} 条）`,
      content: '请输入整改人姓名', okText: '确认指派', onOk: async () => {} })
    const v = await promptInput('指定整改人', '请输入整改人姓名')
    if (!v) return
    body.owner = v
  } else if (action === 'changeGroup') {
    const v = await promptInput('变更分组', '请输入目标分组名称')
    if (!v) return
    body.groupName = v
  }
  Modal.confirm({
    title: `${LABEL[action]} · 二次确认`,
    content: `本次操作将影响 ${selectedKeys.value.length} 条记录，是否继续？操作将写入审计日志。`,
    onOk: async () => {
      const res = await api.batchRecords(body)
      Message.success(`已完成：影响 ${res.data?.affected || 0} 条`)
      selectedKeys.value = []
      load()
    }
  })
}

function promptInput(title: string, placeholder: string): Promise<string> {
  return Promise.resolve(window.prompt(`${title}：${placeholder}`) || '')
}

async function doExport() {
  const res = await api.exportRecords({
    module: props.moduleCode,
    format: 'xlsx',
    keyword: query.keyword,
    status: activeStatus.value === '__ALL__' ? undefined : activeStatus.value
  })
  Message.info(`导出任务 #${res.data?.id} 已提交，完成后将在消息中心通知`)
  setTimeout(() => {
    const jobId = res.data?.id
    if (!jobId) return
    const url = `/api/export-jobs/${jobId}/download?token=${encodeURIComponent(store.token)}`
    Message.success({
      content: '导出任务生成中，可稍后在「账户/订购 → 导出历史」下载',
      duration: 3000
    })
    console.info('导出下载地址', url)
  }, 800)
}

async function loadGroups() {
  try {
    const res = await api.orgTree()
    const walk = (arr: any[]): any[] => arr.flatMap(x => [x, ...(x.children ? walk(x.children) : [])])
    flatGroups.value = walk(res.data || [])
  } catch { }
}

onMounted(async () => {
  await loadGroups()
  await load()
  if (route.query.detailId) await openDetail(Number(route.query.detailId))
})
watch(() => props.moduleCode, () => { activeStatus.value = '__ALL__'; p.value = 1; selectedKeys.value = []; load() })
watch(() => route.query.detailId, (v) => { if (v) openDetail(Number(v)) })
</script>
