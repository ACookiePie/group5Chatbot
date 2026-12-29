import { get, put } from '../request'

export function listUsers(params) {
  return get('/admin/users', params)
}

export function getUser(id) {
  return get(`/admin/users/${id}`)
}

export function updateUserStatus(id, status) {
  return put(`/admin/users/${id}/status`, { status })
}

export function resetUserPassword(id, password) {
  return put(`/admin/users/${id}/password`, password ? { password } : {})
}

export function updateUserRole(id, role) {
  return put(`/admin/users/${id}/role`, { role })
}
