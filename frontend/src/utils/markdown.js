import MarkdownIt from 'markdown-it'
import hljs from 'highlight.js'
import katex from 'katex'

function escapeHtml(value) {
  return String(value)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
}

function renderMath(formula, displayMode) {
  try {
    return katex.renderToString(formula, {
      throwOnError: false,
      displayMode,
      strict: 'ignore',
      output: 'html',
    })
  } catch {
    return escapeHtml(displayMode ? `$$${formula}$$` : `$${formula}$`)
  }
}

function mathInline(state, silent) {
  const start = state.pos
  const source = state.src
  if (source.charCodeAt(start) !== 0x24) return false
  const marker = source.charCodeAt(start + 1) === 0x24 ? '$$' : '$'
  const contentStart = start + marker.length
  const close = source.indexOf(marker, contentStart)
  if (close === -1) return false
  const content = source.slice(contentStart, close)
  if (!content.trim()) return false
  if (marker === '$' && content.includes('\n')) return false
  if (!silent) {
    const token = state.push(marker === '$$' ? 'math_inline_display' : 'math_inline', 'math', 0)
    token.content = content
    token.markup = marker
  }
  state.pos = close + marker.length
  return true
}

function mathBlock(state, startLine, endLine, silent) {
  const start = state.bMarks[startLine] + state.tShift[startLine]
  const max = state.eMarks[startLine]
  const source = state.src
  if (start + 2 > max || source.slice(start, start + 2) !== '$$') return false
  const contentLines = []
  const firstLine = source.slice(start + 2, max)
  const singleClose = firstLine.indexOf('$$')
  if (singleClose !== -1) {
    if (firstLine.slice(singleClose + 2).trim()) return false
    contentLines.push(firstLine.slice(0, singleClose))
    state.line = startLine + 1
  } else {
    contentLines.push(firstLine)
    let found = false
    for (let line = startLine + 1; line < endLine; line += 1) {
      const lineStart = state.bMarks[line] + state.tShift[line]
      const lineEnd = state.eMarks[line]
      const text = source.slice(lineStart, lineEnd)
      const close = text.indexOf('$$')
      if (close !== -1) {
        if (text.slice(close + 2).trim()) return false
        contentLines.push(text.slice(0, close))
        state.line = line + 1
        found = true
        break
      }
      contentLines.push(text)
    }
    if (!found) return false
  }
  const content = contentLines.join('\n').trim()
  if (!content) return false
  if (silent) return true
  const token = state.push('math_block', 'math', 0)
  token.block = true
  token.content = content
  token.markup = '$$'
  token.map = [startLine, state.line]
  return true
}

export function createMarkdown() {
  const md = new MarkdownIt({
    html: false,
    linkify: true,
    breaks: true,
    highlight(code, language) {
      try {
        const highlighted = language && hljs.getLanguage(language)
          ? hljs.highlight(code, { language }).value
          : hljs.highlightAuto(code).value
        return `<pre class="hljs"><code>${highlighted}</code></pre>`
      } catch {
        return ''
      }
    },
  })
  md.block.ruler.before('fence', 'math_block', mathBlock, {
    alt: ['paragraph', 'reference', 'blockquote', 'list'],
  })
  md.inline.ruler.after('escape', 'math_inline', mathInline)
  md.renderer.rules.math_inline = (tokens, index) => renderMath(tokens[index].content, false)
  md.renderer.rules.math_inline_display = (tokens, index) => renderMath(tokens[index].content, true)
  md.renderer.rules.math_block = (tokens, index) =>
    `<div class="math-block">${renderMath(tokens[index].content, true)}</div>`
  md.renderer.rules.link_open = (tokens, index, options, _env, self) => {
    tokens[index].attrSet('target', '_blank')
    tokens[index].attrSet('rel', 'noopener noreferrer')
    return self.renderToken(tokens, index, options)
  }
  return md
}

const markdown = createMarkdown()

export function renderMarkdownHtml(source) {
  return markdown.render(source || '')
}
