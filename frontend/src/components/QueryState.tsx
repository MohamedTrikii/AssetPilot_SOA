import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import type { ReactNode } from 'react'
import { errorMessage } from '../lib/errors'

interface QueryStateProps<T> {
  query: { data: T | undefined; isPending: boolean; error: unknown; refetch: () => unknown }
  /** Lignes de squelette affichées pendant le premier chargement */
  skeletonRows?: number
  /** Test de liste vide et message associé */
  isEmpty?: (data: T) => boolean
  empty?: ReactNode
  children: (data: T) => ReactNode
}

/** États de chargement, d'erreur et de liste vide, communs à tous les écrans. */
export function QueryState<T>({ query, skeletonRows = 4, isEmpty, empty, children }: QueryStateProps<T>) {
  if (query.isPending) {
    return (
      <Stack spacing={1} aria-busy="true" aria-label="Chargement">
        {Array.from({ length: skeletonRows }, (_, i) => (
          <Skeleton key={i} variant="rounded" height={40} />
        ))}
      </Stack>
    )
  }
  if (query.error || query.data === undefined) {
    return (
      <Alert
        severity="error"
        action={
          <Button color="inherit" size="small" onClick={() => void query.refetch()}>
            Réessayer
          </Button>
        }
      >
        {errorMessage(query.error)}
      </Alert>
    )
  }
  if (isEmpty?.(query.data)) {
    return <EmptyState>{empty ?? 'Aucun élément'}</EmptyState>
  }
  return <>{children(query.data)}</>
}

export function EmptyState({ children }: { children: ReactNode }) {
  return (
    <Box sx={{ py: 6, textAlign: 'center' }}>
      <Typography color="text.secondary">{children}</Typography>
    </Box>
  )
}
