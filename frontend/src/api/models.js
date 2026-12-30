import { get } from './request'

export const listModels = () => get('/models')
export const listModelCatalog = () => get('/models/catalog')
