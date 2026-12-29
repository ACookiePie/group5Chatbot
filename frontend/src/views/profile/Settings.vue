<script setup>
import ServiceEditor from "./ServiceEditor.vue";
import { ref, computed, onMounted } from "vue";
import { Search, Plus, Setting, ArrowRight } from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox } from "element-plus";
import ModelSelector from "@/components/ModelSelector.vue";
import request from "@/api/request";
import { applyTheme } from "@/stores/settings";

const data = ref(),
  models = ref([]),
  search = ref(""),
  saving = ref(false),
  current = ref(null),
  failed = ref(false);
const active = computed(() =>
  data.value?.services.find((s) => s.id === data.value.active),
);
const existing = computed(() =>
  data.value?.services.find((s) => s.id === current.value?.id),
);
const choices = (s) =>
  models.value
    .filter((m) => s.models.includes(m.name))
    .map((m) => ({
      ...m,
      label: s.options?.[m.name]?.alias || m.label || m.name,
    }));
const visible = computed(() =>
  data.value.services.filter((s) =>
    [s.name, s.baseUrl, ...s.models]
      .join(" ")
      .toLowerCase()
      .includes(search.value.trim().toLowerCase()),
  ),
);
function show(settings) {
  for (const s of settings.services) s.models ??= s.model ? [s.model] : [];
  data.value = settings;
  applyTheme(settings.theme);
}
async function load() {
  failed.value = false;
  try {
    const [settings, catalog] = await Promise.all([
      request.get("/settings"),
      request.get("/models"),
    ]);
    models.value = catalog.models || [];
    show(settings);
  } catch {
    failed.value = true;
  }
}
onMounted(load);
async function refreshModels() {
  models.value = (await request.get("/models")).models || [];
  ElMessage.success("已更新平台模型列表");
}
function edit(s) {
  current.value = s
    ? {
        ...s,
        key: "",
        models: [...s.models],
        options: JSON.parse(JSON.stringify(s.options || {})),
      }
    : {
        id: crypto.randomUUID(),
        name: "",
        baseUrl: "",
        enabled: true,
        key: "",
        model: "",
        models: [],
        options: {},
      };
}
async function save(next) {
  if (saving.value) return false;
  saving.value = true;
  try {
    const result = await request.put("/settings", next);
    show(result);
    ElMessage.success("已保存");
    return true;
  } catch {
    return false;
  } finally {
    saving.value = false;
  }
}
async function submit() {
  const s = current.value;
  s.name = s.name.trim();
  if (s.models.length !== choices(s).length)
    return ElMessage.warning("请移除平台已停用的模型");
  for (const id of s.models) {
    const p = s.options[id]?.params;
    if (p?.contextWindow && p.maxTokens > p.contextWindow)
      return ElMessage.warning(id + " 的最大输出不能超过上下文窗口");
  }
  s.params = s.options[s.model]?.params || null;
  if (!s.name || !s.baseUrl.startsWith("https://"))
    return ElMessage.warning("请填写服务名称和 HTTPS 地址");
  if (!s.key.trim() && s.baseUrl !== existing.value?.baseUrl)
    return ElMessage.warning("新增服务或更换地址时请填写 API Key");
  if (!choices(s).some((m) => m.name === s.model))
    return ElMessage.warning("请选择关联模型和默认模型");
  const services = existing.value
    ? data.value.services.map((v) => (v.id === s.id ? s : v))
    : [...data.value.services, s];
  if (await save({ ...data.value, services })) {
    current.value = null;
    search.value = "";
  }
}
async function change(s, remove = false) {
  const fallback = s.id === data.value.active;
  if (remove || fallback) {
    const msg =
      (remove ? "删除服务及其密钥" : "停用默认服务") +
      "「" +
      s.name +
      "」？" +
      (fallback ? "将恢复平台默认配置。" : "");
    if (
      !(await ElMessageBox.confirm(msg, "确认操作", {
        confirmButtonText: "确定",
        cancelButtonText: "取消",
      }).catch(() => false))
    )
      return;
  }
  const services = remove
    ? data.value.services.filter((v) => v.id !== s.id)
    : data.value.services.map((v) =>
        v.id === s.id ? { ...v, enabled: !v.enabled } : v,
      );
  if (
    (await save({
      ...data.value,
      services,
      active: fallback ? "" : data.value.active,
    })) &&
    remove
  )
    current.value = null;
}
function choose(model) {
  save({
    ...data.value,
    services: data.value.services.map((s) =>
      s.id === data.value.active ? { ...s, model } : s,
    ),
  });
}
</script>
<template>
  <section class="module" v-loading="saving || (!data && !failed)">
    <header><h2>偏好设置</h2></header>
    <el-button v-if="failed" @click="load">重新加载</el-button>
    <template v-if="data">
      <el-card shadow="never"
        ><header>
          <strong>主题偏好</strong>
          <el-radio-group
            :model-value="data.theme"
            @change="(theme) => save({ ...data, theme })"
          >
            <el-radio-button
              v-for="(label, k) in {
                system: '跟随系统',
                light: '浅色',
                dark: '深色',
              }"
              :key="k"
              :value="k"
              >{{ label }}</el-radio-button
            >
          </el-radio-group>
        </header></el-card
      >
      <section class="panel">
        <h2>
          <el-icon><Setting /></el-icon>模型配置
        </h2>
        <div class="defaults">
          <label
            >默认服务<el-select
              :model-value="data.active || 'platform'"
              @change="
                (id) => save({ ...data, active: id === 'platform' ? '' : id })
              "
            >
              <el-option label="平台默认配置" value="platform" />
              <el-option
                v-for="s in data.services"
                :key="s.id"
                :value="s.id"
                :label="s.name"
                :disabled="!s.enabled || !choices(s).length"
              /> </el-select
          ></label>
          <label v-if="active"
            >默认模型<ModelSelector
              :model-value="active.model"
              :models="choices(active)"
              @update:model-value="choose"
          /></label>
        </div>
        <header>
          <strong
            >AI 服务 <span>{{ data.services.length }}</span></strong
          >
          <el-input
            v-model="search"
            class="search"
            clearable
            :prefix-icon="Search"
            placeholder="搜索名称、地址或模型"
          />
          <el-button type="primary" :icon="Plus" @click="edit()"
            >添加服务</el-button
          >
        </header>
        <el-empty
          v-if="!visible.length"
          :image-size="80"
          :description="
            data.services.length
              ? '没有匹配的服务'
              : '当前使用平台配置，可添加个人 AI 服务'
          "
        />
        <article v-for="s in visible" :key="s.id" :class="{ off: !s.enabled }">
          <button @click="edit(s)">
            <b>{{ s.name.slice(0, 1).toUpperCase() }}</b>
            <div>
              <strong>{{ s.name }}</strong>
              <el-tag v-if="s.id === data.active" size="small">默认</el-tag>
              <small>{{ s.baseUrl }} · {{ s.models.length }} 个模型</small>
            </div>
          </button>
          <el-switch
            :model-value="s.enabled"
            :aria-label="'启用' + s.name"
            @change="change(s)"
          />
          <el-button
            text
            :icon="ArrowRight"
            :aria-label="'编辑' + s.name"
            @click="edit(s)"
          />
        </article>
      </section>
      <el-dialog
        :model-value="!!current"
        :title="existing ? '编辑 AI 服务' : '添加 AI 服务'"
        width="min(96vw,1140px)"
        top="4vh"
        destroy-on-close
        :close-on-click-modal="false"
        @close="current = null"
      >
        <div v-if="current" v-loading="saving">
          <ServiceEditor
            v-model="current"
            :catalog="models"
            @reload="refreshModels"
          />
          <el-alert
            v-if="!models.length"
            type="warning"
            :closable="false"
            title="平台尚未启用模型，暂时无法配置个人服务"
          />
        </div>
        <template #footer
          ><el-button
            v-if="existing"
            type="danger"
            text
            style="float: left"
            :disabled="saving"
            @click="change(current, true)"
            >删除服务</el-button
          >
          <el-button :disabled="saving" @click="current = null">取消</el-button>
          <el-button type="primary" :loading="saving" @click="submit"
            >保存服务</el-button
          ></template
        >
      </el-dialog>
    </template>
  </section>
</template>
<style scoped>
.panel {
  background: var(--surface);
  padding: clamp(16px, 3vw, 32px);
  border: 1px solid var(--line);
  border-radius: 18px;
}
h2,
.defaults,
article,
article button:first-child {
  display: flex;
  align-items: center;
  gap: 16px;
}
h2 .el-icon,
b,
span {
  border-radius: 12px;
  padding: 10px;
  background: var(--primary-pale);
  color: var(--primary);
  box-sizing: content-box;
}
span {
  font-size: 13px;
  padding: 3px 8px;
}
.defaults {
  margin: 24px 0;
  flex-wrap: wrap;
  padding-bottom: 22px;
  border-bottom: 1px solid var(--line);
}
.defaults label {
  display: grid;
  gap: 8px;
  font-size: 14px;
  flex: 1;
  min-width: 180px;
}
.defaults :deep(.el-select) {
  width: 100% !important;
}
.search {
  max-width: 260px;
  margin-left: auto;
  flex: 1;
  min-width: 145px;
}
article {
  margin-top: 14px;
  background: var(--surface-soft);
  border-radius: 16px;
  padding: 4px 12px;
  gap: 8px;
}
article:hover {
  box-shadow: inset 0 0 0 1px var(--line-strong);
}
article button:first-child {
  background: none;
  border: 0;
  padding: 14px 4px;
  cursor: pointer;
  flex: 1;
  text-align: left;
  color: var(--ink);
  min-width: 0;
  overflow-wrap: anywhere;
  font-size: 16px;
}
b {
  min-width: 24px;
  text-align: center;
  font-size: 19px;
}
small {
  display: block;
  margin-top: 6px;
  color: var(--ink-soft);
}
.off button:first-child {
  opacity: 0.6;
}
</style>
