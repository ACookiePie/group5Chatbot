import test from 'node:test'
import assert from 'node:assert/strict'
import { renderMarkdownHtml } from '../src/utils/markdown.js'

test('inline math renders KaTeX HTML without markdown escaping', () => {
  const html = renderMarkdownHtml('勾股定理 $x^2 + y^2 = z^2$ 成立')
  assert.match(html, /class="katex"/)
  assert.ok(!html.includes('&lt;span'))
  assert.ok(!html.includes('$x^2$'))
})

test('display math and fenced code render correctly', () => {
  const html = renderMarkdownHtml('$$\n\\frac{a}{b}\n$$\n\n```js\nconst a = 1\n```')
  assert.match(html, /class="katex-display"/)
  assert.match(html, /<pre class="hljs"><code>/)
  assert.match(html, /hljs-keyword/)
})

test('math inside inline code and fenced code is not replaced', () => {
  const inline = renderMarkdownHtml('`$x^2$` 和 $x^2$')
  assert.ok(inline.includes('<code>$x^2$</code>'))
  assert.match(inline, /class="katex"/)
  const block = renderMarkdownHtml('```\n$$x^2$$\n```')
  assert.ok(block.includes('hljs'))
  assert.ok(!block.includes('class="katex"'))
})
