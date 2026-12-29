import { get } from '../request'

export function getStatsOverview() {
  return get('/admin/stats/overview')
}

export function getStatsTrend(days = 7) {
  return get('/admin/stats/trend', { days })
}
