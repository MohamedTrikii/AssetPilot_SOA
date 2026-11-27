import { QueryClientProvider } from '@tanstack/react-query'
import { act, renderHook } from '@testing-library/react'
import type { ReactNode } from 'react'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createQueryClient } from '../../lib/queryClient'
import type { InterventionInfo } from '../../types/api'
import { interventionKeys } from './api'
import { useInterventionStream } from './useInterventionStream'

/** EventSource simulé : jsdom n'en fournit pas, et on pilote les événements à la main. */
class FakeEventSource {
  static instances: FakeEventSource[] = []
  readonly url: string
  onopen: (() => void) | null = null
  closed = false
  private listeners = new Map<string, ((event: Event) => void)[]>()

  constructor(url: string) {
    this.url = url
    FakeEventSource.instances.push(this)
  }

  addEventListener(type: string, listener: (event: Event) => void) {
    this.listeners.set(type, [...(this.listeners.get(type) ?? []), listener])
  }

  close() {
    this.closed = true
  }

  emit(type: string, data?: unknown) {
    const event = data === undefined ? new Event(type) : new MessageEvent(type, { data: JSON.stringify(data) })
    this.listeners.get(type)?.forEach((listener) => listener(event))
  }
}

const intervention: InterventionInfo = {
  id: 'INT-1',
  maintenanceRequestId: 'REQ-1',
  assetTag: 'AST-001',
  scheduledAt: '2026-12-01T09:00:00Z',
  status: 'SCHEDULED',
}

function setup(enabled = true) {
  const queryClient = createQueryClient()
  queryClient.setQueryData(interventionKeys.detail('INT-1'), intervention)
  const wrapper = ({ children }: { children: ReactNode }) => (
    <QueryClientProvider client={queryClient}>{children}</QueryClientProvider>
  )
  const hook = renderHook(({ on }) => useInterventionStream('INT-1', on), { wrapper, initialProps: { on: enabled } })
  return { ...hook, queryClient }
}

const current = () => FakeEventSource.instances[FakeEventSource.instances.length - 1]

describe('useInterventionStream', () => {
  beforeEach(() => {
    FakeEventSource.instances = []
    vi.stubGlobal('EventSource', FakeEventSource)
  })
  afterEach(() => vi.unstubAllGlobals())

  it('ouvre le flux de la Gateway et affiche les changements de statut', () => {
    const { result, queryClient } = setup()
    expect(current().url).toBe('http://localhost:8083/api/v1/interventions/INT-1/status-stream')
    expect(result.current.state).toBe('connecting')

    act(() => {
      current().onopen?.()
      current().emit('status', { interventionId: 'INT-1', previousStatus: null, currentStatus: 'SCHEDULED', changedAt: '2026-11-25T10:00:00Z' })
      current().emit('status', { interventionId: 'INT-1', previousStatus: 'SCHEDULED', currentStatus: 'IN_PROGRESS', changedAt: '2026-11-25T10:05:00Z' })
    })

    expect(result.current.state).toBe('open')
    expect(result.current.events.map((e) => e.currentStatus)).toEqual(['SCHEDULED', 'IN_PROGRESS'])
    // Le cache de l'intervention suit le flux
    expect(queryClient.getQueryData<InterventionInfo>(interventionKeys.detail('INT-1'))?.status).toBe('IN_PROGRESS')
  })

  it("ferme le flux à la fin de l'intervention, sans se reconnecter", () => {
    const { result } = setup()
    act(() => {
      current().emit('status', { interventionId: 'INT-1', previousStatus: 'IN_PROGRESS', currentStatus: 'COMPLETED', changedAt: '2026-11-25T11:00:00Z' })
      // L'erreur native qui suit la fermeture côté serveur est ignorée
      current().emit('error')
    })
    expect(result.current.state).toBe('done')
    expect(result.current.error).toBeNull()
    expect(current().closed).toBe(true)
    expect(FakeEventSource.instances).toHaveLength(1)
  })

  it("affiche l'événement error envoyé par le serveur", () => {
    const { result } = setup()
    act(() => current().emit('error', { service: 'Maintenance Service', code: 'UNAVAILABLE', message: 'Service indisponible' }))
    expect(result.current.state).toBe('error')
    expect(result.current.error).toBe('Maintenance Service : Service indisponible (UNAVAILABLE)')
    expect(current().closed).toBe(true)
  })

  it('ferme la connexion au démontage', () => {
    const { unmount } = setup()
    const source = current()
    unmount()
    expect(source.closed).toBe(true)
  })

  it("n'ouvre rien tant que le suivi est désactivé", () => {
    const { result } = setup(false)
    expect(FakeEventSource.instances).toHaveLength(0)
    expect(result.current.state).toBe('idle')
  })
})
