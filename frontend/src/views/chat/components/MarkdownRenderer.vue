<template>
  <div ref="root" class="chat-markdown markdown-body" v-html="rendered"></div>
</template>

<script setup>
import { nextTick, ref, watch } from 'vue'
import DOMPurify from 'dompurify'
import { ElMessage } from 'element-plus'
import { renderMarkdownHtml } from '@/utils/markdown'
import 'katex/dist/katex.min.css'
import 'highlight.js/styles/github.css'

const props = defineProps({
  content: { type: String, default: '' },
})

const root = ref(null)
const rendered = ref('')

function render(text) {
  return DOMPurify.sanitize(renderMarkdownHtml(text), {
    USE_PROFILES: { html: true },
    ADD_ATTR: ['style'],
  })
}

async function addCopyButtons() {
  await nextTick()
  if (!root.value) return
  root.value.querySelectorAll('pre').forEach((pre) => {
    if (pre.querySelector('.chat-copy-code')) return
    const button = document.createElement('button')
    button.type = 'button'
    button.className = 'chat-copy-code'
    button.textContent = '复制代码'
    button.addEventListener('click', async () => {
      try {
        await navigator.clipboard.writeText(pre.querySelector('code')?.innerText || '')
        ElMessage.success('已复制')
      } catch {
        ElMessage.warning('剪贴板不可用')
      }
    })
    pre.appendChild(button)
  })
}

watch(
  () => props.content,
  async (value) => {
    rendered.value = render(value)
    await addCopyButtons()
  },
  { immediate: true },
)
</script>
