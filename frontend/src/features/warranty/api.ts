import { useQuery } from '@tanstack/react-query'
import { request } from '../../lib/api'
import type { WarrantyCoverage, WarrantyDetails } from '../../types/api'

export const warrantyKeys = {
  coverage: (equipmentId: number) => ['warranty', 'coverage', equipmentId] as const,
  details: (equipmentId: number) => ['warranty', 'details', equipmentId] as const,
}

/** Couverture de garantie, vérifiée par le Warranty Service (SOAP) via l'Asset Service. */
export function useWarrantyCoverage(equipmentId: number) {
  return useQuery({
    queryKey: warrantyKeys.coverage(equipmentId),
    queryFn: ({ signal }) => request<WarrantyCoverage>(`/equipments/${equipmentId}/warranty`, { signal }),
    // L'écran affiche lui-même l'indisponibilité du service (503 / circuit ouvert)
    meta: { silent: true },
    retry: false,
  })
}

export function useWarrantyDetails(equipmentId: number, enabled: boolean) {
  return useQuery({
    queryKey: warrantyKeys.details(equipmentId),
    queryFn: ({ signal }) => request<WarrantyDetails>(`/equipments/${equipmentId}/warranty/details`, { signal }),
    enabled,
    meta: { silent: true },
    retry: false,
  })
}
