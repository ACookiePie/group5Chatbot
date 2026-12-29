export const GENDER_OPTIONS = [
  { value: 'UNSPECIFIED', label: '未填写' },
  { value: 'FEMALE', label: '女' },
  { value: 'MALE', label: '男' },
  { value: 'OTHER', label: '其他' },
]

export const GENDER_LABELS = Object.fromEntries(GENDER_OPTIONS.map((item) => [item.value, item.label]))

export const CONSTITUTION_OPTIONS = [
  { value: 'UNKNOWN', label: '未评估', note: '尚未记录体质倾向' },
  { value: 'BALANCED', label: '平和质', note: '阴阳气血较为协调' },
  { value: 'QI_DEFICIENCY', label: '气虚质', note: '容易疲乏、气短' },
  { value: 'YANG_DEFICIENCY', label: '阳虚质', note: '畏寒怕冷' },
  { value: 'YIN_DEFICIENCY', label: '阴虚质', note: '口燥咽干' },
  { value: 'PHLEGM_DAMPNESS', label: '痰湿质', note: '形体偏胖、易困倦' },
  { value: 'DAMP_HEAT', label: '湿热质', note: '面部易出油' },
  { value: 'BLOOD_STASIS', label: '血瘀质', note: '肤色偏暗' },
  { value: 'QI_STAGNATION', label: '气郁质', note: '情绪敏感' },
  { value: 'SPECIAL_DIATHESIS', label: '特禀质', note: '易过敏' },
]

export const CONSTITUTION_LABELS = Object.fromEntries(
  CONSTITUTION_OPTIONS.map((item) => [item.value, item.label]),
)

export const MEMBER_STATUS_OPTIONS = [
  { value: 'ACTIVE', label: '正常' },
  { value: 'DISABLED', label: '停用' },
]

export const MEMBER_STATUS_LABELS = Object.fromEntries(
  MEMBER_STATUS_OPTIONS.map((item) => [item.value, item.label]),
)

export const FOCUS_AREA_SUGGESTIONS = [
  '四季调养',
  '食疗养生',
  '中药常识',
  '经络穴位',
  '睡眠调养',
  '情志调养',
  '传统功法',
  '体质调养',
]

export const ROLE_LABELS = {
  ADMIN: '管理员',
  USER: '普通用户',
}
