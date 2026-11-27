import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { request } from '../../lib/api'
import type {
  AssignmentRequest,
  AssignmentResponse,
  AssignmentStatus,
  ReturnAssignmentRequest,
} from '../../types/api'
import { equipmentKeys } from '../equipments/api'

export interface AssignmentFilters {
  employeeId?: number
  equipmentId?: number
  status?: AssignmentStatus | ''
}

export const assignmentKeys = {
  all: ['assignments'] as const,
  list: (filters: AssignmentFilters = {}) => ['assignments', 'list', filters] as const,
}

export function useAssignments(filters: AssignmentFilters = {}) {
  return useQuery({
    queryKey: assignmentKeys.list(filters),
    queryFn: ({ signal }) => request<AssignmentResponse[]>('/assignments', { query: { ...filters }, signal }),
  })
}

/** Une affectation change le statut de l'équipement (ASSIGNED / AVAILABLE) : on rafraîchit les deux. */
function useInvalidateAfterAssignment() {
  const queryClient = useQueryClient()
  return (equipmentId: number) => {
    void queryClient.invalidateQueries({ queryKey: assignmentKeys.all })
    void queryClient.invalidateQueries({ queryKey: equipmentKeys.detail(equipmentId) })
    void queryClient.invalidateQueries({ queryKey: equipmentKeys.lists })
  }
}

export function useCreateAssignment() {
  const invalidate = useInvalidateAfterAssignment()
  return useMutation({
    mutationFn: (body: AssignmentRequest) =>
      request<AssignmentResponse>('/assignments', { method: 'POST', body }),
    onSuccess: (created) => invalidate(created.equipmentId),
    meta: { handledStatuses: [400, 409], successMessage: 'Équipement affecté' },
  })
}

export function useReturnAssignment() {
  const invalidate = useInvalidateAfterAssignment()
  return useMutation({
    mutationFn: ({ id, body }: { id: number; body: ReturnAssignmentRequest }) =>
      request<AssignmentResponse>(`/assignments/${id}/return`, { method: 'PATCH', body }),
    onSuccess: (returned) => invalidate(returned.equipmentId),
    meta: { handledStatuses: [400, 409], successMessage: 'Équipement restitué' },
  })
}

export function useDeleteAssignment() {
  const invalidate = useInvalidateAfterAssignment()
  return useMutation({
    mutationFn: ({ id }: { id: number; equipmentId: number }) =>
      request<void>(`/assignments/${id}`, { method: 'DELETE' }),
    onSuccess: (_data, { equipmentId }) => invalidate(equipmentId),
    meta: { successMessage: 'Affectation supprimée' },
  })
}
