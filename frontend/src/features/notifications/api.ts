import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { request } from '../../lib/api'

/** Notification d'un employé ou du service IT (Notification Service, relayé par l'Asset Service) */
export interface AppNotification {
  id: string
  recipient: string
  category: 'MAINTENANCE' | 'ASSIGNMENT' | string
  eventType: string
  title: string
  message: string
  assetId: string | null
  referenceId: string | null
  createdAt: string
  read: boolean
  readAt: string | null
}

export interface NotificationList {
  notifications: AppNotification[]
  unreadCount: number
}

export const notificationKeys = {
  all: ['notifications'] as const,
  list: () => ['notifications', 'list'] as const,
}

/**
 * Notifications de l'utilisateur connecté. La boîte (employé ou service IT) est choisie côté serveur
 * à partir du compte ; sans sécurité, c'est celle du service IT.
 * Pas de notification d'erreur globale : la cloche affiche elle-même l'indisponibilité du service.
 */
export function useNotifications() {
  return useQuery({
    queryKey: notificationKeys.list(),
    queryFn: ({ signal }) => request<NotificationList>('/notifications', { query: { limit: 30 }, signal }),
    meta: { silent: true },
    retry: false,
    // Filet de sécurité si le flux temps réel est coupé
    refetchInterval: 60_000,
  })
}

export function useMarkAsRead() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: string) =>
      request<AppNotification>(`/notifications/${encodeURIComponent(id)}/read`, { method: 'PATCH' }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: notificationKeys.all }),
    meta: { silent: true },
  })
}

export function useMarkAllAsRead() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: () => request<{ updatedCount: number }>('/notifications/read-all', { method: 'POST' }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: notificationKeys.all }),
  })
}

/** Page à ouvrir depuis une notification, ou null si elle ne renvoie vers rien. */
export function notificationLink(notification: AppNotification): string | null {
  if (notification.eventType.startsWith('maintenance.intervention') && notification.referenceId) {
    return `/interventions/${encodeURIComponent(notification.referenceId)}`
  }
  return null
}
