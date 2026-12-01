import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError, request, requestWithMeta } from '../../lib/api'
import type {
  EquipmentRequest,
  EquipmentRecommendationsResponse,
  EquipmentResponse,
  EquipmentStatus,
  EquipmentType,
  Versioned,
} from '../../types/api'

export interface EquipmentFilters {
  status?: EquipmentStatus | ''
  type?: EquipmentType | ''
}

/** Requête paginée côté serveur (US-012) : recherche, tri et page en plus des filtres. */
export interface EquipmentPageQuery extends EquipmentFilters {
  q?: string
  page: number
  size: number
  /** `champ,asc` ou `champ,desc` */
  sort?: string
}

export interface EquipmentPage {
  items: EquipmentResponse[]
  total: number
}

export const equipmentKeys = {
  all: ['equipments'] as const,
  lists: ['equipments', 'list'] as const,
  list: (filters: EquipmentFilters = {}) => ['equipments', 'list', filters] as const,
  page: (query: EquipmentPageQuery) => ['equipments', 'list', 'page', query] as const,
  detail: (id: number) => ['equipments', 'detail', id] as const,
}

function requireEtag(etag: string | null): string {
  // Sans ETag, aucune écriture ne serait possible : c'est une erreur de configuration (CORS de la Gateway)
  if (!etag) {
    throw new ApiError({
      status: 0,
      title: 'ETag absent',
      detail: "La réponse ne contient pas d'en-tête ETag : vérifiez l'exposition CORS de la Gateway.",
    })
  }
  return etag
}

export async function fetchEquipment(id: number): Promise<Versioned<EquipmentResponse>> {
  const { data, etag } = await requestWithMeta<EquipmentResponse>(`/equipments/${id}`)
  return { data, etag: requireEtag(etag) }
}

export function useEquipments(filters: EquipmentFilters = {}) {
  return useQuery({
    queryKey: equipmentKeys.list(filters),
    queryFn: ({ signal }) => request<EquipmentResponse[]>('/equipments', { query: { ...filters }, signal }),
  })
}

export function fetchEquipmentRecommendations(type: EquipmentType, signal?: AbortSignal) {
  return request<EquipmentRecommendationsResponse>('/equipments/recommendations', {
    query: { type, limit: 5 },
    signal,
  })
}

/** Équipement et ETag de la version lue, mis en cache ensemble. */
export function useEquipment(id: number) {
  return useQuery({
    queryKey: equipmentKeys.detail(id),
    queryFn: () => fetchEquipment(id),
    enabled: Number.isFinite(id),
  })
}

export function useCreateEquipment() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async (body: EquipmentRequest): Promise<Versioned<EquipmentResponse>> => {
      const { data, etag } = await requestWithMeta<EquipmentResponse>('/equipments', { method: 'POST', body })
      return { data, etag: requireEtag(etag) }
    },
    onSuccess: (created) => {
      queryClient.setQueryData(equipmentKeys.detail(created.data.id), created)
      void queryClient.invalidateQueries({ queryKey: equipmentKeys.lists })
    },
    meta: { handledStatuses: [400, 409], successMessage: 'Équipement créé' },
  })
}

interface UpdateEquipmentVariables {
  id: number
  body: EquipmentRequest
  /** ETag de la version sur laquelle l'utilisateur a travaillé */
  etag: string
}

/** PUT avec If-Match : un 412 signale qu'un autre utilisateur a modifié l'équipement entre-temps. */
export function useUpdateEquipment() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: async ({ id, body, etag }: UpdateEquipmentVariables): Promise<Versioned<EquipmentResponse>> => {
      const response = await requestWithMeta<EquipmentResponse>(`/equipments/${id}`, {
        method: 'PUT',
        body,
        ifMatch: etag,
      })
      return { data: response.data, etag: requireEtag(response.etag) }
    },
    onSuccess: (updated) => {
      queryClient.setQueryData(equipmentKeys.detail(updated.data.id), updated)
      void queryClient.invalidateQueries({ queryKey: equipmentKeys.lists })
    },
    meta: { handledStatuses: [400, 409, 412], successMessage: 'Équipement mis à jour' },
  })
}

export function useDeleteEquipment() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ id, etag }: { id: number; etag: string }) =>
      request<void>(`/equipments/${id}`, { method: 'DELETE', ifMatch: etag }),
    onSuccess: (_data, { id }) => {
      queryClient.removeQueries({ queryKey: equipmentKeys.detail(id) })
      void queryClient.invalidateQueries({ queryKey: equipmentKeys.lists })
    },
    meta: { handledStatuses: [412], successMessage: 'Équipement supprimé' },
  })
}

/** Corps de PUT à partir de l'équipement lu, avec les champs modifiés. */
export function toEquipmentRequest(
  equipment: EquipmentResponse,
  changes: Partial<EquipmentRequest> = {},
): EquipmentRequest {
  const manualStatus = equipment.status === 'AVAILABLE' || equipment.status === 'RETIRED' ? equipment.status : null
  return {
    assetTag: equipment.assetTag,
    name: equipment.name,
    type: equipment.type,
    serialNumber: equipment.serialNumber,
    brand: equipment.brand,
    model: equipment.model,
    purchaseDate: equipment.purchaseDate,
    status: manualStatus,
    ...changes,
  }
}

export async function fetchEquipmentPage(query: EquipmentPageQuery, signal?: AbortSignal): Promise<EquipmentPage> {
  const { data, headers } = await requestWithMeta<EquipmentResponse[]>('/equipments', { query: { ...query }, signal })
  const total = Number(headers.get('X-Total-Count'))
  // Sans l'en-tête (CORS de la Gateway non à jour), on retombe sur la taille de la page reçue
  return { items: data, total: Number.isFinite(total) && headers.has('X-Total-Count') ? total : data.length }
}

/** Une page d'équipements ; garde la page précédente affichée pendant le chargement de la suivante. */
export function useEquipmentPage(query: EquipmentPageQuery) {
  return useQuery({
    queryKey: equipmentKeys.page(query),
    queryFn: ({ signal }) => fetchEquipmentPage(query, signal),
    placeholderData: keepPreviousData,
  })
}
