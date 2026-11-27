import { useSyncExternalStore } from 'react'
import type { MaintenanceTicket, WarrantyCoverage } from '../../types/api'

/**
 * L'API ne liste ni les demandes de maintenance ni les interventions : le front-end garde
 * en localStorage les tickets créés depuis ce navigateur pour pouvoir les retrouver.
 * L'état à jour de chaque intervention est toujours relu sur le serveur.
 */
export interface TrackedTicket {
  maintenanceRequestId: string
  equipmentId: number
  assetTag: string
  description: string
  createdAt: string
  warranty: WarrantyCoverage | null
  interventionId: string | null
}

const STORAGE_KEY = 'assetpilot.trackedTickets.v1'
const listeners = new Set<() => void>()
let cache: TrackedTicket[] | null = null

function read(): TrackedTicket[] {
  if (cache) return cache
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    const parsed: unknown = raw ? JSON.parse(raw) : []
    cache = Array.isArray(parsed) ? (parsed as TrackedTicket[]) : []
  } catch {
    cache = []
  }
  return cache
}

function write(tickets: TrackedTicket[]): void {
  cache = tickets
  localStorage.setItem(STORAGE_KEY, JSON.stringify(tickets))
  listeners.forEach((listener) => listener())
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener)
  const onStorage = (event: StorageEvent) => {
    // Synchronisation entre onglets
    if (event.key === STORAGE_KEY) {
      cache = null
      listener()
    }
  }
  window.addEventListener('storage', onStorage)
  return () => {
    listeners.delete(listener)
    window.removeEventListener('storage', onStorage)
  }
}

export const trackedTickets = {
  list: read,

  addTicket(ticket: MaintenanceTicket): void {
    const entry: TrackedTicket = {
      maintenanceRequestId: ticket.maintenanceRequest.id,
      equipmentId: ticket.equipmentId,
      assetTag: ticket.assetTag,
      description: ticket.maintenanceRequest.description,
      createdAt: ticket.maintenanceRequest.createdAt,
      warranty: ticket.warranty,
      interventionId: ticket.intervention?.id ?? null,
    }
    write([entry, ...read().filter((t) => t.maintenanceRequestId !== entry.maintenanceRequestId)])
  },

  setIntervention(maintenanceRequestId: string, interventionId: string): void {
    write(read().map((t) => (t.maintenanceRequestId === maintenanceRequestId ? { ...t, interventionId } : t)))
  },

  remove(maintenanceRequestId: string): void {
    write(read().filter((t) => t.maintenanceRequestId !== maintenanceRequestId))
  },

  /** Réinitialise le cache mémoire (tests) */
  reset(): void {
    cache = null
  },
}

export function useTrackedTickets(): TrackedTicket[] {
  return useSyncExternalStore(subscribe, read, () => [])
}
