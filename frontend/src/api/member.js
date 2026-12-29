import { del, get, post, put } from './request'

export function searchMembers(params) {
  return get('/admin/members', params)
}

export function getMemberOptions(params) {
  return get('/members/options', params)
}

export function getMember(id) {
  return get(`/admin/members/${id}`)
}

export function createMember(payload) {
  return post('/admin/members', payload)
}

export function updateMember(id, payload) {
  return put(`/admin/members/${id}`, payload)
}

export function deleteMember(id) {
  return del(`/admin/members/${id}`)
}
