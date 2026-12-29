#!/usr/bin/env node
/**
 * 前端样式门禁（零依赖，Node 22+）
 *
 * 规则来源：README.md「前端约定」与 docs/技术文档.md §7.10。
 * 默认：ERROR 退出码 1，WARNING 仅提示；--strict 时 WARNING 也退出码 1。
 *
 * 用法：
 *   node scripts/check-frontend-css.mjs
 *   node scripts/check-frontend-css.mjs --strict
 *   node scripts/check-frontend-css.mjs --github --report=css-gate-report.md
 *   node scripts/check-frontend-css.mjs --json
 *   node scripts/check-frontend-css.mjs --root <项目根目录>
 */
import { existsSync, readdirSync, readFileSync, writeFileSync, appendFileSync } from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const SCRIPT_DIR = path.dirname(fileURLToPath(import.meta.url))
const DEFAULT_ROOT = path.resolve(SCRIPT_DIR, '..')
const SHARED_CSS_REL = 'frontend/src/styles/index.css'

const RULE_TITLES = {
  'css-location': '全局 CSS 文件位置',
  'main-css-import': 'main.js 本地 CSS 引入',
  'missing-shared-css': '缺少公共样式文件',
  'main-missing-shared-import': 'main.js 未引入公共样式',
  'vue-style-block': 'Vue 组件内样式块',
  'vue-theme-redefine': '组件内重定义主题',
  'hardcoded-color': '组件内硬编码颜色',
  'inline-style': '模板行内 style',
}

function parseArgs(argv) {
  const opts = {
    root: DEFAULT_ROOT,
    strict: false,
    github: false,
    json: false,
    reportPath: null,
    help: false,
  }
  for (let i = 0; i < argv.length; i++) {
    const arg = argv[i]
    if (arg === '--strict') opts.strict = true
    else if (arg === '--github') opts.github = true
    else if (arg === '--json') opts.json = true
    else if (arg === '--help' || arg === '-h') opts.help = true
    else if (arg === '--root') {
      const value = argv[++i]
      if (!value) failCli('--root 需要目录参数')
      opts.root = path.resolve(value)
    } else if (arg.startsWith('--root=')) {
      opts.root = path.resolve(arg.slice('--root='.length))
    } else if (arg === '--report') {
      const value = argv[++i]
      if (!value) failCli('--report 需要文件路径')
      opts.reportPath = path.resolve(value)
    } else if (arg.startsWith('--report=')) {
      opts.reportPath = path.resolve(arg.slice('--report='.length))
    } else {
      failCli(`未知参数：${arg}（使用 --help 查看用法）`)
    }
  }
  return opts
}

function failCli(message) {
  console.error(message)
  process.exit(2)
}

function printHelp() {
  console.log(`前端样式门禁检查（零依赖）

用法：
  node scripts/check-frontend-css.mjs [选项]

选项：
  --root <dir>       扫描目录（默认：本仓库根目录）
  --strict           WARNING 也视为失败（退出码 1）
  --github           输出 GitHub Actions 注解并写入 STEP_SUMMARY
  --report <file>    额外输出 Markdown 报告
  --json             输出 JSON 结果
  -h, --help         显示本帮助

检查规则（规则来源：README.md「前端约定」/ docs/技术文档.md §7.10）：
  [ERROR] 全局 CSS 只能是 ${SHARED_CSS_REL}，其他 .css 文件报错
  [ERROR] main.js 只能引入 ./styles/index.css 这一个本地 CSS
  [ERROR] .vue 的 <style> 内禁止 :root / html.dark / prefers-color-scheme
  [ERROR] .vue 的 <style> 内禁止硬编码颜色（#hex / rgb() / hsl()）
  [WARN]  .vue 中存在非空 <style> 块（需确认已先复用公共样式）
  [WARN]  模板存在静态 style="..." 属性（动态 :style 除外）
  [WARN]  尚未创建公共样式文件，或 main.js 未引入它

退出码：0 通过；1 存在失败项；2 参数错误。`)
}

function walkFiles(dir, out = []) {
  if (!existsSync(dir)) return out
  for (const entry of readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === 'node_modules' || entry.name === '.git' || entry.name === 'dist') continue
    const full = path.join(dir, entry.name)
    if (entry.isDirectory()) walkFiles(full, out)
    else if (entry.isFile()) out.push(full)
  }
  return out
}

function toPosix(value) {
  return value.split(path.sep).join('/')
}

function lineAt(text, index) {
  let line = 1
  for (let i = 0; i < index && i < text.length; i++) {
    if (text[i] === '\n') line++
  }
  return line
}

/** 替换注释但保留换行，避免注释里的示例代码产生误报 */
function blankComments(text) {
  return text.replace(/\/\*[\s\S]*?\*\//g, (match) => match.replace(/[^\n]/g, ' '))
}

const INLINE_STYLE_RE = /(?<![:\w-])\bstyle\s*=\s*["']/g
const THEME_REDEFINE_RES = [
  { re: /:\s*root\b/i, label: ':root' },
  { re: /html\.dark\b/i, label: 'html.dark' },
  { re: /@media[^{]*prefers-color-scheme/i, label: 'prefers-color-scheme' },
]
const HEX_COLOR_RE = /(^|[^\w-])#(?:[0-9a-fA-F]{3,4}|[0-9a-fA-F]{6}|[0-9a-fA-F]{8})\b/g
const FUNC_COLOR_RE = /\b(?:rgba?|hsla?)\(\s*[0-9][^)]*\)/gi

function checkRepo(root) {
  const findings = []
  const srcDir = path.join(root, 'frontend', 'src')
  const files = walkFiles(srcDir)
  const rel = (file) => toPosix(path.relative(root, file))

  const add = (severity, rule, file, line, message) => {
    findings.push({ severity, rule, title: RULE_TITLES[rule] || rule, file, line, message })
  }

  const cssFiles = files.filter((f) => f.toLowerCase().endsWith('.css'))
  const vueFiles = files.filter((f) => f.toLowerCase().endsWith('.vue'))
  const mainJs = path.join(srcDir, 'main.js')
  const sharedCssExists = existsSync(path.join(root, SHARED_CSS_REL))

  // 1. 全局 CSS 唯一入口
  for (const file of cssFiles) {
    const relPath = rel(file)
    if (relPath !== SHARED_CSS_REL) {
      const content = readFileSync(file, 'utf8')
      const firstCodeLine = content.split(/\r?\n/).findIndex((line) => line.trim() && !line.trim().startsWith('/*'))
      add(
        'error',
        'css-location',
        relPath,
        firstCodeLine >= 0 ? firstCodeLine + 1 : 1,
        `仅允许公共样式 ${SHARED_CSS_REL}；请合并进 index.css 并删除该文件（若为第三方资源请移出 src）`,
      )
    }
  }
  if (!sharedCssExists) {
    add(
      'warning',
      'missing-shared-css',
      SHARED_CSS_REL,
      1,
      `尚未创建公共样式文件 ${SHARED_CSS_REL}；页面/组件样式需先维护到该文件供复用`,
    )
  }

  // 2. main.js 本地 CSS 引入
  if (existsSync(mainJs)) {
    const content = readFileSync(mainJs, 'utf8')
    const importRe = /import\s+(?:[^'"]*?\s+from\s+)?['"]([^'"]+\.css)['"]/g
    let importedShared = false
    for (const match of content.matchAll(importRe)) {
      const spec = match[1]
      const line = lineAt(content, match.index)
      if (!spec.startsWith('.') && !spec.startsWith('/')) continue // 第三方包样式（element-plus 等）放行
      const resolvedRel = toPosix(path.relative(root, path.resolve(path.dirname(mainJs), spec)))
      if (resolvedRel === SHARED_CSS_REL) {
        importedShared = true
      } else {
        add(
          'error',
          'main-css-import',
          rel(mainJs),
          line,
          `main.js 只能引入 ./styles/index.css 这一个本地 CSS，发现引入 "${spec}"`,
        )
      }
    }
    if (sharedCssExists && !importedShared) {
      add(
        'warning',
        'main-missing-shared-import',
        rel(mainJs),
        1,
        'main.js 未引入 ./styles/index.css；公共样式应在应用入口引入一次',
      )
    }
  }

  // 3. Vue 文件
  for (const file of vueFiles) {
    const content = readFileSync(file, 'utf8')
    const relPath = rel(file)
    const scriptStyleRanges = []

    // 定位 <script>/<style> 区间，供模板行内 style 检查排除
    for (const tagRe of [/<script\b[^>]*>[\s\S]*?<\/script>/gi, /<style\b[^>]*>[\s\S]*?<\/style>/gi]) {
      for (const match of content.matchAll(tagRe)) {
        scriptStyleRanges.push([match.index, match.index + match[0].length])
      }
    }

    const styleRe = /<style\b([^>]*)>([\s\S]*?)<\/style>/gi
    for (const match of content.matchAll(styleRe)) {
      const attrs = match[1] || ''
      const body = match[2] || ''
      const styleStart = match.index
      const bodyStart = styleStart + match[0].indexOf('>') + 1
      const bodyLineCount = body.trim() ? body.trim().split(/\r?\n/).length : 0
      if (!body.trim()) continue

      const scoped = /(^|\s)scoped(\s|=|$)/i.test(attrs)
      add(
        'warning',
        'vue-style-block',
        relPath,
        lineAt(content, styleStart),
        `Vue 组件内存在 <style${scoped ? ' scoped' : ''}>（${bodyLineCount} 行）：请确认已先复用 ${SHARED_CSS_REL}，仅在大冲突时保留私有样式`,
      )

      const cleaned = blankComments(body)
      const cleanedLines = cleaned.split(/\r?\n/)
      const originalLines = body.split(/\r?\n/)
      const bodyLineStarts = [0]
      for (let i = 0; i < body.length; i++) {
        if (body[i] === '\n') bodyLineStarts.push(i + 1)
      }
      for (let i = 0; i < cleanedLines.length; i++) {
        const lineText = cleanedLines[i]
        if (!lineText.trim()) continue
        const originalLine = originalLines[i] || ''
        const line = lineAt(content, bodyStart + bodyLineStarts[i])

        // 3.1 主题变量/深色模式重定义
        for (const { re, label } of THEME_REDEFINE_RES) {
          if (re.test(lineText)) {
            add(
              'error',
              'vue-theme-redefine',
              relPath,
              line,
              `组件样式内禁止重定义全局主题（发现 ${label}）；主题变量只能在 ${SHARED_CSS_REL} 维护`,
            )
          }
        }

        // 3.2 硬编码颜色
        const noUrlHash = lineText.replace(/url\(\s*#[^)]*\)/g, '')
        const colors = new Set()
        for (const m of noUrlHash.matchAll(HEX_COLOR_RE)) colors.add(m[0].trim())
        for (const m of noUrlHash.matchAll(FUNC_COLOR_RE)) colors.add(m[0].replace(/\s+/g, ''))
        if (colors.size > 0) {
          add(
            'error',
            'hardcoded-color',
            relPath,
            line,
            `组件样式内禁止硬编码颜色 ${[...colors].join(', ')}；请使用 ${SHARED_CSS_REL} 的 CSS 变量：${originalLine.trim().slice(0, 80)}`,
          )
        }
      }
    }

    // 3.3 模板静态行内 style（排除 <script>/<style> 区间）
    for (const match of content.matchAll(INLINE_STYLE_RE)) {
      const index = match.index
      if (scriptStyleRanges.some(([start, end]) => index >= start && index < end)) continue
      const line = lineAt(content, index)
      const lineText = content.split(/\r?\n/)[line - 1]?.trim() || ''
      add(
        'warning',
        'inline-style',
        relPath,
        line,
        `模板使用静态行内 style，请优先改用 ${SHARED_CSS_REL} 公共类（动态 :style 允许）：${lineText.slice(0, 80)}`,
      )
    }
  }

  findings.sort((a, b) => {
    const rank = { error: 0, warning: 1 }
    if (rank[a.severity] !== rank[b.severity]) return rank[a.severity] - rank[b.severity]
    if (a.file !== b.file) return a.file < b.file ? -1 : 1
    return (a.line || 0) - (b.line || 0)
  })

  const errors = findings.filter((f) => f.severity === 'error')
  const warnings = findings.filter((f) => f.severity === 'warning')
  return {
    root,
    scanned: {
      files: files.length,
      vueFiles: vueFiles.length,
      cssFiles: cssFiles.length,
      sharedCssExists,
    },
    findings,
    counts: { error: errors.length, warning: warnings.length },
  }
}

function toMdCell(value) {
  return String(value ?? '').replace(/\|/g, '\\|').replace(/\r?\n/g, ' ')
}

function toMarkdown(result, strict) {
  const { counts, scanned, findings } = result
  const failed = counts.error > 0 || (strict && counts.warning > 0)
  const lines = []
  lines.push('## 前端样式门禁报告')
  lines.push('')
  lines.push(
    `**结果：** ${failed ? '❌ 未通过' : '✅ 通过'}（ERROR ${counts.error} · WARNING ${counts.warning}${strict ? ' · strict 模式' : ''}）`,
  )
  lines.push('')
  lines.push(
    `**检查范围：** \`frontend/src\` — ${scanned.files} 个文件（Vue ${scanned.vueFiles} 个、CSS ${scanned.cssFiles} 个）`,
  )
  lines.push('')
  lines.push('**规则来源：** `README.md`「前端约定」、`docs/技术文档.md` §7.10')
  lines.push('')
  for (const severity of ['error', 'warning']) {
    const title = severity === 'error' ? '❌ 错误（必须修复）' : '⚠️ 警告（请审阅并确认理由）'
    const items = findings.filter((f) => f.severity === severity)
    lines.push(`### ${title} — ${items.length}`)
    lines.push('')
    if (items.length === 0) {
      lines.push('无。')
      lines.push('')
      continue
    }
    lines.push('| 文件 | 行 | 规则 | 说明 |')
    lines.push('| --- | ---: | --- | --- |')
    for (const item of items) {
      lines.push(`| \`${toMdCell(item.file)}\` | ${item.line || '-'} | ${toMdCell(item.title)} | ${toMdCell(item.message)} |`)
    }
    lines.push('')
  }
  lines.push('> 检查规则：全局 CSS 仅允许 `frontend/src/styles/index.css`；组件样式内禁止硬编码颜色和重定义主题；模板静态 `style` 与 `.vue` 内样式块会作为警告提示审阅者确认。')
  lines.push('')
  return lines.join('\n')
}

function toText(result, strict) {
  const { counts, scanned, findings } = result
  const failed = counts.error > 0 || (strict && counts.warning > 0)
  const out = []
  out.push('前端样式门禁检查')
  out.push(`根目录：${result.root}`)
  out.push(
    `范围：frontend/src — ${scanned.files} 个文件（Vue ${scanned.vueFiles}、CSS ${scanned.cssFiles}）`,
  )
  out.push(`结果：${failed ? '未通过' : '通过'}（error ${counts.error}，warning ${counts.warning}${strict ? '，strict' : ''}）`)
  if (findings.length > 0) {
    out.push('')
    for (const item of findings) {
      const tag = item.severity === 'error' ? 'ERROR' : 'WARN '
      out.push(`[${tag}] ${item.file}:${item.line || '-'} (${item.rule}) ${item.message}`)
    }
  }
  return out.join('\n')
}

function escapeGithubData(value) {
  return String(value).replace(/%/g, '%25').replace(/\r/g, '%0D').replace(/\n/g, '%0A')
}

function escapeGithubProperty(value) {
  return escapeGithubData(value).replace(/:/g, '%3A').replace(/,/g, '%2C')
}

function emitGithubAnnotations(result) {
  for (const item of result.findings) {
    const command = item.severity === 'error' ? 'error' : 'warning'
    const props = [
      `file=${escapeGithubProperty(item.file)}`,
      item.line ? `line=${item.line}` : null,
      `title=${escapeGithubProperty(item.title)}`,
    ]
      .filter(Boolean)
      .join(',')
    console.log(`::${command} ${props}::${escapeGithubData(item.message)}`)
  }
}

function main() {
  const opts = parseArgs(process.argv.slice(2))
  if (opts.help) {
    printHelp()
    return
  }
  const result = checkRepo(opts.root)
  const failed = result.counts.error > 0 || (opts.strict && result.counts.warning > 0)
  result.failed = failed
  result.strict = opts.strict

  const markdown = toMarkdown(result, opts.strict)

  if (opts.reportPath) {
    writeFileSync(opts.reportPath, markdown + '\n', 'utf8')
  }

  if (opts.json) {
    console.log(JSON.stringify(result, null, 2))
  } else if (opts.github) {
    emitGithubAnnotations(result)
    console.log(
      `前端样式门禁：${failed ? '未通过' : '通过'}（error ${result.counts.error}，warning ${result.counts.warning}）`,
    )
    const summaryPath = process.env.GITHUB_STEP_SUMMARY
    if (summaryPath) {
      try {
        appendFileSync(summaryPath, markdown + '\n', 'utf8')
      } catch (error) {
        console.log(`::warning title=门禁报告写入失败::${escapeGithubData(String(error))}`)
      }
    }
  } else {
    console.log(toText(result, opts.strict))
  }

  process.exitCode = failed ? 1 : 0
}

main()
