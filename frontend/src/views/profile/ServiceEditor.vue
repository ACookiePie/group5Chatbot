<script setup>
import { ref, computed } from "vue";
import {
  Search,
  Refresh,
  Close,
  ArrowDown,
  ArrowRight,
} from "@element-plus/icons-vue";
const service = defineModel({ required: true });
const props = defineProps({ catalog: { type: Array, required: true } });
defineEmits(["reload"]);
const query = ref(""),
  pickedQuery = ref(""),
  expanded = ref(service.value.model);
const levels = ["off", "minimal", "low", "medium", "high", "xhigh", "max"];
const limits = [
  {
    key: "contextWindow",
    label: "上下文窗口",
    max: 2147483647,
    values: [8192, 32768, 65536, 131072, 1048576],
  },
  {
    key: "maxTokens",
    label: "最大输出",
    max: 32768,
    values: [1024, 4096, 8192, 16384, 32768],
  },
];
const find = (id) => props.catalog.find((m) => m.name === id);
function init(id) {
  const s = service.value;
  if (!Object.hasOwn(s.options, id))
    s.options[id] = {
      alias: "",
      params: id === s.model ? { ...s.params } : {},
    };
  s.options[id].params ??= {};
}
service.value.models.forEach(init);
function matches(id, text) {
  return [id, find(id)?.label, service.value.options[id]?.alias]
    .join(" ")
    .toLowerCase()
    .includes(text.trim().toLowerCase());
}
const available = computed(() =>
  props.catalog.filter((m) => matches(m.name, query.value)),
);
const picked = computed(() =>
  service.value.models.filter((id) => matches(id, pickedQuery.value)),
);
const count = computed(
  () =>
    available.value.filter((m) => service.value.models.includes(m.name)).length,
);
function toggle(id, on) {
  const s = service.value;
  if (on) {
    if (!s.models.includes(id)) s.models.push(id);
    init(id);
    if (!s.model) s.model = id;
    expanded.value = id;
    pickedQuery.value = "";
  } else {
    s.models = s.models.filter((x) => x !== id);
    delete s.options[id];
    if (s.model === id) s.model = s.models[0] || "";
    if (expanded.value === id) expanded.value = s.model;
  }
}
function toggleVisible(on) {
  for (const m of available.value) toggle(m.name, on);
}
const params = computed(() => service.value.options[expanded.value]?.params);
</script>
<template>
  <div class="editor">
    <div class="credentials">
      <label
        >服务名称<el-input
          v-model="service.name"
          maxlength="80"
          placeholder="例如 DeepSeek"
      /></label>
      <label
        >Base URL<el-input
          v-model.trim="service.baseUrl"
          maxlength="255"
          placeholder="https://api.example.com"
      /></label>
      <label
        >API Key<el-input
          v-model.trim="service.key"
          type="password"
          autocomplete="new-password"
          :placeholder="
            service.mask
              ? service.mask + ' · 地址不变时留空保留'
              : '请输入个人密钥'
          "
      /></label>
    </div>
    <div class="cols">
      <section>
        <div class="bar">
          <el-checkbox
            :model-value="!!count && count === available.length"
            :indeterminate="count > 0 && count < available.length"
            :disabled="!available.length"
            @change="toggleVisible"
            >平台模型</el-checkbox
          >
          <el-button text :icon="Refresh" @click="$emit('reload')"
            >获取列表</el-button
          >
          <el-input
            v-model="query"
            :prefix-icon="Search"
            placeholder="搜索模型 ID"
            clearable
          />
        </div>
        <div class="scroll">
          <el-checkbox
            v-for="m in available"
            :key="m.name"
            class="row"
            :model-value="service.models.includes(m.name)"
            @change="(on) => toggle(m.name, on)"
          >
            <strong>{{ m.name }}</strong><small v-if="m.label !== m.name">{{
              m.label
            }}</small>
          </el-checkbox>
          <el-empty
            v-if="!available.length"
            :image-size="64"
            description="没有可选模型"
          />
        </div>
      </section>
      <section>
        <div class="bar">
          <strong>模型设置 · {{ service.models.length }}</strong>
          <el-input
            v-model="pickedQuery"
            :prefix-icon="Search"
            placeholder="搜索已添加模型"
            clearable
          />
        </div>
        <div class="scroll">
          <el-empty
            v-if="!picked.length"
            :image-size="72"
            :description="
              service.models.length ? '未找到匹配项' : '请从平台列表勾选模型'
            "
          />
          <article v-for="id in picked" :key="id">
            <div class="heading">
              <button
                class="title"
                :aria-expanded="expanded === id"
                @click="expanded = expanded === id ? '' : id"
              >
                <el-icon
                  ><ArrowDown v-if="expanded === id" /><ArrowRight v-else
                /></el-icon>
                {{ service.options[id].alias || id }}
              </button>
              <el-tag v-if="!find(id)" type="danger">已停用</el-tag>
              <el-tag v-else-if="service.model === id">默认</el-tag>
              <el-button v-else text size="small" @click="service.model = id"
                >设为默认</el-button
              >
              <el-button
                text
                circle
                :icon="Close"
                :aria-label="'移除 ' + id"
                @click="toggle(id, false)"
              />
            </div>
            <div v-if="expanded === id && params" class="details">
              <small>{{ id }}</small>
              <label
                >别名<el-input
                  v-model.trim="service.options[id].alias"
                  maxlength="64"
                  placeholder="例如 日常问答"
              /></label>
              <div class="numbers">
                <label v-for="limit in limits" :key="limit.key"
                  >{{ limit.label }}
                  <el-input-number
                    v-model="params[limit.key]"
                    :min="1"
                    :max="limit.max"
                    :precision="0"
                    :controls="false"
                    placeholder="服务默认"
                  />
                  <div class="chips">
                    <button
                      v-for="n in limit.values"
                      :key="n"
                      :class="{ on: params[limit.key] === n }"
                      @click="params[limit.key] = n"
                    >
                      {{ n / 1024 }}K
                    </button>
                  </div>
                </label>
              </div>
              <label
                >思考等级
                <div class="chips">
                  <button
                    v-for="level in [null, ...levels]"
                    :key="level || 'auto'"
                    :class="{ on: (params.reasoningEffort ?? null) === level }"
                    @click="params.reasoningEffort = level"
                  >
                    {{ level || "默认" }}
                  </button>
                </div></label
              >
              <label
                >温度 · 0 – 2<el-input-number
                  v-model="params.temperature"
                  :min="0"
                  :max="2"
                  :step="0.1"
                  :precision="2"
                  placeholder="服务默认"
              /></label>
              <div class="abilities">
                平台能力
                <el-tag :type="find(id)?.vision ? 'success' : 'info'"
                  >图片{{ find(id)?.vision ? "支持" : "未启用" }}</el-tag
                >
                <el-tag :type="find(id)?.tools ? 'success' : 'info'"
                  >工具调用{{ find(id)?.tools ? "支持" : "未启用" }}</el-tag
                >
              </div>
              <small>思考等级需服务商支持。最大输出上限为 32,768 Token。</small>
            </div>
          </article>
        </div>
      </section>
    </div>
  </div>
</template>
<style scoped>
.editor {
  color: var(--ink);
  font-size: 14px;
}
.credentials,
.cols,
.numbers {
  display: grid;
  gap: 14px;
  grid-template-columns: 1fr 1fr;
}
.credentials {
  grid-template-columns: 1fr 1.4fr 1.4fr;
  margin-bottom: 16px;
}
label:not(.el-checkbox) {
  display: grid;
  min-width: 0;
  gap: 7px;
}
section {
  min-width: 0;
  border: 1px solid var(--line);
  border-radius: 14px;
  background: var(--surface-soft);
  padding: 12px;
}
.bar,
.heading,
.abilities,
.title,
.chips {
  display: flex;
  align-items: center;
  gap: 7px;
  flex-wrap: wrap;
}
.bar {
  margin-bottom: 10px;
  min-height: 34px;
}
.bar .el-input {
  max-width: 210px;
  flex: 1;
  min-width: 140px;
  margin-left: auto;
}
.scroll {
  height: clamp(310px, 52vh, 620px);
  overflow: auto;
}
.row {
  width: 100%;
  padding: 12px;
  margin: 0;
  height: auto;
  white-space: normal;
  overflow-wrap: anywhere;
  border-radius: 9px;
}
.row.is-checked,
.row:hover {
  background: var(--primary-pale);
}
small {
  color: var(--muted);
  font-size: 12px;
  overflow-wrap: anywhere;
}
.row small {
  margin-left: 9px;
}
article {
  border-radius: 10px;
  background: var(--surface);
  margin-bottom: 7px;
  border: 1px solid var(--line);
}
.heading {
  padding: 6px 10px;
}
button {
  border: 0;
  background: transparent;
  color: inherit;
  font: inherit;
  cursor: pointer;
}
.title {
  flex: 1;
  text-align: left;
  overflow-wrap: anywhere;
  font-weight: 600;
  padding: 8px 0;
}
.details {
  display: grid;
  gap: 14px;
  padding: 14px;
  border-top: 1px solid var(--line);
}
.el-input-number {
  width: 100%;
}
.chips {
  gap: 3px;
}
.chips button {
  border-radius: 6px;
  background: #edf1ee;
  flex: 1;
  padding: 6px 4px;
  font-size: 12px;
}
.chips .on,
.chips button:hover {
  background: var(--primary);
  color: white;
}
@media (max-width: 900px) {
  .cols,
  .credentials {
    grid-template-columns: 1fr;
  }
  .scroll {
    height: auto;
    max-height: 55vh;
  }
  section:first-child .scroll {
    max-height: 24vh;
  }
}
@media (max-width: 520px) {
  .numbers {
    grid-template-columns: 1fr;
  }
}
</style>
