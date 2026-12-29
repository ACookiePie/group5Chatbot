export function formatDateTime(value) {
  if (!value) return '—'
  const normalized = typeof value === 'string' && /^\d{4}-\d{2}-\d{2} \d{2}:/.test(value)
    ? value.replace(' ', 'T')
    : value
  const date = new Date(normalized)
  if (Number.isNaN(date.getTime())) return value
  return new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false,
  }).format(date)
}

export function formatDate(value) {
  if (!value) return '—'
  return String(value).replaceAll('-', '.')
}

export function avatarInitial(name) {
  return String(name || '问').trim().slice(0, 1).toUpperCase()
}
