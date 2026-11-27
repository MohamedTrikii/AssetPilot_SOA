import { useMutation, useQueries, useQuery, useQueryClient } from '@tanstack/react-query'
import { request } from '../../lib/api'
import type {
  CreateMaintenanceRequest,
  InterventionInfo,
  InterventionStatus,
  MaintenanceTicket,
} from '../../types/api'
import { equipmentKeys } from '../equipments/api'
import { warrantyKeys } from '../warranty/api'
import { trackedTickets } from './trackedTickets'

export const interventionKeys = {
  detail: (id: string) => ['interventions', id] as const,
}

export function useIntervention(id: string) {
  return useQuery({
    queryKey: interventionKeys.detail(id),
    queryFn: ({ signal }) => request<InterventionInfo>(`/interventions/${encodeURIComponent(id)}`, { signal }),
    enabled: id.length > 0,
  })
}

/** État à jour de plusieurs interventions suivies */
export function useInterventions(ids: string[]) {
  return useQueries({
    queries: ids.map((id) => ({
      queryKey: interventionKeys.detail(id),
      queryFn: ({ signal }: { signal: AbortSignal }) =>
        request<InterventionInfo>(`/interventions/${encodeURIComponent(id)}`, { signal }),
      meta: { silent: true },
    })),
  })
}

/**
 * Déclarer une panne : l'Asset Service vérifie la garantie (SOAP), crée la demande et,
 * si une date est fournie, planifie l'intervention (gRPC). L'équipement passe IN_MAINTENANCE.
 */
export function useDeclareBreakdown() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ equipmentId, body }: { equipmentId: number; body: CreateMaintenanceRequest }) =>
      request<MaintenanceTicket>(`/equipments/${equipmentId}/maintenance-requests`, { method: 'POST', body }),
    onSuccess: (ticket) => {
      trackedTickets.addTicket(ticket)
      if (ticket.intervention) queryClient.setQueryData(interventionKeys.detail(ticket.intervention.id), ticket.intervention)
      queryClient.setQueryData(warrantyKeys.coverage(ticket.equipmentId), ticket.warranty)
      void queryClient.invalidateQueries({ queryKey: equipmentKeys.detail(ticket.equipmentId) })
      void queryClient.invalidateQueries({ queryKey: equipmentKeys.lists })
    },
    meta: { handledStatuses: [400, 409], successMessage: 'Panne déclarée' },
  })
}

export function useScheduleIntervention() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ maintenanceRequestId, scheduledAt }: { maintenanceRequestId: string; scheduledAt: string }) =>
      request<InterventionInfo>(`/maintenance-requests/${encodeURIComponent(maintenanceRequestId)}/interventions`, {
        method: 'POST',
        body: { scheduledAt },
      }),
    onSuccess: (intervention, { maintenanceRequestId }) => {
      trackedTickets.setIntervention(maintenanceRequestId, intervention.id)
      queryClient.setQueryData(interventionKeys.detail(intervention.id), intervention)
    },
    meta: { handledStatuses: [400, 409], successMessage: 'Intervention planifiée' },
  })
}

export function useUpdateInterventionStatus() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, status }: { id: string; status: InterventionStatus }) =>
      request<InterventionInfo>(`/interventions/${encodeURIComponent(id)}/status`, {
        method: 'PATCH',
        body: { status },
      }),
    onSuccess: (intervention) => {
      queryClient.setQueryData(interventionKeys.detail(intervention.id), intervention)
      // Fin d'intervention : l'équipement peut quitter IN_MAINTENANCE
      void queryClient.invalidateQueries({ queryKey: equipmentKeys.all })
    },
  })
}
