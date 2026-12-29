import { get, post, put, del } from './request'

export const listAppointments = (params) => get('/appointments', params)

export const getAppointment = (id) => get(`/appointments/${id}`)

export const createAppointment = (data) => post('/appointments', data)

export const updateAppointment = (id, data) => put(`/appointments/${id}`, data)

export const updateAppointmentStatus = (id, status) => put(`/appointments/${id}/status`, { status })

export const deleteAppointment = (id) => del(`/appointments/${id}`)
