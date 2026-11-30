import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { request } from '../../lib/api'
import type { ExpiringWarrantyItem, WarrantyCoverage, WarrantyDetails, WarrantyRenewalRequest } from '../../types/api'

export const warrantyKeys = {
  coverage: (equipmentId: number) => ['warranty', 'coverage', equipmentId] as const,
  details: (equipmentId: number) => ['warranty', 'details', equipmentId] as const,
  expiring: (days?: number) => ['warranty', 'expiring', days ?? 30] as const,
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

/**
 * Liste des équipements dont la garantie expire bientôt ou est expirée (US-121).
 * @param days Fenêtre d'expiration en jours (1 à 365, défaut 30)
 */
export function useExpiringWarranties(days = 30) {
  return useQuery({
    queryKey: warrantyKeys.expiring(days),
    queryFn: ({ signal }) =>
      request<ExpiringWarrantyItem[]>(`/equipments/warranty-expiring?days=${days}`, { signal }),
    meta: { silent: true },
    retry: false,
  })
}

/**
 * Renouveler / enregistrer un contrat de garantie.
 */
export function useRenewWarranty() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({
      equipmentId,
      renewal,
    }: {
      equipmentId?: number
      assetTag: string
      renewal: WarrantyRenewalRequest
    }) => {
      // Pour les équipements existants, si un endpoint de renouvellement dédié est disponible
      // ou en invoquant l'enregistrement de garantie SOAP via l'API Gateway / Asset Service
      const url = equipmentId
        ? `/equipments/${equipmentId}/warranty`
        : `/equipments/warranty-renew`
      return request<WarrantyCoverage>(url, {
        method: 'POST',
        body: JSON.stringify(renewal),
      })
    },
    onSuccess: (_, variables) => {
      if (variables.equipmentId) {
        void queryClient.invalidateQueries({ queryKey: warrantyKeys.coverage(variables.equipmentId) })
        void queryClient.invalidateQueries({ queryKey: warrantyKeys.details(variables.equipmentId) })
      }
      void queryClient.invalidateQueries({ queryKey: ['warranty', 'expiring'] })
    },
  })
}
