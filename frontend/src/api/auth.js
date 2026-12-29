import { get, post, put } from './request'

export function register(payload) {
  return post('/auth/register', payload)
}

export function login(payload) {
  return post('/auth/login', payload)
}

export function logout() {
  return post('/auth/logout')
}

export function getCurrentUser() {
  return get('/user/me')
}

export function updateProfile(payload) {
  return put('/user/profile', payload)
}

export function changePassword(payload) {
  return put('/user/password', payload)
}
