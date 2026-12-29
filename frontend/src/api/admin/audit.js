import { get } from '../request'

export function listAuditLogs(params) {
  return get('/admin/audit', params)
}
