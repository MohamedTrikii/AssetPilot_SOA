import { useQueryClient } from '@tanstack/react-query'
import { useEffect, useState } from 'react'
import { buildStreamUrl } from '../../lib/api'
import { isFinalInterventionStatus } from '../../lib/labels'
import type { InterventionInfo, InterventionStatusEvent, StreamErrorEvent } from '../../types/api'
import { interventionKeys } from './api'

export type StreamState = 'idle' | 'connecting' | 'open' | 'done' | 'error'

export interface InterventionStream {
  events: InterventionStatusEvent[]
  state: StreamState
  /** Erreur envoyée par le serveur (événement `error`) ou perte de connexion */
  error: string | null
}

/** État d'une connexion, rattaché à l'intervention suivie */
interface Connection {
  interventionId: string
  events: InterventionStatusEvent[]
  state: Exclude<StreamState, 'idle' | 'connecting'> | null
  error: string | null
}

const IDLE: InterventionStream = { events: [], state: 'idle', error: null }

/**
 * Suivi en temps réel d'une intervention : flux SSE de l'Asset Service, alimenté par le
 * server-streaming gRPC du Maintenance Service. Une seule connexion par montage (y compris sous
 * StrictMode) ; elle est fermée au démontage, à la fin de l'intervention ou après une erreur,
 * sans reconnexion automatique en boucle.
 */
export function useInterventionStream(interventionId: string, enabled = true): InterventionStream {
  const queryClient = useQueryClient()
  const [connection, setConnection] = useState<Connection | null>(null)

  useEffect(() => {
    if (!enabled || !interventionId) return

    const source = new EventSource(buildStreamUrl(`/interventions/${encodeURIComponent(interventionId)}/status-stream`))
    let finished = false

    // Toute mise à jour part d'une connexion neuve si l'intervention suivie a changé
    const update = (change: (current: Connection) => Connection) =>
      setConnection((previous) =>
        change(
          previous?.interventionId === interventionId
            ? previous
            : { interventionId, events: [], state: null, error: null },
        ),
      )

    const finish = (state: 'done' | 'error', error: string | null = null) => {
      finished = true
      source.close()
      update((current) => ({ ...current, state, error }))
    }

    source.onopen = () => update((current) => ({ ...current, state: current.state ?? 'open' }))

    source.addEventListener('status', (message: MessageEvent<string>) => {
      const event = JSON.parse(message.data) as InterventionStatusEvent
      update((current) => ({ ...current, state: 'open', events: [...current.events, event] }))
      queryClient.setQueryData<InterventionInfo>(interventionKeys.detail(interventionId), (info) =>
        info ? { ...info, status: event.currentStatus } : info,
      )
      if (isFinalInterventionStatus(event.currentStatus)) finish('done')
    })

    // Même nom pour deux cas : l'événement `error` envoyé par le serveur (avec un corps JSON),
    // et l'erreur native de l'EventSource (flux fermé, connexion perdue)
    source.addEventListener('error', (message: Event) => {
      if (finished) return
      if (message instanceof MessageEvent && typeof message.data === 'string' && message.data) {
        const body = JSON.parse(message.data) as StreamErrorEvent
        finish('error', `${body.service} : ${body.message} (${body.code})`)
        return
      }
      finish('error', 'Connexion au flux interrompue')
    })

    return () => {
      finished = true
      source.close()
    }
  }, [interventionId, enabled, queryClient])

  if (!enabled && connection?.interventionId !== interventionId) return IDLE
  if (connection?.interventionId !== interventionId) return { events: [], state: 'connecting', error: null }
  return { events: connection.events, state: connection.state ?? 'connecting', error: connection.error }
}
