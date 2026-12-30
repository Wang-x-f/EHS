<template>
  <div>
    <div class="flex-jcsb-aic mb12">
      <div>
        <span class="module-title-bold">{{ def?.name || '业务模块' }}</span>
        <a-tag v-if="def" size="small" color="arcoblue" style="margin-left:8px">{{ def.domain }}</a-tag>
        <div v-if="def?.description" class="muted" style="font-size:12px;margin-top:4px">{{ def.description }}</div>
      </div>
      <a-space>
        <a-tag v-if="def?.code === 'hazard'" color="green">五态闭环 · 超期升级 T+0/T+1/T+3</a-tag>
        <a-tag v-if="def?.code === 'certificate'" color="orange">OCR 识别结果仅供参考 · 需人工核对</a-tag>
        <a-tag v-if="def?.code === 'ai-hazard-analysis'" color="purple">AI 结果仅供参考，需人工核对事实</a-tag>
        <a-button size="small" @click="router.back()"><template #icon><icon-arrow-left /></template>返回</a-button>
      </a-space>
    </div>

    <AiAssistant v-if="code === 'ai-assistant'" />
    <ModulePage v-else-if="def" :key="code" :module-code="code" />
    <a-result v-else status="404" title="功能未配置 / 禁止访问"
      subtitle="当前角色未配置该菜单，或模块编码不存在（越权路由不会白屏）">
      <template #extra><a-button type="primary" @click="router.push('/dashboard')">返回工作台</a-button></template>
    </a-result>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAppStore } from '@/stores/app'
import ModulePage from '@/components/ModulePage.vue'
import AiAssistant from '@/components/AiAssistant.vue'

const route = useRoute()
const router = useRouter()
const store = useAppStore()
const code = computed(() => store.menuByRoute(route.path)?.item?.code
  || store.modules.find((m: any) => m.route === route.path)?.code || '')
const def = computed(() => store.moduleByCode(code.value))
</script>
