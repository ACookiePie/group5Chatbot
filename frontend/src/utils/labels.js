export const GENDER_OPTIONS = [
  { value: '', label: '未填写' },
  { value: '女', label: '女' },
  { value: '男', label: '男' },
  { value: '其他', label: '其他' },
]

export const GENDER_LABELS = {
  '': '未填写',
  女: '女',
  男: '男',
  其他: '其他',
}

export const MEMBER_LEVEL_OPTIONS = ['普通', '银卡', '金卡', '重点']

export const MEMBER_TAG_SUGGESTIONS = [
  '四季调养',
  '食疗养生',
  '中药常识',
  '经络穴位',
  '睡眠调养',
  '情志调养',
  '传统功法',
  '重点回访',
]

export const ROLE_LABELS = {
  admin: '管理员',
  user: '普通用户',
  ADMIN: '管理员',
  USER: '普通用户',
}

export function roleLabel(role) {
  return ROLE_LABELS[role] || ROLE_LABELS[String(role || '').toLowerCase()] || '用户'
}
