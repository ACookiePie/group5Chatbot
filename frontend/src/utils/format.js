export function formatDateTime(value) {
  if (!value) return '—'
  const date = new Date(value)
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
