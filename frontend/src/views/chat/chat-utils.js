export function compareMessageId(a, b) {
  const left = Number(a?.id)
  const right = Number(b?.id)
  if (Number.isFinite(left) && Number.isFinite(right)) return left - right
  return 0
}

export function mergeEarlierMessages(existing, incoming) {
  const current = existing || []
  const known = new Set(current.map((item) => String(item.id)))
  const added = (incoming || []).filter((item) => !known.has(String(item.id)))
  return [...added, ...current].sort(compareMessageId)
}

export function proposalResultText(raw) {
  if (!raw) return ''
  if (typeof raw === 'object') return raw.message || raw.error || JSON.stringify(raw)
  try {
    const parsed = JSON.parse(raw)
    return parsed?.message || parsed?.error || raw
  } catch {
    return raw
  }
}

export function nextProposalStatus(decision, code) {
  const numeric = Number(code)
  if (numeric === 60001) return 'EXPIRED'
  if (numeric === 60002) return 'PROCESSED'
  return decision === 'confirm' ? 'FAILED' : 'PROPOSED'
}
