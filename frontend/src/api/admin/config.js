import { get, post, put } from '../request'

export function getPlatformConfig() {
  return get('/admin/config')
}

export function updatePlatformConfig(payload) {
  return put('/admin/config', payload)
}

export function fetchPlatformModels(payload) {
  return post('/admin/config/models/fetch', payload)
}
