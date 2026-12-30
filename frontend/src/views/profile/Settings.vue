<script setup>
import { computed, onMounted, ref } from "vue";
import { Search } from "@element-plus/icons-vue";
import { ElMessage } from "element-plus";
import ModelSelector from "@/components/ModelSelector.vue";
import request from "@/api/request";
import { fetchSettings, saveSettings, saveTheme } from "@/stores/theme";

const data = ref(null),
  models = ref([]),
  selected = ref([]),
  defaultModel = ref(""),
  query = ref(""),
  saving = ref(false),
  failed = ref(false),
  pruneNotice = ref(""),
  dirty = ref(false);

const available = computed(() => {
  const q = query.value.trim().toLowerCase();
  return models.value.filter((m) =>
    `${m.name} ${m.label || ""} ${m.alias || ""}`.toLowerCase().includes(q),
  );
});
const choices = computed(() =>
  models.value.filter((m) => selected.value.includes(m.name)),
);
const label = (m) => m.alias || m.label || m.name;

function show(settings, catalog) {
  data.value = settings;
  models.value = catalog;
  const names = new Set(catalog.map((m) => m.name));
  const service =
    settings.services.find((s) => s.id === settings.active) ||
    settings.services[0] ||
    null;
  const kept = (service?.models || []).filter((id) => names.has(id));
  const gone = (service?.models || []).filter((id) => !names.has(id));
  selected.value = kept;
  defaultModel.value = kept.includes(service?.model) ? service.model : kept[0] || "";
  dirty.value = false;
  pruneNotice.value = gone.length
    ? `平台已停用模型 ${gone.join("、")}，已从个人勾选移除。`
    : "";
}

async function load() {
  failed.value = false;
  try {
    const [settings, catalog] = await Promise.all([
      fetchSettings(),
      request.get("/models/catalog"),
    ]);
    show(settings, catalog.models || []);
  } catch {
    failed.value = true;
  }
}
onMounted(load);

function payload(nextSelected, nextDefault) {
  const modelsList = models.value
    .filter((m) => nextSelected.includes(m.name))
    .map((m) => m.name);
  if (!modelsList.length) {
    return { ...data.value, active: "", services: [] };
  }
  const model = modelsList.includes(nextDefault) ? nextDefault : modelsList[0];
  return {
    ...data.value,
    active: "default",
    services: [
      {
        id: "default",
        name: "个人模型选择",
        baseUrl: "",
        enabled: true,
        key: "",
        mask: "",
        model,
        models: modelsList,
        params: null,
        options: {},
      },
    ],
  };
}

async function persist() {
  if (saving.value) return;
  saving.value = true;
  try {
    const result = await saveSettings(payload(selected.value, defaultModel.value));
    show(result, models.value);
    dirty.value = false;
    ElMessage.success("已保存");
  } catch {
    // 请求层已统一提示错误
  } finally {
    saving.value = false;
  }
}

function toggle(name, on) {
  const next = new Set(selected.value);
  if (on) next.add(name);
  else next.delete(name);
  selected.value = [...next];
  if (!next.has(defaultModel.value)) defaultModel.value = selected.value[0] || "";
  dirty.value = true;
}

function chooseModel(value) {
  defaultModel.value = value;
  dirty.value = true;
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
</script>
<template>
  <section class="module model-settings" v-loading="saving || (!data && !failed)">
    <header>
      <div>
        <h2>偏好设置</h2>
        <p class="page-description">
          主题与个人模型选择：直接勾选要使用的平台已启用模型即可，模型地址、密钥与参数由管理员在「平台配置」统一维护。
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
            <el-radio-button v-for="(text, k) in { system: '跟随系统', light: '浅色', dark: '深色' }" :key="k" :value="k">{{ text }}</el-radio-button>
          </el-radio-group>
        </header></el-card
      >
      <section class="panel">
        <header>
          <h2>个人模型选择</h2>
          <el-button
            type="primary"
            :loading="saving"
            :disabled="!dirty"
            @click="persist"
            >保存选择</el-button
          >
        </header>
        <p class="field-note">
          只勾选要使用的平台已启用模型；未勾选任何模型时，AI 对话将提示没有可用模型，不会回退到全部目录。勾选后点击“保存选择”生效。
        </p>
        <div class="defaults">
          <label v-if="choices.length"
            >默认模型<ModelSelector
              :model-value="defaultModel"
              :models="choices"
              @update:model-value="chooseModel"
          /></label>
          <div v-else class="field-note">还没有勾选模型，请在下方勾选。</div>
        </div>
        <div class="service-editor">
          <div class="bar">
            <strong>平台已启用模型 · 已选 {{ selected.length }}</strong>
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
              :model-value="selected.includes(m.name)"
              :disabled="saving"
              @change="(on) => toggle(m.name, on)"
            >
              <strong>{{ label(m) }}</strong
              ><small v-if="label(m) !== m.name">{{ m.name }}</small>
            </el-checkbox>
          </div>
        </div>
      </section>
    </template>
  </section>
</template>