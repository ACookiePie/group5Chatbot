<template>
  <el-select
    :model-value="modelValue"
    class="full-width"
    filterable
    remote
    clearable
    reserve-keyword
    :remote-method="search"
    :loading="loading"
    placeholder="输入姓名或手机号搜索会员"
    @update:model-value="onChange"
    @focus="onFocus"
  >
    <el-option
      v-for="item in options"
      :key="item.id"
      :label="optionLabel(item)"
      :value="item.id"
    />
  </el-select>
</template>

<script setup>
import { onMounted, ref, watch } from 'vue'
import { getMemberOptions } from '@/api/member'

const props = defineProps({
  modelValue: { type: [Number, String], default: undefined },
  initialName: { type: String, default: '' },
  initialPhoneMasked: { type: String, default: '' },
  initialLevel: { type: String, default: '' },
})
const emit = defineEmits(['update:modelValue'])

const options = ref([])
const loading = ref(false)
let requestSeq = 0

function optionLabel(item) {
  const meta = [item.phoneMasked, item.level].filter(Boolean).join(' · ')
  return meta ? `${item.name}（${meta}）` : item.name
}

function ensureSelectedOption() {
  if (props.modelValue === undefined || props.modelValue === null || props.modelValue === '') return
  const exists = options.value.some((item) => item.id === props.modelValue)
  if (!exists && props.initialName) {
    options.value = [
      {
        id: props.modelValue,
        name: props.initialName,
        phoneMasked: props.initialPhoneMasked,
        level: props.initialLevel,
      },
      ...options.value,
    ]
  }
}

async function search(keyword = '') {
  const seq = ++requestSeq
  loading.value = true
  try {
    const list = await getMemberOptions({ keyword: keyword.trim() || undefined, limit: 20 })
    if (seq === requestSeq) {
      options.value = Array.isArray(list) ? list : []
      ensureSelectedOption()
    }
  } catch {
    if (seq === requestSeq) {
      options.value = []
      ensureSelectedOption()
    }
  } finally {
    if (seq === requestSeq) loading.value = false
  }
}

function onFocus() {
  if (!options.value.length) search('')
}

function onChange(value) {
  emit('update:modelValue', value)
}

watch(
  () => [props.modelValue, props.initialName],
  () => ensureSelectedOption(),
)

onMounted(() => {
  ensureSelectedOption()
  search('')
})
</script>
