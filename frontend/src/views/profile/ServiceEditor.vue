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
  const p = s.options[id].params;
  if (p.reasoningEffort !== undefined && !levels.includes(p.reasoningEffort))
    delete p.reasoningEffort;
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
const normalizedLevel = computed(() => {
  const value = params.value?.reasoningEffort;
  return typeof value === "string" && levels.includes(value) ? value : null;
});
function setLevel(level) {
  const target = service.value.options[expanded.value]?.params;
  if (!target) return;
  if (level && levels.includes(level)) target.reasoningEffort = level;
  else delete target.reasoningEffort;
}
</script>
<template>
  <div class="service-editor">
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
                <div v-for="limit in limits" :key="limit.key" class="field">
                  <span>{{ limit.label }}</span>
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
                      type="button"
                      :class="{ on: params[limit.key] === n }"
                      @click="params[limit.key] = n"
                    >
                      {{ n / 1024 }}K
                    </button>
                  </div>
                </div>
              </div>
              <small
                >上下文窗口仅用于 2 号接入后的本地历史裁剪，当前只保存参数。</small
              >
              <div class="field">
                <span>思考等级</span>
                <div class="chips" role="radiogroup" aria-label="思考等级">
                  <button
                    v-for="level in [null, ...levels]"
                    :key="level || 'auto'"
                    type="button"
                    role="radio"
                    :aria-checked="normalizedLevel === level"
                    :class="{ on: normalizedLevel === level }"
                    @click="setLevel(level)"
                  >
                    {{ level || "默认" }}
                  </button>
                </div>
              </div>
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
