import { del, get, post, put } from './request'

export function listInventory(params) {
  return get('/inventory', params)
}

export function getInventoryItem(id) {
  return get(`/inventory/${id}`)
}

export function createInventoryItem(payload) {
  return post('/inventory', payload)
}

export function updateInventoryItem(id, payload) {
  return put(`/inventory/${id}`, payload)
}

export function deleteInventoryItem(id) {
  return del(`/inventory/${id}`)
}

export function listInventoryFlows(params) {
  return get('/inventory-flows', params)
}

export function createInventoryFlow(payload) {
  return post('/inventory-flows', payload)
}
