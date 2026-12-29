import { get, post, put, del } from './request'

export const listSessions = (params) => get('/sessions', params)

export const createSession = (data = {}) => post('/sessions', data)

export const getSession = (id) => get(`/sessions/${id}`)

export const updateSession = (id, data) => put(`/sessions/${id}`, data)

export const renameSession = (id, title) => put(`/sessions/${id}/rename`, { title })

export const deleteSession = (id) => del(`/sessions/${id}`)

export const listMessages = (id, params) => get(`/sessions/${id}/messages`, params)
