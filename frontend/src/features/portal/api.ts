import { useQuery } from '@tanstack/react-query'
import { useState } from 'react'
import { request } from '../../lib/api'
import { useAuth } from '../../lib/useAuth'
import type { MyEquipment, MyTicket } from '../../types/api'

export const portalKeys = {
  all: ['me'] as const,
  equipments: (employeeId: number | null) => ['me', 'equipments', employeeId] as const,
  tickets: (employeeId: number | null) => ['me', 'tickets', employeeId] as const,
}

const DEMO_EMPLOYEE_KEY = 'assetpilot.portal.employeeId'

/**
 * Employé du portail : celui du compte connecté quand la sécurité est activée (la Gateway transmet son
 * identité), sinon un employé choisi à la main pour la démonstration (`?employeeId=` côté API).
 */
export function usePortalEmployee() {
  const auth = useAuth()
  const [demoId, setDemoIdState] = useState<number>(() => Number(localStorage.getItem(DEMO_EMPLOYEE_KEY)) || 1)
  if (auth.mode === 'enabled') {
    return { employeeId: auth.user?.employeeId ?? null, securityEnabled: true, setDemoId: () => {} }
  }
  const setDemoId = (id: number) => {
    localStorage.setItem(DEMO_EMPLOYEE_KEY, String(id))
    setDemoIdState(id)
  }
  return { employeeId: demoId, securityEnabled: false, setDemoId }
}

/** Sans sécurité, l'employé passe en paramètre ; avec, la Gateway l'impose et le paramètre est ignoré. */
function portalPath(path: string, employeeId: number | null, securityEnabled: boolean) {
  return securityEnabled || employeeId === null ? path : `${path}?employeeId=${employeeId}`
}

export function useMyEquipments(employeeId: number | null, securityEnabled: boolean) {
  return useQuery({
    queryKey: portalKeys.equipments(employeeId),
    queryFn: ({ signal }) => request<MyEquipment[]>(portalPath('/me/equipments', employeeId, securityEnabled), { signal }),
    enabled: employeeId !== null,
  })
}

export function useMyTickets(employeeId: number | null, securityEnabled: boolean) {
  return useQuery({
    queryKey: portalKeys.tickets(employeeId),
    queryFn: ({ signal }) => request<MyTicket[]>(portalPath('/me/tickets', employeeId, securityEnabled), { signal }),
    enabled: employeeId !== null,
  })
}
