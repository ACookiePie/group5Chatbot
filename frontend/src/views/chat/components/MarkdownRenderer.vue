<template>
  <div ref="root" class="chat-markdown markdown-body" v-html="rendered"></div>
</template>

<script setup>
import { nextTick, ref, watch } from 'vue'
import MarkdownIt from 'markdown-it'
import DOMPurify from 'dompurify'
import hljs from 'highlight.js'
import katex from 'katex'
import { ElMessage } from 'element-plus'

const props = defineProps({
  content: { type: String, default: '' },
})

const root = ref(null)
const rendered = ref('')

const md = new MarkdownIt({
  html: false,
  linkify: true,
  breaks: true,
  highlight(code, language) {
    const validLanguage = language && hljs.getLanguage(language)
    const highlighted = validLanguage
      ? hljs.highlight(code, { language }).value
      : hljs.highlightAuto(code).value
    return `<pre class="hljs"><code>${highlighted}</code></pre>`
  },
})

md.renderer.rules.link_open = (tokens, index, options, _env, self) => {
  tokens[index].attrSet('target', '_blank')
  tokens[index].attrSet('rel', 'noopener noreferrer')
  return self.renderToken(tokens, index, options)
}

function render(text) {
  let source = (text || '')
    .replace(/\$\$([\s\S]+?)\$\$/g, (_match, formula) => (
      `<div class="math-block">${katex.renderToString(formula, { throwOnError: false, displayMode: true })}</div>`
    ))
    .replace(/\$([^$\n]+)\$/g, (_match, formula) => katex.renderToString(formula, { throwOnError: false }))
  return DOMPurify.sanitize(md.render(source), { USE_PROFILES: { html: true } })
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
