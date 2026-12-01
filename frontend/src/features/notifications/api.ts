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

/** Canaux de notification de l'utilisateur connecté (US-072) */
export interface NotificationPreferences {
  recipient: string
  inApp: boolean
  email: boolean
  emailAddress: string | null
}

export interface UpdatePreferencesRequest {
  inApp: boolean
  email: boolean
  /** Vide : adresse de la fiche employé (ou du service IT) */
  emailAddress?: string | null
}

export const preferenceKeys = {
  mine: ['notifications', 'preferences'] as const,
}

export function useNotificationPreferences(enabled = true) {
  return useQuery({
    queryKey: preferenceKeys.mine,
    queryFn: ({ signal }) => request<NotificationPreferences>('/notifications/preferences', { signal }),
    enabled,
  })
}

export function useUpdateNotificationPreferences() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: UpdatePreferencesRequest) =>
      request<NotificationPreferences>('/notifications/preferences', { method: 'PUT', body }),
    onSuccess: (saved) => queryClient.setQueryData(preferenceKeys.mine, saved),
    meta: { handledStatuses: [400], successMessage: 'Préférences enregistrées' },
  })
}

/** Page ou onglet vers lequel naviguer au clic sur une notification, ou null si elle ne renvoie vers rien. */
export function notificationLink(notification: AppNotification): string | null {
  const event = notification.eventType?.toLowerCase() ?? ''
  const category = notification.category?.toUpperCase() ?? ''

  if (event.startsWith('asset.warranty.')) {
    const equipmentId = notification.referenceId
    return equipmentId && /^\d+$/.test(equipmentId)
      ? `/equipments/${encodeURIComponent(equipmentId)}?tab=warranty`
      : '/warranties'
  }

  // Warranty renewal events also carry the MAINTENANCE category for compatibility.
  if (category === 'WARRANTY' || event.startsWith('warranty.')) {
    return '/warranties'
  }

  // 1. Interventions spécifiques : renvoie vers la page détaillée de l'intervention
  if (event.startsWith('maintenance.intervention') && notification.referenceId) {
    return `/interventions/${encodeURIComponent(notification.referenceId)}`
  }

  // 2. Événements ou catégorie de maintenance -> onglet Interventions
  if (category === 'MAINTENANCE' || event.startsWith('maintenance.')) {
    if (notification.referenceId && notification.referenceId.startsWith('INT-')) {
      return `/interventions/${encodeURIComponent(notification.referenceId)}`
    }
    return '/interventions'
  }

  // 3. Événements ou catégorie d'affectation -> onglet Affectations
  if (
    category === 'ASSIGNMENT' ||
    event.startsWith('asset.equipment.assigned') ||
    event.startsWith('asset.equipment.returned') ||
    event.startsWith('asset.assignment')
  ) {
    return '/assignments'
  }

  // 4. Événements ou catégorie d'équipement -> onglet Équipements
  if (category === 'EQUIPMENT' || event.startsWith('asset.equipment.')) {
    return '/equipments'
  }

  // 5. Événements ou catégorie d'employé -> onglet Employés
  if (category === 'EMPLOYEE' || event.startsWith('employee.')) {
    return '/employees'
  }

  return null
}
