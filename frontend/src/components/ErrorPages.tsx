import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Typography from '@mui/material/Typography'
import { Link as RouterLink, isRouteErrorResponse, useRouteError } from 'react-router'

export function NotFoundPage() {
  return (
    <Box sx={{ py: 10, textAlign: 'center' }}>
      <Typography variant="h4" gutterBottom>
        Page introuvable
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        Cette adresse ne correspond à aucune page d'AssetPilot.
      </Typography>
      <Button component={RouterLink} to="/" variant="contained">
        Retour au tableau de bord
      </Button>
    </Box>
  )
}

/** Erreur inattendue du rendu (filet de sécurité de React Router) */
export function RouteErrorPage() {
  const error = useRouteError()
  const message = isRouteErrorResponse(error)
    ? `${error.status} ${error.statusText}`
    : error instanceof Error
      ? error.message
      : 'Erreur inconnue'
  return (
    <Box sx={{ p: 6, textAlign: 'center' }}>
      <Typography variant="h4" gutterBottom>
        Une erreur est survenue
      </Typography>
      <Typography color="text.secondary" sx={{ mb: 3 }}>
        {message}
      </Typography>
      <Button href="/" variant="contained">
        Recharger l'application
      </Button>
    </Box>
  )
}
