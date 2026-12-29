import http from './http'

export function getMyMemberProfile() {
  return http.get('/members/me')
}

export function updateMyMemberProfile(payload) {
  return http.put('/members/me', payload)
}

export function searchMembers(params) {
  return http.get('/admin/members', { params })
}

export function getMember(id) {
  return http.get(`/admin/members/${id}`)
}

export function createMember(payload) {
  return http.post('/admin/members', payload)
}

export function updateMember(id, payload) {
  return http.put(`/admin/members/${id}`, payload)
}

export function deleteMember(id) {
  return http.delete(`/admin/members/${id}`)
}
