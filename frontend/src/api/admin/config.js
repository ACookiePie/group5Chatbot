import { get, put } from '../request'

export function getPlatformConfig() {
  return get('/admin/config')
}

export function updatePlatformConfig(payload) {
  return put('/admin/config', payload)
}
