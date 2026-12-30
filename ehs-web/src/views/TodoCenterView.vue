<template>
  <div>
    <div class="flex-jcsb-aic mb12">
      <span class="module-title-bold">待办事项 · 全局待办中心</span>
      <a-space>
        <a-tag color="orange">超时高亮 · 支持批量处理</a-tag>
        <a-button size="small" @click="load"><template #icon><icon-refresh /></template>刷新</a-button>
      </a-space>
    </div>
    <div class="card-box">
      <div class="list-toolbar" style="border:none;border-bottom:1px solid var(--ehs-border)">
        <a-input-search v-model="keyword" placeholder="搜索待办标题 / 类型" style="width:260px" allow-clear />
        <div style="flex:1"></div>
        <a-button type="primary" :disabled="!selected.length" @click="batchHandle">批量标记已处理（{{ selected.length }}）</a-button>
      </div>
      <a-table :data="filtered" :loading="loading" row-key="id" size="small"
        :row-selection="{ selectedRowKeys: selected }" @selection-change="selected = $event as number[]">
        <template #columns>
          <a-table-column title="待办事项" data-index="title" />
          <a-table-column title="类型" data-index="type" :width="120">
            <template #cell="{ record }"><StatusTag :value="record.type" /></template>
          </a-table-column>
          <a-table-column title="所属模块" data-index="module" :width="140" />
          <a-table-column title="处理人" data-index="assigneeName" :width="100" />
          <a-table-column title="优先级" data-index="priority" :width="90">
            <template #cell="{ record }"><StatusTag :value="record.priority" type="priority" /></template>
          </a-table-column>
          <a-table-column title="截止日期" data-index="dueDate" :width="120">
            <template #cell="{ record }"><span :class="{'overdue-badge': record.dueDate && record.dueDate < today}">{{ record.dueDate }}</span></template>
          </a-table-column>
          <a-table-column title="操作" :width="140">
            <template #cell="{ record }">
              <a-space :size="6">
                <a-button size="mini" type="primary" @click="openRecord(record)">去审批</a-button>
                <a-link @click="openRecord(record)">查看单据</a-link>
              </a-space>
            </template>
          </a-table-column>
        </template>
      </a-table>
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
const keyword = ref('')
const selected = ref<number[]>([])
const today = new Date().toISOString().slice(0, 10)
const filtered = computed(() => rows.value.filter(r => !keyword.value || r.title?.includes(keyword.value)))

async function load() {
  loading.value = true
  try {
    const res = await api.todos()
    rows.value = (res.data || []).filter((t: any) => t.status === '待处理')
    store.unread = rows.value.length
  } finally { loading.value = false }
}
async function handle(ids: number[]) {
  for (const id of ids) await api.handleTodo(id)
  Message.success(`已标记 ${ids.length} 条待办为已处理（单据审批状态未变更）`)
  selected.value = []
  await load()
}
function batchHandle() { handle(selected.value) }
function openRecord(t: any) {
  const mod = store.moduleByCode(t.module)
  if (mod && t.recordId) {
    router.push({ path: mod.route, query: { detailId: String(t.recordId) } })
  } else if (mod) {
    router.push(mod.route)
  } else {
    router.push('/todo-center')
  }
}
onMounted(load)
</script>
