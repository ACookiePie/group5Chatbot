import { post } from './request'

export function uploadImage(file) {
  const form = new FormData()
  form.append('file', file)
  return post('/upload/image', form)
}
