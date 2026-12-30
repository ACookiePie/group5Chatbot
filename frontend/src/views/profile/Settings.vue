<script setup>
import ServiceEditor from "./ServiceEditor.vue";
import { ref, computed, onMounted } from "vue";
import { Search, Plus, Setting, ArrowRight } from "@element-plus/icons-vue";
import { ElMessage, ElMessageBox } from "element-plus";
import ModelSelector from "@/components/ModelSelector.vue";
import request from "@/api/request";
import { fetchSettings, saveSettings, saveTheme } from "@/stores/theme";

const data = ref(),
  models = ref([]),
  search = ref(""),
  saving = ref(false),
  current = ref(null),
  failed = ref(false),
  pruneNotice = ref("");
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
  pruneNotice.value = "";
  data.value = settings;
  reconcileModels();
}
function reconcileModels() {
  if (!data.value) return;
  const names = new Set(models.value.map((m) => m.name));
  const removed = [];
  for (const s of data.value.services) {
    const gone = s.models.filter((id) => !names.has(id));
    if (!gone.length) continue;
    s.models = s.models.filter((id) => names.has(id));
    s.options ??= {};
    for (const id of gone) delete s.options[id];
    if (gone.includes(s.model)) s.model = s.models[0] || "";
    if (!s.models.length) {
      s.enabled = false;
      if (data.value.active === s.id) data.value.active = "";
    }
    removed.push(`${s.name}（${gone.join("、")}）`);
  }
  pruneNotice.value = removed.length
    ? `平台已停用模型 ${removed.join("；")}，无可用模型的服务已停用。请编辑服务并选择可用模型。`
    : "";
}
async function load() {
  failed.value = false;
  try {
    const [settings, catalog] = await Promise.all([
      fetchSettings(),
      request.get("/models"),
    ]);
    models.value = catalog.models || [];
    show(settings);
  } catch {
    failed.value = true;
  }
}
onMounted(load);
function edit(s) {
  current.value = s
    ? {
        ...s,
        key: "",
        models: [...s.models],
        options: JSON.parse(JSON.stringify(s.options || {})),
      }
    : {
        id: crypto.randomUUID?.() ?? Array.from(crypto.getRandomValues(new Uint8Array(16)), b=>b.toString(16).padStart(2,"0")).join(""),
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
    const result = await saveSettings(next);
    show(result);
    ElMessage.success("已保存");
    return true;
  } catch {
    return false;
  } finally {
    saving.value = false;
  }
}
async function changeTheme(theme) {
  if (saving.value) return;
  saving.value = true;
  try {
    const result = await saveTheme(theme);
    data.value = { ...data.value, theme: result.theme };
    ElMessage.success("已保存");
  } catch {
    // 请求层已统一提示错误
  } finally {
    saving.value = false;
  }
}
async function submit() {
  const s = current.value;
  s.name = s.name.trim();
  const disabled = s.models.filter(
    (id) => !models.value.some((m) => m.name === id),
  );
  if (disabled.length)
    return ElMessage.warning(
      "平台已停用模型 " + disabled.join("、") + "，请移除后再保存",
    );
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
  if (existing.value && !existing.value.models.length) s.enabled = true;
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
  <section class="module model-settings" v-loading="saving || (!data && !failed)">
    <header>
      <div>
        <h2>偏好设置</h2>
        <p class="page-description">
          个人偏好：主题、个人 AI 服务与模型参数；未配置个人服务时使用管理员在「平台配置」维护的平台默认配置。
        </p>
      </div>
    </header>
    <el-button v-if="failed" @click="load">重新加载</el-button>
    <template v-if="data">
      <el-alert
        v-if="pruneNotice"
        :title="pruneNotice"
        type="warning"
        :closable="false"
        show-icon
      />
      <el-card shadow="never"
        ><header>
          <strong>主题偏好</strong>
          <el-radio-group :model-value="data.theme" @change="changeTheme">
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
          <el-icon><Setting /></el-icon>个人 AI 服务
        </h2>
        <p class="field-note">
          这里只配置个人覆盖：个人服务的地址、密钥、勾选的平台模型与模型参数。平台模型目录、平台默认模型、平台 Base URL 与平台 API Key 由管理员在「平台配置」维护，此处不能编辑。
        </p>
        <div class="defaults">
          <label
            >默认服务<el-select
              :model-value="data.active || 'platform'"
              @change="
                (id) => save({ ...data, active: id === 'platform' ? '' : id })
              "
            >
              <el-option label="使用平台默认配置" value="platform" />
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
            >AI 服务 <span class="service-count">{{ data.services.length }}</span></strong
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
        <article v-for="s in visible" :key="s.id" class="service-card" :class="{ off: !s.enabled }">
          <button @click="edit(s)">
            <b class="service-avatar">{{ s.name.slice(0, 1).toUpperCase() }}</b>
            <div>
              <strong>{{ s.name }}</strong>
              <el-tag v-if="s.id === data.active" size="small">默认</el-tag>
              <small>{{ s.baseUrl }} · {{ s.models.length }} 个模型</small>
            </div>
          </button>
          <el-switch
            :disabled="!s.models.length"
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
        class="service-dialog"
        @close="current = null"
      >
        <div v-if="current" v-loading="saving">
          <ServiceEditor v-model="current" :catalog="models" />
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
            class="service-delete"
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
