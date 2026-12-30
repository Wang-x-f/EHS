<template>
  <a-drawer :visible="visible" :width="720" :title="`${def?.name || '业务详情'} · ${detail?.code || ''}`"
    @cancel="emit('close')" :footer="false" unmount-on-close>
    <a-descriptions :column="2" bordered size="small" v-if="detail" style="margin-bottom:20px">
      <a-descriptions-item label="编号">{{ detail.code }}</a-descriptions-item>
      <a-descriptions-item label="状态"><StatusTag :value="detail.status" dot /></a-descriptions-item>
      <a-descriptions-item label="名称 / 描述" :span="2">{{ detail.title }}</a-descriptions-item>
      <a-descriptions-item label="等级"><StatusTag :value="detail.level" type="level" /></a-descriptions-item>
      <a-descriptions-item label="所属分组">{{ detail.groupName }}</a-descriptions-item>
      <a-descriptions-item label="负责人 / 整改人">{{ detail.owner }}</a-descriptions-item>
      <a-descriptions-item label="区域 / 位置">{{ detail.area }} {{ detail.location }}</a-descriptions-item>
      <a-descriptions-item label="隐患/单据来源">{{ detail.source }}</a-descriptions-item>
      <a-descriptions-item label="截止日期" :colSpan="1">
        <span :class="{ 'overdue-badge': detail.overdue }">{{ detail.dueDate }}{{ detail.overdue ? ' · 已超期' : '' }}</span>
      </a-descriptions-item>
      <a-descriptions-item label="创建人 / 时间">{{ detail.createdByName }} · {{ detail.createTime }}</a-descriptions-item>
      <template v-for="f in extraFormFields" :key="f.key">
        <a-descriptions-item :label="f.label">{{ displayValue(detail[f.key]) }}</a-descriptions-item>
      </template>
    </a-descriptions>

    <!-- 整改人提交整改（仅被指派的整改人 / 负责人可见） -->
    <div class="card-box panel-pad mb12" v-if="canRectify">
      <div class="section-title">提交整改</div>
      <div class="muted" style="margin-bottom:6px">整改描述 *</div>
      <a-textarea v-model="rectifyForm.rectifyDesc" placeholder="请填写整改措施与完成情况" :auto-size="{ minRows: 2, maxRows: 4 }" />
      <div class="muted" style="margin:10px 0 6px">整改后照片 *</div>
      <a-input v-model="rectifyForm.rectifyAfter" placeholder="请输入整改后照片 URL / 上传地址" allow-clear />
      <div style="margin-top:12px">
        <a-button type="primary" :loading="rectifySubmitting" @click="doRectify">提交整改并送审</a-button>
      </div>
    </div>

    <div class="card-box panel-pad mb12" v-if="detail && actions.length">
      <div class="section-title">审批与流转</div>
      <a-space wrap>
        <a-button v-for="a in actions" :key="a.to" :type="a.primary ? 'primary' : 'secondary'"
          :status="a.danger ? 'danger' : undefined" @click="openTransition(a)">{{ a.label }}</a-button>
      </a-space>
      <template v-if="transitionTarget">
        <div v-if="showHazardAssign" style="margin-top:12px">
          <div class="muted" style="margin-bottom:6px">指定整改人 *</div>
          <a-input v-model="extra.rectifier" placeholder="请输入整改责任人" allow-clear />
        </div>
      </template>
      <a-input v-if="transitionTarget" v-model="comment" placeholder="审批意见 / 整改说明（驳回必填）" style="margin-top:12px" />
      <div v-if="transitionTarget" class="flex" style="justify-content:flex-end;margin-top:10px;gap:8px">
        <a-button size="small" @click="transitionTarget = ''">取消</a-button>
        <a-button size="small" type="primary" @click="doTransition">确认流转至「{{ transitionTarget }}」</a-button>
      </div>
    </div>

    <div class="card-box panel-pad">
      <div class="section-title">操作时间轴</div>
      <div v-if="detail?.timeline?.length">
        <div class="timeline-item" v-for="(e, idx) in detail.timeline" :key="idx">
          <div class="head">{{ e.action }} <span v-if="e.fromStatus || e.toStatus" class="muted" style="font-weight:400">
            {{ e.fromStatus ? `${e.fromStatus} → ${e.toStatus}` : e.toStatus }}</span></div>
          <div class="meta">{{ e.operatorName }} · {{ formatTime(e.createTime) }}</div>
          <div class="body" v-if="e.comment">{{ e.comment }}</div>
        </div>
      </div>
      <a-empty v-else description="暂无流转记录" />
    </div>
  </a-drawer>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { Message, Modal } from '@arco-design/web-vue'
import StatusTag from './StatusTag.vue'
import { api } from '@/api'
import { useAppStore } from '@/stores/app'

const store = useAppStore()
const APPROVAL_DECISIONS = ['审核通过', '已通过', '已关闭', '已完成', '不通过', '无需整改', '已终止', '已取消', '已失效', '已拉黑']
const FINAL_STATUSES = ['审核通过', '已通过', '已关闭', '已完成', '不通过', '无需整改', '已终止', '已取消', '已失效', '已拉黑', '已归档']
const MANAGEMENT_TARGETS = ['待分配', '待整改', '待作业', '待签署', '待签名', '待发布', '待关闭', '生效中', '已发布', '正常运行']
// 普通员工 / 成员视角可提交的执行动作
const WORKER_TARGETS = ['待审核', '待验收', '已签名', '已签署', '已签收', '待审批']

const props = defineProps<{ visible: boolean; detail: any; def: any }>()
const emit = defineEmits(['close', 'changed'])
const transitionTarget = ref('')
const comment = ref('')
const extra = reactive({ rectifier: '' })
const rectifyForm = reactive({ rectifyDesc: '', rectifyAfter: '' })
const rectifySubmitting = ref(false)
const isHazard = computed(() => props.def?.code === 'hazard')
// 待分配 → 待整改：分配整改责任人
const showHazardAssign = computed(() => isHazard.value && props.detail?.status === '待分配' && transitionTarget.value === '待整改')
// 待整改 → 待审核：只校验整改人已提交的材料，不要求审批人代填
const showHazardReview = computed(() => isHazard.value && props.detail?.status === '待整改' && transitionTarget.value === '待审核')
// 整改人提交整改：仅待整改的隐患、且当前用户是记录指定整改人 / 负责人时可见
const canRectify = computed(() => {
  if (!isHazard.value || props.detail?.status !== '待整改') return false
  const me = store.user?.realName || store.user?.displayName || store.user?.name || ''
  const rectifier = props.detail?.rectifier || props.detail?.owner || ''
  return !!me && (me === props.detail?.rectifier || me === props.detail?.owner || me === rectifier)
})

const STANDARD = new Set(['id','tenantId','module','code','title','status','level','groupId','groupName','owner','ownerId',
  'area','location','source','tags','dueDate','completedAt','overdue','createdBy','createdByName','createTime','updateTime','deleted','timeline'])
const extraFormFields = computed(() => (props.def?.formFields || []).filter((f: any) => !STANDARD.has(f.key)))

const actions = computed(() => {
  const st = props.detail?.status
  let next: string[] = props.def?.transitions?.[st] || []
  // 普通员工 / 成员视角 / 只读角色：不展示审批、回退已办结记录、分派类管理动作
  if (!store.isApprover) {
    if (store.isReadOnlyRole || FINAL_STATUSES.includes(st)) {
      next = []
    } else {
      next = next.filter((s: string) =>
        !APPROVAL_DECISIONS.includes(s) && !MANAGEMENT_TARGETS.includes(s) && WORKER_TARGETS.includes(s))
    }
  }
  // 隐患待整改 → 待审核：按钮保留，点击后校验整改材料（整改人亦可走「提交整改」表单）
  return next.map((s: string) => ({
    to: s,
    label: st === '待审核' && s === '审核通过' ? '审核通过'
      : st === '待审核' && s === '待整改' ? '驳回整改'
      : `流转至 ${s}`,
    primary: ['审核通过', '已关闭', '已完成', '已签收', '待整改'].includes(s),
    danger: s === '已终止'
  }))
})

watch(() => props.visible, () => {
  transitionTarget.value = ''; comment.value = ''; extra.rectifier = ''
  rectifyForm.rectifyDesc = ''; rectifyForm.rectifyAfter = ''
})

function displayValue(v: any) {
  if (v === null || v === undefined || v === '') return '-'
  if (typeof v === 'boolean') return v ? '是' : '否'
  return String(v)
}
function formatTime(t: any) {
  if (!t) return ''
  return String(t).replace('T', ' ').slice(0, 16)
}
function openTransition(a: any) {
  transitionTarget.value = a.to
  comment.value = ''
  extra.rectifier = props.detail?.rectifier || props.detail?.owner || ''
}
async function doRectify() {
  if (!props.detail || rectifySubmitting.value) return
  if (!rectifyForm.rectifyDesc.trim()) {
    Message.warning('请填写整改描述')
    return
  }
  if (!rectifyForm.rectifyAfter.trim()) {
    Message.warning('请上传整改后照片')
    return
  }
  rectifySubmitting.value = true
  try {
    await api.rectifyRecord(props.detail.id, {
      rectifyDesc: rectifyForm.rectifyDesc.trim(),
      rectifyAfter: rectifyForm.rectifyAfter.trim()
    })
    Message.success('整改已提交，等待审核')
    rectifyForm.rectifyDesc = ''
    rectifyForm.rectifyAfter = ''
    store.refreshUnread()
    emit('changed')
  } finally {
    rectifySubmitting.value = false
  }
}
async function doTransition() {
  if (!props.detail) return
  const current = props.detail.status
  // 仅在审批驳回 / 终止类流转时必填意见；待分配 → 待整改属于正常指派流转
  const needsComment = ['不通过', '已拒绝', '已终止', '已取消', '已作废', '已拉黑'].includes(transitionTarget.value)
    || (['待审核', '待审批'].includes(current) && ['待整改', '不通过'].includes(transitionTarget.value))
    || (isHazard.value && transitionTarget.value === '待整改' && current !== '待分配')
  if (needsComment && !comment.value.trim()) {
    Message.warning('请填写驳回意见 / 原因')
    return
  }
  if (showHazardAssign.value && !extra.rectifier.trim()) {
    Message.warning('请指定整改责任人')
    return
  }
  // 待整改 → 待审核：校验整改人是否已提交整改描述与整改后照片（审批人不代填）
  if (showHazardReview.value
      && (!String(props.detail.rectifyDesc || '').trim() || !String(props.detail.rectifyAfter || '').trim())) {
    Message.warning('整改人尚未提交整改描述与整改后照片，暂不能审核')
    return
  }
  const body: any = { toStatus: transitionTarget.value, comment: comment.value }
  if (showHazardAssign.value) body.rectifier = extra.rectifier.trim()
  await api.transition(props.detail.id, body)
  Message.success('流转成功，待办与审计日志已同步')
  transitionTarget.value = ''
  store.refreshUnread()
  emit('changed')
}
</script>
