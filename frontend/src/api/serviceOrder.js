import { get, post, put, del } from './request'

export const listServiceOrders = (params) => get('/service-orders', params)

export const getServiceOrder = (id) => get(`/service-orders/${id}`)

export const createServiceOrder = (data) => post('/service-orders', data)

export const updateServiceOrder = (id, data) => put(`/service-orders/${id}`, data)

export const updateServiceOrderStatus = (id, status) => put(`/service-orders/${id}/status`, { status })

export const deleteServiceOrder = (id) => del(`/service-orders/${id}`)
