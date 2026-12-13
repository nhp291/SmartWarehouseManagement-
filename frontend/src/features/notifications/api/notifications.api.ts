import { apiClient } from '@/lib/axios'
import type { ApiResponse, PageResponse } from '@/types/api'

export interface NotificationItem {
  id: number
  title: string
  message: string
  module: string
  referenceType: string | null
  referenceId: number | null
  read: boolean
  readAt: string | null
  createdAt: string
}

export async function listNotificationsApi(params: {
  unreadOnly: boolean
  page: number
  size: number
}): Promise<PageResponse<NotificationItem>> {
  const res = await apiClient.get<ApiResponse<PageResponse<NotificationItem>>>('/notifications', {
    params,
  })
  return res.data.data
}

export async function markNotificationReadApi(id: number): Promise<NotificationItem> {
  const res = await apiClient.patch<ApiResponse<NotificationItem>>(`/notifications/${id}/read`)
  return res.data.data
}

export async function markAllNotificationsReadApi(): Promise<{ updated: number }> {
  const res = await apiClient.post<ApiResponse<{ updated: number }>>('/notifications/read-all')
  return res.data.data
}

export async function hideNotificationApi(id: number): Promise<void> {
  await apiClient.delete(`/notifications/${id}`)
}
