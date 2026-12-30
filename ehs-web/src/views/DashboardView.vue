<template>
  <div>
    <div class="flex-jcsb-aic mb12">
      <div>
        <span class="module-title-bold">工作台 · 数据概览</span>
        <span class="muted" style="margin-left:10px;font-size:12px">数据同源 · 60 秒自动刷新 · 口径可查</span>
      </div>
      <a-space>
        <a-radio-group v-model="scope" type="button" size="small" @change="load">
          <a-radio value="all">全部单位</a-radio>
          <a-radio value="unit">指定单位</a-radio>
        </a-radio-group>
        <a-select v-if="scope === 'unit'" v-model="unitId" size="small" style="width:140px" @change="load">
          <a-option v-for="g in topGroups" :key="g.id" :value="g.id">{{ g.name }}</a-option>
        </a-select>
        <a-button size="small" @click="load"><template #icon><icon-refresh /></template>刷新</a-button>
      </a-space>
    </div>

    <!-- 角色化待办卡片 -->
    <div class="card-box panel-pad mb12">
      <div class="section-title">待办事项 <a-tag color="arcoblue" size="small">按权限裁剪 · 一键下钻</a-tag></div>
      <div style="display:grid;grid-template-columns:repeat(5,1fr);gap:12px">
        <div class="todo-chip" v-for="t in data?.todoCards || []" :key="t.name" @click="goModule(t.module, t.name)">
          <div>
            <div class="muted" style="font-size:12px">{{ t.name }}</div>
            <div class="num">{{ t.count }}</div>
          </div>
          <icon-arrow-right :size="16" style="color:#C9D7F5" />
        </div>
      </div>
    </div>

    <!-- KPI 数据卡 -->
    <div class="kpi-grid">
      <div class="kpi-card" v-for="k in data?.kpi || []" :key="k.name">
        <div class="label">{{ k.name }}
          <a-tooltip :content="k.tooltip"><icon-info-circle style="color:#86909C" /></a-tooltip>
        </div>
        <div class="value">{{ k.value }}</div>
        <div class="mom" :class="k.mom >= 0 ? 'mom-up' : 'mom-down'">
          <icon-arrow-rise v-if="k.mom >= 0" /><icon-arrow-fall v-else />
          环比 {{ k.mom > 0 ? '+' : '' }}{{ k.mom }}%
        </div>
      </div>
    </div>

    <div class="dash-grid">
      <!-- 隐患整改视图 + 趋势 -->
      <div class="card-box panel-pad">
        <div class="flex-jcsb-aic mb12">
          <div class="section-title" style="margin:0">隐患整改视图</div>
          <a-radio-group v-model="range" type="button" size="mini" @change="renderTrend">
            <a-radio value="7">近 7 天</a-radio>
            <a-radio value="30">近 30 天</a-radio>
            <a-radio value="90">近 90 天</a-radio>
          </a-radio-group>
        </div>
        <div style="display:grid;grid-template-columns:repeat(4,1fr);gap:10px;margin-bottom:14px">
          <div v-for="key in ['待分配','待整改','待审核','总数']" :key="key"
            style="padding:10px 12px;background:#F7FAFF;border-radius:6px;border:1px solid #E8F0FF">
            <div class="muted" style="font-size:11px">{{ key }}</div>
            <div style="font-size:22px;font-weight:600;margin-top:2px">{{ data?.hazardView?.[key] || 0 }}</div>
          </div>
        </div>
        <div class="muted" style="font-size:12px;margin-bottom:8px">
          隐患概况：总 {{ data?.hazardView?.总数 || 0 }} · 发现 {{ data?.hazardView?.总数 || 0 }} ·
          已分配 {{ data?.hazardView?.已分配 || 0 }} · 已改 {{ data?.hazardView?.已整改 || 0 }} ·
          通过验收 {{ data?.hazardView?.通过验收 || 0 }} · 无需整改 {{ data?.hazardView?.无需整改 || 0 }}
        </div>
        <div ref="trendEl" style="height:220px"></div>
      </div>

      <!-- 区域风险四色 + 电子风险地图入口 -->
      <div class="card-box panel-pad">
        <div class="flex-jcsb-aic mb12">
          <div class="section-title" style="margin:0">区域风险四色概览</div>
          <a-link @click="goModule('risk')">风险管控</a-link>
        </div>
        <div ref="riskEl" style="height:200px"></div>
        <div style="display:grid;grid-template-columns:repeat(2,1fr);gap:8px;margin-top:8px">
          <div v-for="r in data?.riskColor || []" :key="r.name" class="flex-jcsb-aic"
            style="padding:8px 10px;border-radius:6px;background:#F7F9FC">
            <span class="flex aic gap8"><span style="width:10px;height:10px;border-radius:2px" :style="{background:r.color}"></span>{{ r.name }}</span>
            <strong>{{ r.value }}</strong>
          </div>
        </div>
        <a-button long style="margin-top:10px" @click="goModule('org-map')">
          <template #icon><icon-map /></template>电子风险地图（厂区平面图叠加隐患/风险/设备图层）
        </a-button>
      </div>
    </div>

    <div class="dash-grid-3">
      <!-- 设备运行 -->
      <div class="card-box panel-pad">
        <div class="flex-jcsb-aic mb12"><div class="section-title" style="margin:0">设备运行概览</div><a-link @click="goModule('equipment')">设备台账</a-link></div>
        <div v-for="d in data?.deviceStatus || []" :key="d.name" class="flex-jcsb-aic" style="padding:8px 0;border-bottom:1px dashed #EEF0F4">
          <span class="flex aic gap8"><span style="width:8px;height:8px;border-radius:50%" :style="{background:d.color}"></span>{{ d.name }}</span>
          <strong>{{ d.value }}</strong>
        </div>
        <div class="muted mt12" style="font-size:11px">证书过期预警（60 天）· 未巡检设备一键提醒 · 工单平均时长可下钻</div>
      </div>

      <!-- 证书到期 -->
      <div class="card-box panel-pad">
        <div class="flex-jcsb-aic mb12"><div class="section-title" style="margin:0">证书到期提醒</div><a-link @click="goModule('certificate')">证书管理</a-link></div>
        <div class="flex gap8 mb12">
          <a-tag v-for="(v,k) in data?.certSubjects || {}" :key="k" color="arcoblue">{{ k }} {{ v }}</a-tag>
        </div>
        <div v-for="(v,k) in data?.certBuckets || {}" :key="k" class="flex-jcsb-aic" style="padding:7px 0;border-bottom:1px dashed #EEF0F4">
          <span>{{ k }}</span><a-tag :color="String(k).includes('7天') ? 'red' : String(k).includes('15天') ? 'orange' : 'gold'">{{ v }} 张</a-tag>
        </div>
      </div>

      <!-- 我的日程 -->
      <div class="card-box panel-pad">
        <div class="flex-jcsb-aic mb12"><div class="section-title" style="margin:0">我的日程</div><a-button size="mini" @click="addScheduleVisible = true"><template #icon><icon-plus /></template>新增</a-button></div>
        <div v-for="s in (data?.schedules || []).slice(0, 4)" :key="s.id" class="flex-jcsb-aic" style="padding:7px 0;border-bottom:1px dashed #EEF0F4">
          <div style="min-width:0">
            <div style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">{{ s.title }}</div>
            <div class="muted" style="font-size:11px">{{ s.category }} · {{ s.startAt }} {{ s.owner }}</div>
          </div>
          <a-tag :color="s.status === '已完成' ? 'green' : 'arcoblue'" size="small">{{ s.status }}</a-tag>
        </div>
        <a-empty v-if="!(data?.schedules || []).length" description="暂无日程" />
      </div>
    </div>

    <div class="dash-grid-3">
      <!-- 待办明细 -->
      <div class="card-box panel-pad">
        <div class="flex-jcsb-aic mb12"><div class="section-title" style="margin:0">最近待办</div><a-link @click="router.push('/todo-center')">全部待办</a-link></div>
        <div v-for="t in (data?.todos || []).slice(0, 5)" :key="t.id" class="flex-jcsb-aic" style="padding:7px 0;border-bottom:1px dashed #EEF0F4">
          <div style="min-width:0;cursor:pointer" @click="goModule(t.module, t.title)">
            <div style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis;font-size:12px">{{ t.title }}</div>
            <div class="muted" style="font-size:11px">{{ t.type }} · {{ t.assigneeName || '待分配' }}</div>
          </div>
          <a-button size="mini" type="primary" @click="goApprove(t)">去审批</a-button>
        </div>
      </div>

      <!-- 提效统计 -->
      <div class="card-box panel-pad">
        <div class="section-title">提效统计</div>
        <div style="font-size:32px;font-weight:600;color:#165DFF">{{ Math.round(data?.efficiency?.savedHours || 0) }} <span style="font-size:13px;color:#86909C">节约工时 (h)</span></div>
        <div class="muted mt12" style="font-size:12px;line-height:1.7">{{ data?.efficiency?.formula }}</div>
        <a-space class="mt12">
          <a-tag color="arcoblue">培训 {{ data?.efficiency?.trainingSessions || 0 }} 场</a-tag>
          <a-tag color="green">责任书 {{ data?.efficiency?.responsibilityCount || 0 }} 份</a-tag>
        </a-space>
      </div>

      <!-- 作业 / 访客 / 消息 -->
      <div class="card-box panel-pad">
        <div class="section-title">运行动态</div>
        <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:10px;text-align:center">
          <div style="padding:14px 6px;background:#F7FAFF;border-radius:6px">
            <div style="font-size:22px;font-weight:600;color:#165DFF">{{ data?.permitActive || 0 }}</div>
            <div class="muted" style="font-size:11px">进行中作业票</div>
          </div>
          <div style="padding:14px 6px;background:#F7FAFF;border-radius:6px">
            <div style="font-size:22px;font-weight:600;color:#00B42A">{{ data?.visitorToday || 0 }}</div>
            <div class="muted" style="font-size:11px">访客记录</div>
          </div>
          <div style="padding:14px 6px;background:#F7FAFF;border-radius:6px;cursor:pointer" @click="router.push('/message-center')">
            <div style="font-size:22px;font-weight:600;color:#FF7D00">{{ data?.unreadMessages || 0 }}</div>
            <div class="muted" style="font-size:11px">未读消息</div>
          </div>
        </div>
        <a-button long class="mt16" @click="router.push('/monitor/screen')">
          <template #icon><icon-desktop /></template>打开数据大屏（4 视图轮播 / 1920 自适应）
        </a-button>
      </div>
    </div>

    <a-modal v-model:visible="addScheduleVisible" title="新增日程" @ok="saveSchedule" :ok-loading="saving">
      <a-form :model="scheduleForm" layout="vertical">
        <a-form-item label="标题"><a-input v-model="scheduleForm.title" placeholder="会议 / 培训 / 检查 / 考试" /></a-form-item>
        <a-row :gutter="12">
          <a-col :span="12"><a-form-item label="分类"><a-select v-model="scheduleForm.category" :options="['会议','培训','检查','考试','其他']" /></a-form-item></a-col>
          <a-col :span="12"><a-form-item label="负责人"><a-input v-model="scheduleForm.owner" /></a-form-item></a-col>
        </a-row>
        <a-row :gutter="12">
          <a-col :span="12"><a-form-item label="开始时间"><a-input v-model="scheduleForm.startAt" placeholder="09:00" /></a-form-item></a-col>
          <a-col :span="12"><a-form-item label="结束时间"><a-input v-model="scheduleForm.endAt" placeholder="10:30" /></a-form-item></a-col>
        </a-row>
      </a-form>
    </a-modal>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { Message } from '@arco-design/web-vue'
import { api } from '@/api'
import { useAppStore } from '@/stores/app'

const router = useRouter()
const store = useAppStore()
const data = ref<any>(null)
const scope = ref('all')
const unitId = ref<number | undefined>(undefined)
const range = ref('7')
const trendEl = ref()
const riskEl = ref()
const addScheduleVisible = ref(false)
const saving = ref(false)
const scheduleForm = reactive({ title: '', category: '会议', owner: '', startAt: '', endAt: '' })
const topGroups = computed(() => (store as any)._topGroups || [])

async function load() {
  const res = await api.dashboard(scope.value, unitId.value)
  data.value = res.data
  await nextTick()
  renderTrend()
  renderRisk()
}
function renderTrend() {
  if (!trendEl.value || !data.value?.trend) return
  const chart = echarts.getInstanceByDom(trendEl.value) || echarts.init(trendEl.value)
  const n = Number(range.value)
  const source = data.value.trend.slice(-n)
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['新增隐患', '培训任务'], right: 8, top: 0, textStyle: { fontSize: 11 } },
    grid: { left: 36, right: 16, top: 30, bottom: 24 },
    xAxis: { type: 'category', data: source.map((x: any) => x.date), axisLabel: { fontSize: 10 } },
    yAxis: { type: 'value', splitLine: { lineStyle: { type: 'dashed', color: '#EEF0F4' } } },
    series: [
      { name: '新增隐患', type: 'line', smooth: true, data: source.map((x: any) => x.hazard),
        itemStyle: { color: '#F53F3F' }, areaStyle: { color: 'rgba(245,63,63,.08)' } },
      { name: '培训任务', type: 'bar', barWidth: 10, data: source.map((x: any) => x.training),
        itemStyle: { color: '#165DFF', borderRadius: [3,3,0,0] } }
    ]
  })
}
function renderRisk() {
  if (!riskEl.value || !data.value?.riskColor) return
  const chart = echarts.getInstanceByDom(riskEl.value) || echarts.init(riskEl.value)
  chart.setOption({
    tooltip: { trigger: 'item' },
    series: [{ type: 'pie', radius: ['52%', '74%'], center: ['50%', '50%'],
      label: { formatter: '{c}', fontSize: 11 },
      data: data.value.riskColor.map((r: any) => ({ name: r.name, value: r.value, itemStyle: { color: r.color } })) }]
  })
}
function goModule(code: string, filter?: string) {
  const mod = store.moduleByCode(code)
  if (mod) router.push(mod.route)
  else if (filter?.includes('隐患')) router.push(store.moduleByCode('hazard')?.route || '/hazard/center')
  else router.push('/todo-center')
}
function goApprove(t: any) {
  const mod = store.moduleByCode(t.module)
  if (mod && t.recordId) router.push({ path: mod.route, query: { detailId: String(t.recordId) } })
  else if (mod) router.push(mod.route)
  else router.push('/todo-center')
}
async function saveSchedule() {
  if (!scheduleForm.title) return Message.warning('请输入日程标题')
  saving.value = true
  try {
    await api.addSchedule(scheduleForm)
    Message.success('日程已创建')
    addScheduleVisible.value = false
    Object.assign(scheduleForm, { title: '', category: '会议', owner: '', startAt: '', endAt: '' })
    await load()
  } finally { saving.value = false }
}
onMounted(async () => {
  try {
    const g = await api.orgTree()
    const flat = (arr: any[]): any[] => arr.flatMap(x => [x, ...(x.children ? flat(x.children) : [])])
    ;(store as any)._topGroups = flat(g.data || []).filter((x: any) => x.parentId === 0 || x.parentId === null || !x.parentId)
    if (topGroups.value.length) unitId.value = topGroups.value[0].id
  } catch { }
  await load()
})
</script>
