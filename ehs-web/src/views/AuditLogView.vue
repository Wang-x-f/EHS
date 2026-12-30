<template>
  <div>
    <div class="flex-jcsb-aic mb12">
      <span class="module-title-bold">审计日志 · 操作可追溯</span>
      <a-tag color="arcoblue">记录操作人 / 对象 / 前后值 / 时间 / 入口 · 保留 ≥1 年不可删除</a-tag>
    </div>
    <div class="card-box panel-pad">
      <div class="flex gap8 mb12">
        <a-input-search v-model="keyword" placeholder="操作人 / 对象 / 模块" style="width:260px" allow-clear />
        <a-select v-model="module" placeholder="全部模块" allow-clear style="width:180px" @change="load">
          <a-option v-for="m in keyModules" :key="m.code" :value="m.code">{{ m.name }}</a-option>
        </a-select>
      </div>
      <a-table :data="filtered" :loading="loading" size="small" :pagination="{ pageSize: 15 }">
        <template #columns>
          <a-table-column title="时间" data-index="createTime" :width="160">
            <template #cell="{record}">{{ format(record.createTime) }}</template>
          </a-table-column>
          <a-table-column title="操作人" data-index="operatorName" :width="100" />
          <a-table-column title="模块" data-index="module" :width="140" />
          <a-table-column title="动作" data-index="action" :width="120" />
          <a-table-column title="对象" data-index="target" />
          <a-table-column title="变更前" data-index="beforeJson" :width="140" ellipsis />
          <a-table-column title="变更后" data-index="afterJson" :width="140" ellipsis />
          <a-table-column title="入口" data-index="entry" :width="100" />
        </template>
      </a-table>
    </div>
  </div>
</template>
<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { api } from '@/api'
import { useAppStore } from '@/stores/app'

const store = useAppStore()
const rows = ref<any[]>([])
const loading = ref(false)
const keyword = ref('')
const module = ref('')
const keyModules = computed(() => store.modules.filter((m: any) => ['hazard','permit','certificate','equipment','org-member','visitor','training-online'].includes(m.code)))
const filtered = computed(() => rows.value.filter(r => !keyword.value ||
  [r.operatorName, r.target, r.module, r.action].some((v: any) => String(v || '').includes(keyword.value))))
function format(t: any) { return t ? String(t).replace('T',' ').slice(0,16) : '' }
async function load() {
  loading.value = true
  try { rows.value = (await api.audit(module.value || undefined)).data || [] } finally { loading.value = false }
}
onMounted(load)
</script>
