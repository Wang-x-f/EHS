<template>
  <span class="status-tag" :style="{ color: color, backgroundColor: bg }">
    <span v-if="dot" style="width:5px;height:5px;border-radius:50%;background:currentColor;display:inline-block"></span>
    {{ value || '-' }}
  </span>
</template>
<script setup lang="ts">
import { computed } from 'vue'
import { useAppStore } from '@/stores/app'
const props = withDefaults(defineProps<{ value?: string; type?: 'status' | 'level' | 'priority'; dot?: boolean }>(),
  { type: 'status', dot: false })
const store = useAppStore()
const PALETTE: Record<string, string> = {
  '待分配': '#FF7D00', '待整改': '#F53F3F', '待审核': '#165DFF', '审核通过': '#00B42A', '无需整改': '#86909C',
  '重大': '#F53F3F', '较大': '#FF7D00', '一般': '#165DFF', '低风险': '#00B42A',
  '正常运行': '#00B42A', '带病运行': '#F53F3F', '停机待修': '#FF7D00', '停用': '#86909C', '报废': '#86909C',
  '生效中': '#00B42A', '年审预警': '#FFC72C', '有效期预警': '#FF7D00', '已失效': '#F53F3F', '永久': '#00B42A',
  '待审批': '#FF7D00', '待作业': '#165DFF', '作业中': '#722ED1', '待验收': '#14C9C9', '已关闭': '#86909C', '已终止': '#86909C',
  '草稿': '#86909C', '未开始': '#86909C', '进行中': '#165DFF', '已完成': '#00B42A', '已结束': '#86909C',
  '已过期': '#F53F3F', '待签署': '#FF7D00', '签署中': '#165DFF', '已发布': '#00B42A', '在职': '#00B42A',
  '离职': '#86909C', '冻结': '#F53F3F', '待处理': '#FF7D00', '已处理': '#00B42A', '达标': '#00B42A',
  '超标': '#F53F3F', '生成中': '#165DFF', '已生成': '#00B42A', '生成失败': '#F53F3F', '启用': '#00B42A',
  '未读': '#165DFF', '已读': '#86909C', '紧急': '#F53F3F', '高': '#FF7D00', '普通': '#165DFF', '低': '#86909C'
}
const color = computed(() => {
  const dicts = store.dicts?.[props.type] || []
  const hit: any = dicts.find((d: any) => d.code === props.value || d.label === props.value)
  return hit?.color || PALETTE[props.value || ''] || '#4E5969'
})
const bg = computed(() => `${color.value}16`)
</script>
