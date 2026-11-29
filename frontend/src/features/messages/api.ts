import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { request } from '../../lib/api'

/** Message du fil d'une intervention (US-069) */
export interface InterventionMessage {
  id: string
  interventionId: string
  assetId: string | null
  /** it-service ou employee:<id> */
  author: string
  authorName: string | null
  body: string
  createdAt: string
  /** Écrit par l'utilisateur courant */
  mine: boolean
}

/** Type d'événement des notifications de message (Notification Service) */
export const MESSAGE_EVENT_TYPE = 'maintenance.intervention.message'

export const messageKeys = {
  thread: (interventionId: string) => ['interventions', interventionId, 'messages'] as const,
}

const path = (interventionId: string) => `/interventions/${encodeURIComponent(interventionId)}/messages`

export function useInterventionMessages(interventionId: string) {
  return useQuery({
    queryKey: messageKeys.thread(interventionId),
    queryFn: ({ signal }) => request<InterventionMessage[]>(path(interventionId), { signal }),
    enabled: interventionId.length > 0,
    meta: { silent: true },
  })
}

export function useSendMessage(interventionId: string) {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (body: string) =>
      request<InterventionMessage>(path(interventionId), { method: 'POST', body: { body } }),
    onSuccess: (message) => {
      queryClient.setQueryData<InterventionMessage[]>(messageKeys.thread(interventionId), (old) =>
        old?.some((m) => m.id === message.id) ? old : [...(old ?? []), message],
      )
    },
  })
}
