import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { request } from '../../lib/api'
import type { EmployeeRequest, EmployeeResponse } from '../../types/api'

export const employeeKeys = {
  all: ['employees'] as const,
  lists: ['employees', 'list'] as const,
  detail: (id: number) => ['employees', 'detail', id] as const,
}

export function useEmployees() {
  return useQuery({
    queryKey: employeeKeys.lists,
    queryFn: ({ signal }) => request<EmployeeResponse[]>('/employees', { signal }),
  })
}

export function useEmployee(id: number) {
  return useQuery({
    queryKey: employeeKeys.detail(id),
    queryFn: ({ signal }) => request<EmployeeResponse>(`/employees/${id}`, { signal }),
    enabled: Number.isFinite(id),
  })
}

export function useSaveEmployee() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, body }: { id?: number; body: EmployeeRequest }) =>
      id === undefined
        ? request<EmployeeResponse>('/employees', { method: 'POST', body })
        : request<EmployeeResponse>(`/employees/${id}`, { method: 'PUT', body }),
    onSuccess: (saved) => {
      queryClient.setQueryData(employeeKeys.detail(saved.id), saved)
      void queryClient.invalidateQueries({ queryKey: employeeKeys.lists })
    },
    // 409 : email déjà utilisé, ou écriture concurrente : affiché dans le formulaire
    meta: { handledStatuses: [400, 409], successMessage: 'Employé enregistré' },
  })
}

export function useDeleteEmployee() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: (id: number) => request<void>(`/employees/${id}`, { method: 'DELETE' }),
    onSuccess: (_data, id) => {
      queryClient.removeQueries({ queryKey: employeeKeys.detail(id) })
      void queryClient.invalidateQueries({ queryKey: employeeKeys.lists })
    },
    meta: { successMessage: 'Employé supprimé' },
  })
}

export function fullName(employee: Pick<EmployeeResponse, 'firstName' | 'lastName'>): string {
  return `${employee.firstName} ${employee.lastName}`
}
