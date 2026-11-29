import { useQueryClient } from '@tanstack/react-query'
import { enqueueSnackbar } from 'notistack'
import { useEffect } from 'react'
import { buildStreamUrl } from '../../lib/api'
import { MESSAGE_EVENT_TYPE, messageKeys } from '../messages/api'
import { notificationKeys, type AppNotification } from './api'

/** Délai avant de rouvrir le flux après une coupure (service redémarré, jeton renouvelé…) */
export const RECONNECT_DELAY_MS = 5_000

/**
 * Notifications en temps réel (SSE de l'Asset Service, alimenté par le streaming gRPC du
 * Notification Service). Chaque nouvelle notification rafraîchit la cloche et s'affiche brièvement.
 * Après une coupure, le flux est rouvert avec une URL neuve : le jeton d'accès a pu être renouvelé.
 */
export function useNotificationStream(enabled = true): void {
  const queryClient = useQueryClient()

  useEffect(() => {
    if (!enabled) return
    let source: EventSource | null = null
    let retry: ReturnType<typeof setTimeout> | undefined
    let stopped = false

    const open = () => {
      source = new EventSource(buildStreamUrl('/notifications/stream'))
      source.addEventListener('notification', (message: MessageEvent<string>) => {
        const notification = JSON.parse(message.data) as AppNotification
        void queryClient.invalidateQueries({ queryKey: notificationKeys.all })
        // Nouveau message de l'autre partie : le fil ouvert se met à jour (US-069)
        if (notification.eventType === MESSAGE_EVENT_TYPE && notification.referenceId) {
          void queryClient.invalidateQueries({ queryKey: messageKeys.thread(notification.referenceId) })
        }
        enqueueSnackbar(notification.title, { variant: 'info' })
      })
      // Coupure ou erreur envoyée par le serveur : fermeture puis réouverture différée
      source.addEventListener('error', () => {
        source?.close()
        if (!stopped) retry = setTimeout(open, RECONNECT_DELAY_MS)
      })
    }

    open()
    return () => {
      stopped = true
      clearTimeout(retry)
      source?.close()
    }
  }, [enabled, queryClient])
}
