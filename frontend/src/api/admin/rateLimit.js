import { get, put } from '../request'

export function listRateLimits() {
  return get('/admin/rate-limits')
}

export function updateRateLimit(dimension, payload) {
  return put(`/admin/rate-limits/${encodeURIComponent(dimension)}`, payload)
}
