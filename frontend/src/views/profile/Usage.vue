<script setup>
import { ref, computed, onMounted } from "vue";
import { Refresh } from "@element-plus/icons-vue";
import request from "@/api/request";
const states = { success: "成功", error: "失败", aborted: "中止" };
const types = { tool: "工具", chat: "对话" };
const palette = [
  "#216b55",
  "#d88b4c",
  "#518aa1",
  "#9480b6",
  "#a39b50",
  "#84948e",
];
const day = 86400000;
const iso = (t) => new Date(t).toISOString().slice(0, 10);
function period(n) {
  const now = Date.now() + 8 * 3600000;
  return [iso(now - (n - 1) * day), iso(now)];
}
const range = ref(period(7)),
  model = ref(""),
  status = ref(""),
  type = ref("");
const summary = ref({}),
  logs = ref({ list: [], page: 1, total: 0 }),
  loading = ref(false),
  failed = ref(false);
const hover = ref(null);
const fmt = (x) => Number(x || 0).toLocaleString("zh-CN");
const pct = (a, b) => (b ? ((a * 100) / b).toFixed(1) + "%" : "—");
let version = 0;
async function refresh(page = 1) {
  const seq = ++version;
  const [start, end] = range.value;
  const params = {
    start,
    end,
    model: model.value,
    type: type.value,
    status: status.value,
    page,
  };
  loading.value = true;
  failed.value = false;
  hover.value = null;
  try {
    const [stats, rows] = await Promise.all(
      ["summary", "logs"].map((path) =>
        request.get("/usage/" + path, { params }),
      ),
    );
    if (seq === version) {
      summary.value = stats;
      logs.value = rows;
    }
  } catch {
    if (seq === version) failed.value = true;
  } finally {
    if (seq === version) loading.value = false;
  }
}
function preset(n) {
  range.value = period(n);
  refresh();
}
function reset() {
  model.value = status.value = type.value = "";
  preset(7);
}
onMounted(() => refresh());
const daily = computed(() => {
  const records = new Map(
    (summary.value.daily || []).map((d) => [String(d.day_key).slice(0, 10), d]),
  );
  const [start, end] = range.value.map(Date.parse);
  const result = [];
  for (let t = start; t <= end; t += day) {
    const key = iso(t);
    result.push(
      records.get(key) || {
        day_key: key,
        prompt: 0,
        completion: 0,
        calls: 0,
        tokens: 0,
      },
    );
  }
  return result;
});
const top = computed(
  () =>
    Math.ceil(
      daily.value.reduce((v, d) => Math.max(v, d.prompt, d.completion), 1) / 4,
    ) * 4,
);
const x = (i) =>
  daily.value.length === 1 ? 300 : (i * 600) / (daily.value.length - 1);
const y = (v) => 180 - (v * 180) / top.value;
const points = (key) =>
  daily.value.map((d, i) => x(i) + "," + y(d[key])).join(" ");
const index = computed(() =>
  Math.min(hover.value ?? daily.value.length - 1, daily.value.length - 1),
);
const focus = computed(() => daily.value[index.value]);
function move(e) {
  const r = e.currentTarget.getBoundingClientRect();
  hover.value = Math.max(
    0,
    Math.round(((e.clientX - r.left) / r.width) * (daily.value.length - 1)),
  );
}
const shares = computed(() => {
  const entries = (summary.value.byModel || []).filter((x) => x.tokens > 0);
  const rows =
    entries.length <= 6
      ? entries
      : [
          ...entries.slice(0, 5),
          {
            model: "其他模型",
            tokens: entries.slice(5).reduce((a, v) => a + Number(v.tokens), 0),
          },
        ];
  let end = 0;
  return rows.map((r, i) => {
    const start = end;
    end += (100 * r.tokens) / summary.value.tokens;
    return {
      ...r,
      color: palette[i],
      slice: palette[i] + " " + start + "% " + end + "%",
    };
  });
});
const ring = computed(
  () => "conic-gradient(" + shares.value.map((v) => v.slice).join(",") + ")",
);
</script>
<template>
  <section class="module usage">
    <header>
      <h2>项目用量</h2>
      <div class="actions">
        <el-button-group
          ><el-button
            v-for="n in [1, 7, 30]"
            :key="n"
            :type="range.join() === period(n).join() ? 'primary' : 'default'"
            @click="preset(n)"
            >{{ n === 1 ? "今日" : "近 " + n + " 天" }}</el-button
          ></el-button-group
        >
        <el-date-picker
          v-model="range"
          type="daterange"
          value-format="YYYY-MM-DD"
          :clearable="false"
          range-separator="至"
          style="max-width: 290px"
          @change="refresh()"
        />
      </div>
    </header>
    <div class="actions filters">
      <el-select
        v-model="model"
        clearable
        filterable
        placeholder="全部模型"
        @change="refresh()"
        ><el-option v-for="id in summary.modelNames" :key="id" :value="id"
      /></el-select>
      <el-select
        v-model="status"
        clearable
        placeholder="全部状态"
        @change="refresh()"
        ><el-option v-for="(v, k) in states" :key="k" :value="k" :label="v"
      /></el-select>
      <el-select
        v-model="type"
        clearable
        placeholder="全部类型"
        @change="refresh()"
        ><el-option v-for="(v, k) in types" :key="k" :value="k" :label="v"
      /></el-select>
      <el-button :icon="Refresh" @click="refresh()">刷新</el-button
      ><el-button text @click="reset">重置</el-button>
    </div>
    <el-alert
      v-if="failed"
      title="用量加载失败，请点击刷新重试"
      type="error"
      :closable="false"
    />
    <div v-else class="results" v-loading="loading">
      <div class="metrics">
        <section
          v-for="(title, key) in {
            tokens: '总 Token',
            prompt: '输入 Token',
            completion: '输出 Token',
            calls: '模型调用',
            rate: '调用成功率',
          }"
          :key="key"
        >
          {{ title
          }}<b>{{
            key === "rate"
              ? pct(summary.successes, summary.calls)
              : fmt(summary[key])
          }}</b>
        </section>
      </div>
      <div class="charts">
        <section>
          <header>
            <h3>每日 Token 趋势</h3>
            <small><i />输入　<i class="orange" />输出</small>
          </header>
          <template v-if="summary.tokens > 0">
            <div class="plot">
              <div class="axis">
                <span v-for="n in 5" :key="n">{{
                  fmt((top * (5 - n)) / 4)
                }}</span>
              </div>
              <svg
                viewBox="0 0 600 180"
                preserveAspectRatio="none"
                tabindex="0"
                role="slider"
                aria-label="日期，方向键查看每日用量"
                :aria-valuenow="index"
                :aria-valuemin="0"
                :aria-valuemax="daily.length - 1"
                :aria-valuetext="focus.day_key"
                @keydown.left.prevent="hover = Math.max(0, index - 1)"
                @keydown.right.prevent="
                  hover = Math.min(daily.length - 1, index + 1)
                "
                @pointermove="move"
                @pointerdown="move"
              >
                <path
                  v-for="n in 5"
                  :key="n"
                  :d="'M0 ' + (n - 1) * 45 + 'h600'"
                  stroke="#dfe8e3"
                  stroke-dasharray="4 4"
                />
                <line
                  :x1="x(index)"
                  :x2="x(index)"
                  y1="0"
                  y2="180"
                  stroke="#93a59c"
                />
                <g
                  v-for="(k, i) in ['prompt', 'completion']"
                  :key="k"
                  :stroke="palette[i]"
                >
                  <polyline
                    :points="points(k)"
                    fill="none"
                    stroke-width="2.5"
                    stroke-linejoin="round"
                    vector-effect="non-scaling-stroke"
                  />
                  <circle
                    :cx="x(index)"
                    :cy="y(focus[k])"
                    r="4"
                    fill="white"
                    stroke-width="2"
                  />
                </g>
              </svg>
            </div>
            <div class="labels">
              <small>{{ range[0] }}</small
              ><small v-if="range[1] !== range[0]">{{ range[1] }}</small>
            </div>
            <div class="detail">
              {{ focus.day_key }}　输入 {{ fmt(focus.prompt) }}　输出
              {{ fmt(focus.completion) }}　合计 {{ fmt(focus.tokens) }}
            </div>
          </template>
          <el-empty
            v-else
            :image-size="74"
            description="所选范围暂无 Token 消耗"
          />
        </section>
        <section>
          <h3>模型用量占比</h3>
          <template v-if="shares.length">
            <div class="ring" :style="{ background: ring }">
              <div>
                <b>{{ fmt(summary.tokens) }}</b
                >Token
              </div>
            </div>
            <div v-for="(v, i) in shares" :key="i" class="legend">
              <i :style="{ background: v.color }" /><span>{{
                v.model || "未记录模型"
              }}</span
              >{{ fmt(v.tokens)
              }}<strong>{{ pct(v.tokens, summary.tokens) }}</strong>
            </div></template
          >
          <el-empty v-else :image-size="74" description="暂无模型用量" />
        </section>
      </div>
      <section>
        <header>
          <h3>用量日志</h3>
          <small
            >关联会话 {{ fmt(summary.sessions) }}　关联消息
            {{ fmt(summary.messages) }}</small
          >
        </header>
        <p>
          成功 {{ fmt(summary.successes) }}　失败
          {{ fmt(summary.errors) }}　中止
          {{ fmt(summary.aborted) }}　·　成功率按筛选结果中的全部调用计算。
        </p>
        <el-table :data="logs.list" empty-text="没有符合条件的调用记录">
          <el-table-column label="调用时间" width="180"
            ><template #default="{ row }">{{
              String(row.create_time).replace("T", " ").slice(0, 19)
            }}</template></el-table-column
          >
          <el-table-column
            prop="model"
            label="模型"
            min-width="145"
            show-overflow-tooltip
          />
          <el-table-column label="类型" width="72"
            ><template #default="{ row }">{{
              types[row.request_type]
            }}</template></el-table-column
          >
          <el-table-column
            v-for="(label, key) in {
              prompt_tokens: '输入',
              completion_tokens: '输出',
              total_tokens: '总计',
              latency_ms: '耗时 (ms)',
            }"
            :key="key"
            :label="label"
            align="right"
            min-width="98"
            ><template #default="{ row }">{{
              fmt(row[key])
            }}</template></el-table-column
          >
          <el-table-column label="状态" width="90" align="center"
            ><template #default="{ row }"
              ><el-tag
                :type="
                  { success: 'success', error: 'danger', aborted: 'warning' }[
                    row.status
                  ]
                "
                >{{ states[row.status] }}</el-tag
              ></template
            ></el-table-column
          >
        </el-table>
        <el-pagination
          layout="total,prev,pager,next"
          :pager-count="5"
          :page-size="20"
          :total="logs.total"
          :current-page="logs.page"
          @current-change="refresh"
        />
        <small
          >仅统计当前账号在本项目内的模型调用。服务未返回用量时按 0
          记录。</small
        >
      </section>
    </div>
  </section>
</template>
<style scoped>
.results,
.charts,
.metrics {
  display: grid;
  gap: 16px;
  min-width: 0;
  grid-template-columns: minmax(0, 1fr);
}
.actions,
.labels,
.legend {
  display: flex;
  align-items: center;
  gap: 10px;
  flex-wrap: wrap;
}
.filters .el-select {
  width: 160px;
  max-width: 100%;
}
.actions .el-button + .el-button {
  margin-left: 0;
}
.metrics {
  grid-template-columns: repeat(auto-fit, minmax(142px, 1fr));
}
.results section {
  min-width: 0;
  border: 1px solid var(--line);
  background: white;
  padding: 20px;
  border-radius: 16px;
}
.metrics section {
  font-size: 13px;
  color: var(--ink-soft);
}
.metrics section:first-child {
  background: var(--primary);
  color: white;
}
b {
  font-size: clamp(19px, 1.7vw, 27px);
  display: block;
  margin-top: 10px;
  overflow-wrap: anywhere;
  font-variant-numeric: tabular-nums;
}
.charts {
  grid-template-columns: minmax(0, 1.65fr) minmax(285px, 1fr);
}
h3 {
  margin: 0;
  font-size: 17px;
}
small,
p,
.legend,
.detail,
.ring {
  color: var(--ink-soft);
  font-size: 13px;
}
i {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  background: #216b55;
  margin-right: 4px;
}
.orange {
  background: #d88b4c;
}
.plot {
  display: flex;
  margin: 32px 8px 12px 0;
  gap: 14px;
}
.axis,
.labels {
  justify-content: space-between;
  font-size: 11px;
  color: var(--muted);
}
.axis {
  display: flex;
  flex-direction: column;
  text-align: right;
  margin: -6px 0;
}
svg {
  width: 100%;
  min-width: 0;
  height: 180px;
  overflow: visible;
  cursor: crosshair;
}
.detail {
  background: var(--surface-soft);
  padding: 12px;
  border-radius: 8px;
  margin-top: 16px;
}
.ring,
.ring div {
  display: grid;
  place-content: center;
  text-align: center;
  border-radius: 50%;
  margin: 16px auto;
  width: 148px;
  height: 148px;
}
.ring div {
  width: 114px;
  height: 114px;
  background: white;
}
.ring b {
  font-size: 17px;
  margin: 0 0 4px;
}
.legend {
  margin: 8px 0;
  flex-wrap: nowrap;
  gap: 6px;
}
.legend span {
  flex: 1;
  overflow-wrap: anywhere;
}
.legend strong {
  text-align: right;
  min-width: 58px;
}
.el-pagination {
  margin: 16px 0;
  overflow: auto;
}
@media (max-width: 940px) {
  .charts {
    grid-template-columns: minmax(0, 1fr);
  }
}
@media (max-width: 580px) {
  .metrics {
    grid-template-columns: repeat(2, minmax(0, 1fr));
    gap: 8px;
  }
  .results section {
    padding: 12px;
  }
  .filters .el-select {
    width: 46%;
  }
}
</style>
