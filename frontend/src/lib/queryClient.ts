import { MutationCache, QueryCache, QueryClient } from '@tanstack/react-query'
import { enqueueSnackbar } from 'notistack'
import { isApiError } from './api'
import { errorMessage } from './errors'

declare module '@tanstack/react-query' {
  interface Register {
    queryMeta: AppMeta
    mutationMeta: AppMeta
  }
}

export interface AppMeta extends Record<string, unknown> {
  /** Statuts HTTP traités par l'écran lui-même (ex. 400 → champs du formulaire, 412 → dialogue de conflit) */
  handledStatuses?: number[]
  /** N'affiche aucune notification globale */
  silent?: boolean
  /** Message de succès affiché après une mutation */
  successMessage?: string
}

function shouldNotify(error: unknown, meta: AppMeta | undefined): boolean {
  if (meta?.silent) return false
  if (isApiError(error) && meta?.handledStatuses?.includes(error.status)) return false
  return true
}

/** Pas de nouvel essai sur les erreurs 4xx : elles ne se corrigent pas en réessayant. */
function retryQuery(failureCount: number, error: unknown): boolean {
  if (isApiError(error) && error.status >= 400 && error.status < 500) return false
  return failureCount < 2
}

export function createQueryClient(): QueryClient {
  return new QueryClient({
    queryCache: new QueryCache({
      onError: (error, query) => {
        // Seule une erreur de rafraîchissement mérite une notification : au premier chargement, l'écran l'affiche
        if (query.state.data !== undefined && shouldNotify(error, query.meta)) {
          enqueueSnackbar(errorMessage(error), { variant: 'error' })
        }
      },
    }),
    mutationCache: new MutationCache({
      onSuccess: (_data, _variables, _context, mutation) => {
        const message = mutation.meta?.successMessage
        if (message) enqueueSnackbar(message, { variant: 'success' })
      },
      onError: (error, _variables, _context, mutation) => {
        if (shouldNotify(error, mutation.meta)) enqueueSnackbar(errorMessage(error), { variant: 'error' })
      },
    }),
    defaultOptions: {
      queries: { retry: retryQuery, staleTime: 10_000, refetchOnWindowFocus: true },
      // Une écriture n'est jamais rejouée automatiquement (412, 409, création en double…)
      mutations: { retry: false },
    },
  })
}
