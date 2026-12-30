<template>
  <div class="screen-page" :style="{ transform: `scale(${scale})` }">
    <div class="screen-head">
      <div class="flex aic gap8"><icon-shield-check :size="28" /> EHS平台 · 集团安全运行数据大屏</div>
      <div class="flex aic gap12" style="font-size:13px;opacity:.85">
        <span>{{ now }}</span>
        <a-tag color="arcoblue" style="font-size:12px">视图 {{ viewIndex + 1 }} / 4 · 30s 轮播</a-tag>
        <a-button size="small" @click="router.push('/dashboard')">返回工作台</a-button>
      </div>
    </div>
    <div class="screen-body">
      <div class="screen-card">
        <div class="screen-title">核心 KPI</div>
        <div style="display:grid;grid-template-columns:repeat(2,1fr);gap:14px;margin-top:16px">
          <div v-for="k in data?.kpi || []" :key="k.name" class="kpi-block">
            <div>{{ k.name }}</div><strong>{{ k.value }}</strong>
          </div>
        </div>
        <div class="screen-title mt16">隐患闭环</div>
        <div style="display:grid;grid-template-columns:repeat(3,1fr);gap:10px;margin-top:10px">
          <div v-for="key in ['待分配','待整改','待审核']" :key="key" class="kpi-block">
            <div>{{ key }}</div><strong>{{ data?.hazardView?.[key] || 0 }}</strong>
          </div>
        </div>
      </div>
      <div class="screen-card">
        <div class="screen-title">{{ views[viewIndex] }}</div>
        <div ref="chartEl" style="height:360px;margin-top:20px"></div>
      </div>
      <div class="screen-card">
        <div class="screen-title">区域风险四色 · 按最高风险着色</div>
        <div style="margin-top:16px">
          <div v-for="r in data?.riskColor || []" :key="r.name" class="flex-jcsb-aic"
            style="padding:14px 12px;margin-bottom:10px;border-radius:6px" :style="{background: r.color + '22', borderLeft: `4px solid ${r.color}`}">
            <span>{{ r.name }}</span><strong style="font-size:22px">{{ r.value }}</strong>
          </div>
        </div>
        <div class="screen-title mt16">设备运行</div>
        <div v-for="d in data?.deviceStatus || []" :key="d.name" class="flex-jcsb-aic" style="padding:8px 0">
          <span>{{ d.name }}</span><strong>{{ d.value }}</strong>
        </div>
      </div>
    </div>
    <div class="screen-foot">访问码鉴权演示 · 4 视图轮播 · 按区域最高风险着色 · 下钻登录态保持</div>
  </div>
</template>
<script setup lang="ts">
import { nextTick, onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import * as echarts from 'echarts'
import { api } from '@/api'

const router = useRouter()
const data = ref<any>(null)
const chartEl = ref()
const viewIndex = ref(0)
const views = ['隐患新增与培训趋势', '风险四色分布', '设备与证书合规态势', '区域风险地图（合成）']
const now = new Date().toLocaleString('zh-CN', { hour12: false })
const scale = ref(1)
let timer: any

function resize() { scale.value = Math.min(window.innerWidth / 1920, window.innerHeight / 1080, 1) }
function render() {
  if (!chartEl.value || !data.value) return
  const chart = echarts.getInstanceByDom(chartEl.value) || echarts.init(chartEl.value)
  const t = data.value.trend
  chart.setOption({
    backgroundColor: 'transparent',
    tooltip: { trigger: 'axis' },
    legend: { data: ['新增隐患', '培训任务'], textStyle: { color: '#C9D6E8' }, top: 0 },
    grid: { left: 48, right: 24, top: 40, bottom: 28 },
    xAxis: { type: 'category', data: t.map((x: any) => x.date), axisLabel: { color: '#8FA8CC' }, axisLine: { lineStyle: { color: '#2A4166' } } },
    yAxis: { type: 'value', axisLabel: { color: '#8FA8CC' }, splitLine: { lineStyle: { color: '#1E3352' } } },
    series: [
      { name: '新增隐患', type: viewIndex.value % 2 ? 'bar' : 'line', smooth: true, data: t.map((x: any) => x.hazard), itemStyle: { color: '#F53F3F' } },
      { name: '培训任务', type: 'line', smooth: true, data: t.map((x: any) => x.training), itemStyle: { color: '#00D6F7' } }
    ]
  }, true)
}
async function load() {
  data.value = (await api.dashboard()).data
  await nextTick(); render()
}
onMounted(() => {
  resize(); window.addEventListener('resize', resize)
  load()
  timer = setInterval(() => { viewIndex.value = (viewIndex.value + 1) % 4; render() }, 20000)
})
onUnmounted(() => { clearInterval(timer); window.removeEventListener('resize', resize) })
</script>
<style scoped>
.screen-page { width:1920px; height:1080px; transform-origin: top left; background: radial-gradient(circle at 50% 0%, #123A7A, #061326 70%);
  color:#E8F2FF; padding:28px 40px; display:flex; flex-direction:column; }
.screen-head { font-size:28px; font-weight:600; display:flex; justify-content:space-between; align-items:center;
  padding-bottom:18px; border-bottom:1px solid rgba(0,214,247,.25); }
.screen-body { flex:1; display:grid; grid-template-columns:1fr 1.5fr 1fr; gap:22px; margin-top:24px; }
.screen-card { background:rgba(14,36,70,.65); border:1px solid rgba(0,214,247,.22); border-radius:10px; padding:22px; }
.screen-title { font-size:17px; font-weight:600; color:#00D6F7; letter-spacing:1px; }
.kpi-block { background:rgba(22,93,255,.14); border:1px solid rgba(0,214,247,.18); border-radius:6px; padding:14px; }
.kpi-block div { font-size:13px; color:#95B3D8; }
.kpi-block strong { font-size:30px; display:block; margin-top:4px; color:#fff; }
.screen-foot { text-align:center; font-size:12px; color:#7E9AC2; padding-top:14px; }
</style>
