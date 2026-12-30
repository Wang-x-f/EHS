<template>
  <div class="card-box" style="display:flex;flex-direction:column;height:calc(100vh - 190px);min-height:520px">
    <div class="panel-pad flex-jcsb-aic" style="border-bottom:1px solid var(--ehs-border)">
      <div class="flex aic gap8">
        <icon-bulb :size="20" style="color:#165DFF" />
        <div>
          <div style="font-weight:600">智能 AI 助手 · 企业专属数据模型</div>
          <div class="muted" style="font-size:11px">基于企业知识库、法规库与业务台账问答 · 回答仅供参考，请核对原文</div>
        </div>
      </div>
      <a-space>
        <a-tag color="green">模型已就绪</a-tag>
        <a-button size="small" @click="clear">清空对话</a-button>
      </a-space>
    </div>
    <div style="flex:1;overflow-y:auto;padding:20px;background:#FAFBFD">
      <div v-if="!messages.length" style="text-align:center;padding-top:70px">
        <icon-bulb :size="46" style="color:#C9D7F5" />
        <div style="font-size:16px;font-weight:600;margin-top:12px">您好，我是 EHS平台 智能助手</div>
        <div class="muted mt12">可以问我法规条款、隐患整改建议、作业票要求、培训计划等</div>
        <div class="flex gap8 jcc mt16" style="flex-wrap:wrap">
          <a-tag v-for="q in presets" :key="q" color="arcoblue" style="cursor:pointer;padding:6px 12px" @click="ask(q)">{{ q }}</a-tag>
        </div>
      </div>
      <div v-for="(m, i) in messages" :key="i" style="margin-bottom:18px;display:flex" :style="{justifyContent: m.role === 'user' ? 'flex-end' : 'flex-start'}">
        <div :style="{maxWidth:'76%', padding:'12px 16px', borderRadius:'10px',
          background: m.role === 'user' ? '#165DFF' : '#fff', color: m.role === 'user' ? '#fff' : '#1D2129',
          border: m.role === 'user' ? 'none' : '1px solid #E5E8F0', whiteSpace:'pre-wrap', lineHeight:1.7, fontSize:'13px'}">
          <div>{{ m.content }}</div>
          <div v-if="m.citations?.length" style="margin-top:10px;padding-top:8px;border-top:1px dashed #E5E8F0;font-size:11px;color:#86909C">
            引用出处：
            <a-link v-for="c in m.citations" :key="c" @click="goLaw">{{ c }}</a-link>
          </div>
        </div>
      </div>
    </div>
    <div class="panel-pad" style="border-top:1px solid var(--ehs-border)">
      <a-input-search v-model="input" placeholder="请输入问题，例如：重大隐患整改期限如何规定？" size="large"
        :loading="thinking" @search="ask(input)" allow-clear />
      <div class="muted mt12" style="font-size:11px">
        内容安全过滤已开启 · 失败不阻塞业务 · 调用日志与成本统计已埋点 · 结果仅供参考
      </div>
    </div>
  </div>
</template>
<script setup lang="ts">
import { ref } from 'vue'
import { useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { useAppStore } from '@/stores/app'

const router = useRouter()
const store = useAppStore()
const input = ref('')
const thinking = ref(false)
const messages = ref<{ role: 'user' | 'ai'; content: string; citations?: string[] }[]>([])
const presets = ['重大隐患整改期限与升级规则？', '动火作业气体检测为何要求 30 分钟内？', '特种作业证书到期前多久预警？', '如何判定重复隐患？']

function answer(q: string) {
  if (q.includes('重大隐患') || q.includes('升级')) {
    return { content: '依据《安全生产法》第四十一条及平台隐患闭环规则：\n1. 一般隐患应当立即整改；重大隐患需制定治理方案，落实整改措施、责任、资金、时限和预案。\n2. 平台超期升级策略：T+0 提醒整改人本人，T+1 升级至上级负责人，T+3 升级至 EHS 管理员。\n3. 延期申请须填写原因，延期次数纳入统计。',
      citations: ['《中华人民共和国安全生产法》第四十一条', '企业专属《隐患分级管控细则》'] }
  }
  if (q.includes('动火') || q.includes('30 分钟')) {
    return { content: '动火作业与受限空间作业前，气体分析取样时间与动火/作业开始时间间隔不得超过 30 分钟；超过 30 分钟必须重新取样分析。\n作业票申请时系统自动校验检测时间，并逐条确认安全措施，监护人按周期打卡。',
      citations: ['GB 30871-2022《危险化学品企业特殊作业安全规范》'] }
  }
  if (q.includes('证书') || q.includes('预警')) {
    return { content: '平台证书到期分桶为 30 / 15 / 7 天；设备证书过期预警提前 60 天。\n人员证书过期后自动移出可选作业人，设备证书过期自动转「带病运行」并生成工单。OCR 识别结果仅供参考，需人工核对有效期与年审周期。',
      citations: ['《特种作业人员安全技术培训考核管理规定》', '证书管理模块配置规则'] }
  }
  if (q.includes('重复隐患')) {
    return { content: '重复隐患判定规则：同区域、同隐患类型在 90 天内出现 ≥3 次，系统自动标记为「重复隐患」并在隐患智能分析中提示增加专项排查。',
      citations: ['W-HAZ-08 重复隐患分析规则'] }
  }
  return { content: `已检索企业知识库与法规库，关于「${q}」的建议：\n请先核对对应法规原文与现场实际情况；如需进一步分析，可使用「隐患智能分析」「考试诊断」「企业数据分析报告」等场景化工具。\n\n（演示环境返回基于规则的知识库示例答复，接入大模型后由 RAG 生成带出处引用答案）`,
    citations: ['企业安全知识库', '通用法律法规库'] }
}
async function ask(q: string) {
  const text = (q || input.value).trim()
  if (!text) return
  messages.value.push({ role: 'user', content: text })
  input.value = ''
  thinking.value = true
  await new Promise(r => setTimeout(r, 500))
  try {
    const a = answer(text)
    messages.value.push({ role: 'ai', ...a })
  } catch { Message.error('AI 服务暂不可用，已降级为知识库检索') }
  finally { thinking.value = false }
}
function clear() { messages.value = [] }
function goLaw() {
  const m = store.moduleByCode('law-library')
  if (m) router.push(m.route)
}
</script>
