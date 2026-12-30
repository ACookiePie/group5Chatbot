<script setup>
import { computed, ref } from "vue";
import { Search } from "@element-plus/icons-vue";
const service = defineModel({ required: true });
const props = defineProps({ catalog: { type: Array, required: true } });
const query = ref("");
const available = computed(() =>
  props.catalog.filter((m) =>
    [m.name, m.label, m.alias]
      .join(" ")
      .toLowerCase()
      .includes(query.value.trim().toLowerCase()),
  ),
);
const selected = computed(() =>
  props.catalog.filter((m) => service.value.models.includes(m.name)),
);
function label(m) {
  return m.alias || m.label || m.name;
}
function toggle(id, on) {
  const s = service.value;
  const set = new Set(s.models || []);
  if (on) set.add(id);
  else set.delete(id);
  s.models = [...set];
  if (!s.model || !s.models.includes(s.model)) s.model = s.models[0] || "";
}
</script>
<template>
  <div class="service-editor">
    <div class="credentials single">
      <label
        >配置名称<el-input
          v-model="service.name"
          maxlength="80"
          placeholder="例如 日常问答"
      /></label>
    </div>
    <p class="field-note">
      地址、密钥与模型参数统一使用管理员在「平台配置」维护的内容，这里只需勾选要使用的平台已启用模型。
    </p>
    <label class="field"
      >默认模型<el-select
        v-model="service.model"
        :disabled="!selected.length"
        class="full-width"
        placeholder="请先勾选平台已启用模型"
      >
        <el-option
          v-for="m in selected"
          :key="m.name"
          :label="label(m)"
          :value="m.name"
        /> </el-select
    ></label>
    <section>
      <div class="bar">
        <strong>平台已启用模型 · 已选 {{ service.models.length }}</strong>
        <el-input
          v-model="query"
          :prefix-icon="Search"
          placeholder="搜索模型名或显示名"
          clearable
        />
      </div>
      <div class="scroll">
        <el-empty
          v-if="!available.length"
          :image-size="64"
          description="平台暂未启用任何模型，请联系管理员在平台配置中添加"
        />
        <el-checkbox
          v-for="m in available"
          :key="m.name"
          class="row"
          :model-value="service.models.includes(m.name)"
          @change="(on) => toggle(m.name, on)"
        >
          <strong>{{ label(m) }}</strong
          ><small v-if="label(m) !== m.name">{{ m.name }}</small>
        </el-checkbox>
      </div>
    </section>
  </div>
</template>