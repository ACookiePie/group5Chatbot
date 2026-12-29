import http from './http'

export function register(payload) {
  return http.post('/auth/register', payload)
}

export function login(payload) {
  return http.post('/auth/login', payload)
}

export function logout() {
  return http.post('/auth/logout')
}

export function getCurrentUser() {
  return http.get('/user/me')
}

export function updateProfile(payload) {
  return http.put('/user/profile', payload)
}

export function changePassword(payload) {
  return http.put('/user/password', payload)
}
