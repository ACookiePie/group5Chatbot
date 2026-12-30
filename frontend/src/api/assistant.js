import { post } from './request'

export const confirmAction = (actionId) => post(`/assistant/actions/${actionId}/confirm`)
export const rejectAction = (actionId) => post(`/assistant/actions/${actionId}/reject`)
