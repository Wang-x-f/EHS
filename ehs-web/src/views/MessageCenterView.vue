<template>
  <div>
    <div class="flex-jcsb-aic mb12">
      <span class="module-title-bold">消息中心 · 站内消息与通知公告</span>
      <a-space>
        <a-button size="small" @click="markAll"><template #icon><icon-check /></template>全部标为已读</a-button>
        <a-button size="small" @click="load"><template #icon><icon-refresh /></template>刷新</a-button>
      </a-space>
    </div>
    <div class="card-box panel-pad">
      <a-tabs v-model:active-key="tab">
        <a-tab-pane key="inbox" title="站内消息" />
        <a-tab-pane key="notice" title="通知公告" />
      </a-tabs>
      <a-list :data="list" :loading="loading" size="small">
        <template #item="{ item }">
          <a-list-item style="padding:12px 8px;border-bottom:1px solid #F0F2F5">
            <div class="flex-jcsb-aic" style="width:100%">
              <div class="flex aic gap8" style="min-width:0">
                <span v-if="!item.readFlag" style="width:7px;height:7px;border-radius:50%;background:#F53F3F;flex-shrink:0"></span>
                <div>
                  <div style="font-weight:600">
                    <StatusTag :value="item.type" size="small" /> {{ item.title }}
                  </div>
                  <div class="muted" style="font-size:12px;margin-top:4px">{{ item.content }}</div>
                  <div class="muted" style="font-size:11px;margin-top:4px">{{ format(item.createTime) }} · {{ item.channel }}触达</div>
                </div>
              </div>
              <a-space>
                <a-button v-if="!item.readFlag" size="mini" @click="markOne(item)">标为已读</a-button>
                <a-button v-if="item.link && !item.handled" size="mini" type="primary" @click="goLink(item)">去处理</a-button>
                <a-tag v-else-if="item.link && item.handled" size="small" color="gray">已处理</a-tag>
              </a-space>
            </div>
          </a-list-item>
        </template>
      </a-list>
    </div>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { Message } from '@arco-design/web-vue'
import { api } from '@/api'
import { useAppStore } from '@/stores/app'
import StatusTag from '@/components/StatusTag.vue'

const router = useRouter()
const store = useAppStore()
const rows = ref<any[]>([])
const loading = ref(false)
const tab = ref('inbox')
const list = computed(() => tab.value === 'inbox' ? rows.value : rows.value.filter(r => r.title?.includes('公告') || r.type === '通知公告'))

async function load() {
  loading.value = true
  try {
    rows.value = (await api.messages()).data || []
    store.refreshUnread()
  } finally { loading.value = false }
}
function format(t: any) { return t ? String(t).replace('T', ' ').slice(0, 16) : '' }
async function markOne(m: any) { await api.readMessages([m.id]); await load() }
async function markAll() { await api.readMessages(); Message.success('已全部标为已读'); await load() }
async function goLink(m: any) {
  if (!m.readFlag) { try { await api.readMessages([m.id]) } catch { } }
  const route = String(m.link || '')
  const code = route.split('/')[1]
  const mod = store.moduleByCode(code)
  if (mod) router.push(mod.route)
  else router.push('/todo-center')
  store.refreshUnread()
}
onMounted(load)
</script>
