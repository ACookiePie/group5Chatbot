<script setup>
import { computed, ref, watch } from "vue";
import { useRoute } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import Papa from "papaparse";
import request from "@/api/request";
import { useAuthStore } from "@/stores/auth";
import AnnouncementCard from "@/components/AnnouncementCard.vue";
import KnowledgeRefCard from "@/components/KnowledgeRefCard.vue";
const route = useRoute(),
  auth = useAuthStore();
const herb = computed(() => route.path === "/knowledge");
const endpoint = computed(() => (auth.isAdmin ? "/admin" : "") + route.path);
const rows = ref([]),
  edit = ref(null),
  page = ref(1),
  search = ref(""),
  category = ref(""),
  tag = ref(""),
  preview = ref([]),
  busy = ref(false);
const view = ref(null);
const fields = {
  name: "名称",
  alias: "别名",
  category: "分类",
  nature: "性味",
  meridian: "归经",
  effects: "功效",
  notes: "注意事项",
  contraindication: "禁忌",
  source: "出处",
  tags: "标签",
};
const categories = computed(() => [
  ...new Set([
    "解表药",
    "清热药",
    "补虚药",
    "理气药",
    "活血化瘀药",
    "祛风湿药",
    "利水渗湿药",
    "化痰止咳平喘药",
    "安神药",
    "其他",
    ...rows.value.map((x) => x.category).filter(Boolean),
  ]),
]);
const filtered = computed(() =>
  rows.value.filter(
    (r) =>
      (herb.value ? [r.name, r.alias, r.tags] : [r.title, r.content]).some(
        (x) => String(x || "").includes(search.value),
      ) &&
      (!category.value || r.category === category.value) &&
      (!tag.value || (r.tags || "").split("|").includes(tag.value)),
  ),
);
watch([search, category, tag], () => (page.value = 1));
const failed = ref(false)
let version = 0
async function load() {
  const seq = ++version
  failed.value=false
  const url = endpoint.value;
  const result = await request.get(url).catch(()=>null);
  if (seq !== version) return
  if (!result) { failed.value=true; return }
  if (url !== endpoint.value) return;
  rows.value = result.map((r) => ({
    ...r,
    status: !!r.status,
    pinned: !!r.pinned,
  }));
  page.value = Math.min(page.value, Math.ceil(rows.value.length / 10) || 1);
}
watch(
  endpoint,
  () => {
    rows.value = [];
    edit.value = null;
    preview.value = [];
    category.value = tag.value = search.value = "";
    load();
  },
  { immediate: true },
);
function openView(r) {
  view.value = { ...r };
}
function closeDialog() {
  edit.value = null;
  view.value = null;
}
function open(r = {}) {
  edit.value = {
    ...Object.fromEntries(Object.keys(fields).map((k) => [k, ""])),
    status: true,
    pinned: false,
    ...r,
  };
}
function normalizedPayload(r) {
  const payload = { ...r };
  const keys = herb.value
    ? ["name", "alias", "category", "nature", "meridian", "effects", "notes", "contraindication", "source", "tags"]
    : ["title", "content"];
  for (const key of keys) {
    if (typeof payload[key] === "string") payload[key] = payload[key].trim();
  }
  return payload;
}
async function save(r) {
  if (busy.value) return;
  const payload = normalizedPayload(r);
  if (
    herb.value
      ? !payload.name || !payload.source
      : !payload.title || !payload.content
  )
    return ElMessage.warning("请填写必填项");
  if (herb.value && (payload.category || "").length > 50)
    return ElMessage.warning("分类最多 50 个字符");
  busy.value = true;
  try {
    if (payload.id) await request.put(endpoint.value + "/" + payload.id, payload);
    else await request.post(endpoint.value, payload);
    edit.value = null;
    await load();
    ElMessage.success("已保存");
  } catch {
    // 请求层已统一提示错误
  } finally {
    busy.value = false;
  }
}
async function remove(r) {
  if (
    !(await ElMessageBox.confirm(
      "确定删除「" + (r.name || r.title) + "」吗？",
    ).catch(() => false))
  )
    return;
  try {
    await request.delete(endpoint.value + "/" + r.id);
    await load();
  } catch {
    // 请求层已统一提示错误
  }
}
function download() {
  const a = document.createElement("a");
  a.href =
    "data:text/csv;charset=utf-8," +
    encodeURIComponent("\uFEFF" + Object.values(fields).join(",") + "\r\n");
  a.download = "中药知识模板.csv";
  document.body.appendChild(a);
  a.click();
  a.remove();
}
async function parse(e) {
  const file = e.target.files[0];
  e.target.value = "";
  if (!file) return;
  if (file.size > 1048576) return ElMessage.warning("请使用 1 MB 以内的 CSV");
  const result = Papa.parse(await file.text(), {
    header: true,
    skipEmptyLines: "greedy",
  });
  if (
    result.errors.length ||
    !Array.isArray(result.meta?.fields) || !Object.values(fields).every((x) => result.meta.fields.includes(x))
  )
    return ElMessage.warning("请检查 CSV 格式，使用模板中的列名");
  const names = new Set(rows.value.map((x) => x.name));
  preview.value = result.data.map((row, i) => {
    const item = Object.fromEntries(
      Object.entries(fields).map(([k, label]) => [k, String(row[label] ?? "").trim()]),
    );
    const error =
      !item.name || !item.source
        ? "缺少名称或出处"
        : names.has(item.name)
          ? "名称重复"
          : item.category.length > 50
            ? "分类最多 50 个字符"
            : "";
    if (!error) names.add(item.name);
    return { line: i + 2, item, error };
  });
}
async function submit() {
  const url = endpoint.value;
  busy.value = true;
  try {
    for (const row of preview.value.filter((x) => !x.error)) {
      try {
        await request.post(url, { ...row.item, status: true });
        row.error = "已导入";
      } catch (e) {
        row.error = e.message || "提交失败";
      }
    }
    await load();
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <section class="module">
    <el-button v-if="failed" @click="load">加载失败，点击重试</el-button>
    <header>
      <h2>{{ herb ? "中药知识库" : "门店公告" }}</h2>
      <div v-if="auth.isAdmin">
        <template v-if="herb"
          ><el-button @click="download">下载模板</el-button>
          <el-button @click="$refs.file.click()">导入 CSV</el-button
          ><input ref="file" type="file" hidden accept=".csv" @change="parse"
        /></template>
        <el-button type="primary" @click="open()"
          >＋ 新增{{ herb ? "条目" : "公告" }}</el-button
        >
      </div>
    </header>
    <header>
      <el-input
        v-model.trim="search"
        clearable
        :placeholder="herb ? '搜索名称、别名或标签' : '搜索公告'"
        class="catalog-search"
      />
      <template v-if="herb">
        <el-select
          v-model="category"
          clearable
          placeholder="全部分类"
          class="catalog-filter"
          ><el-option v-for="c in categories" :key="c" :value="c"
        /></el-select>
        <el-select
          v-model="tag"
          clearable
          filterable
          placeholder="全部标签"
          class="catalog-filter"
          ><el-option
            v-for="t in new Set(rows.flatMap((r) => r.tags?.split('|') || []))"
            :key="t"
            :value="t"
        /></el-select>
      </template>
    </header>
    <el-empty v-if="!filtered.length" description="暂无匹配内容" />
    <div v-for="r in filtered.slice((page - 1) * 10, page * 10)" :key="r.id">
      <KnowledgeRefCard v-if="herb" :item="{ ...r, summary: r.effects }" />
      <AnnouncementCard v-else :announcement="r" />
      <header>
        <el-button text @click="openView(r)">查看详情</el-button>
        <template v-if="auth.isAdmin">
          <el-tag :type="r.status ? 'success' : 'info'">{{
            r.status ? "已启用" : "已停用"
          }}</el-tag>
          <el-button text @click="open(r)">编辑</el-button>
          <el-button text @click="save({ ...r, status: !r.status })">{{
            r.status ? "停用" : "启用"
          }}</el-button>
          <el-button text type="danger" @click="remove(r)">删除</el-button>
        </template>
      </header>
    </div>
    <el-pagination
      v-model:current-page="page"
      layout="prev,pager,next"
      :total="filtered.length"
    />
    <el-dialog
      :model-value="!!edit || !!view"
      :title="
        view
          ? herb
            ? '中药条目详情'
            : '公告详情'
          : herb
            ? '中药条目'
            : '公告'
      "
      width="min(92vw,600px)"
      @close="closeDialog"
    >
      <el-descriptions v-if="view" :column="1" border size="small">
        <template v-if="herb">
          <el-descriptions-item
            v-for="(label, k) in fields"
            :key="k"
            :label="label"
            >{{ view[k] || "—" }}</el-descriptions-item
          >
          <el-descriptions-item label="状态">{{
            view.status ? "已启用" : "已停用"
          }}</el-descriptions-item>
        </template>
        <template v-else>
          <el-descriptions-item label="标题">{{
            view.title
          }}</el-descriptions-item>
          <el-descriptions-item label="正文"
            ><div class="catalog-detail-content">
              {{ view.content }}
            </div></el-descriptions-item
          >
          <el-descriptions-item label="置顶">{{
            view.pinned ? "是" : "否"
          }}</el-descriptions-item>
          <el-descriptions-item label="生效时间">{{
            view.startTime || "不限"
          }}</el-descriptions-item>
          <el-descriptions-item label="失效时间">{{
            view.endTime || "不限"
          }}</el-descriptions-item>
          <el-descriptions-item label="状态">{{
            view.status ? "已启用" : "已停用"
          }}</el-descriptions-item>
        </template>
      </el-descriptions>
      <el-form v-if="edit" label-width="90px">
        <template v-if="herb">
          <el-form-item
            v-for="(label, k) in fields"
            :key="k"
            :label="label"
            :required="['name', 'source'].includes(k)"
          >
            <el-select
              v-if="k === 'category'"
              v-model="edit.category"
              filterable
              allow-create
              default-first-option
              clearable
              placeholder="可留空或输入新分类"
              ><el-option v-for="c in categories" :key="c" :value="c"
            /></el-select>
            <el-input
              v-else
              v-model="edit[k]"
              :type="
                ['effects', 'notes', 'contraindication'].includes(k)
                  ? 'textarea'
                  : 'text'
              "
              :placeholder="k === 'tags' ? '多个标签用逗号分隔' : ''"
            /> </el-form-item
        ></template>
        <template v-else>
          <el-form-item required label="标题"
            ><el-input v-model="edit.title" maxlength="100"
          /></el-form-item>
          <el-form-item required label="正文"
            ><el-input v-model="edit.content" type="textarea" :rows="5"
          /></el-form-item>
          <el-form-item label="置顶"
            ><el-switch v-model="edit.pinned"
          /></el-form-item>
          <el-form-item
            v-for="(label, k) in { startTime: '生效时间', endTime: '失效时间' }"
            :key="k"
            :label="label"
          >
            <el-date-picker
              v-model="edit[k]"
              type="datetime"
              value-format="YYYY-MM-DDTHH:mm:ss"
              placeholder="不限"
            /> </el-form-item
        ></template>
        <el-form-item v-if="auth.isAdmin" label="启用"
          ><el-switch v-model="edit.status"
        /></el-form-item>
      </el-form>
      <template #footer
        ><el-button @click="closeDialog">关闭</el-button
        ><el-button
          v-if="edit && auth.isAdmin"
          type="primary"
          :loading="busy"
          @click="save(edit)"
          >保存</el-button
        ></template
      >
    </el-dialog>
    <el-dialog
      :model-value="preview.length > 0"
      title="核对导入内容"
      :close-on-click-modal="false"
      @close="preview = []"
    >
      <el-table :data="preview" max-height="420"
        ><el-table-column prop="line" label="行" /><el-table-column
          prop="item.name"
          label="名称"
        /><el-table-column prop="item.source" label="出处" /><el-table-column
          label="结果"
          ><template #default="{ row }">{{
            row.error || "待导入"
          }}</template></el-table-column
        ></el-table
      >
      <el-button
        :loading="busy"
        :disabled="!preview.some((x) => !x.error)"
        @click="submit"
        >导入有效行</el-button
      >
    </el-dialog>
  </section>
</template>
