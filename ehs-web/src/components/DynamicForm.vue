<template>
  <a-form :model="model" layout="vertical" ref="formRef" @submit-success="emit('submit', model)">
    <a-row :gutter="16">
      <a-col v-for="f in visibleFields" :key="f.key" :span="['textarea','image','signature'].includes(f.type) ? 24 : 12">
        <a-form-item :field="f.key" :label="f.label"
          :rules="f.required ? [{ required: true, message: `请输入或选择${f.label}` }] : []">
          <a-input-number v-if="f.type === 'number'" v-model="model[f.key]" style="width:100%" :min="0" placeholder="请输入数值" />
          <a-select v-else-if="f.type === 'select' || f.type === 'tree'" v-model="model[f.key]"
            :options="optionsFor(f)" allow-clear :placeholder="`请选择${f.label}`" />
          <a-date-picker v-else-if="f.type === 'date'" v-model="model[f.key]" style="width:100%" show-time format="YYYY-MM-DD HH:mm" />
          <a-switch v-else-if="f.type === 'switch'" v-model="model[f.key]" />
          <a-textarea v-else-if="f.type === 'textarea'" v-model="model[f.key]" :auto-size="{ minRows: 3, maxRows: 6 }" placeholder="请输入..." />
          <a-input v-else-if="f.type === 'image' || f.type === 'signature'" v-model="model[f.key]" :placeholder="f.type === 'signature' ? '签名图片地址或手写签名数据' : '图片 URL / 上传地址'" allow-clear />
          <a-color-picker v-else-if="f.type === 'color'" v-model="model[f.key]" />
          <a-input v-else v-model="model[f.key]" :placeholder="`请输入${f.label}`" allow-clear />
        </a-form-item>
      </a-col>
    </a-row>
    <div class="flex-jcsb-aic" style="margin-top:16px;justify-content:flex-end">
      <a-space>
        <a-button @click="emit('cancel')">取消</a-button>
        <a-button type="primary" html-type="submit" :loading="submitting">保存并提交</a-button>
      </a-space>
    </div>
  </a-form>
</template>

<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useAppStore } from '@/stores/app'
const props = defineProps<{ fields: any[]; initial?: any; submitting?: boolean }>()
const emit = defineEmits(['submit', 'cancel'])
const store = useAppStore()
const formRef = ref()
const model = reactive<Record<string, any>>({})

const AREAS = ['A区生产车间', 'B区危化品仓库', 'C区办公楼', 'D区动力站', 'E区罐区', '厂区公共区域']
const GROUPS = ['EHS平台', '安环部', '生产运营中心', '第一生产车间', '甲班', '第二生产车间', '设备动力部', '仓储物流部', '行政人事部']

function reset() {
  Object.keys(model).forEach(k => delete model[k])
  if (props.initial) Object.assign(model, JSON.parse(JSON.stringify(props.initial)))
}
watch(() => props.initial, reset, { immediate: true, deep: true })

const visibleFields = computed(() => props.fields.filter(f => {
  if (!f.condition) return true
  const [key, expected] = f.condition.split('=')
  return String(model[key]) === expected
}))

function optionsFor(f: any) {
  const opts = f.options || []
  let list = opts.map((v: any) => ({ label: String(v), value: String(v) }))
  if (f.key === 'area') list = AREAS.map(v => ({ label: v, value: v }))
  if (f.key === 'groupId' || f.key === 'parentName') list = GROUPS.map(v => ({ label: v, value: v, groupName: v }))
  if (f.key === 'status' && !list.length) {
    const mod = store.modules.find((m: any) => m.formFields?.some((x: any) => x.key === f.key))
    list = (mod?.statusTabs || []).map((v: string) => ({ label: v, value: v }))
  }
  return list
}

defineExpose({ validate: () => formRef.value?.validate(), model })
</script>
