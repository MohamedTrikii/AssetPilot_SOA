import CssBaseline from '@mui/material/CssBaseline'
import { ThemeProvider } from '@mui/material/styles'
import { QueryClientProvider } from '@tanstack/react-query'
import { SnackbarProvider } from 'notistack'
import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { App } from './App'
import { initAuth } from './lib/auth'
import { createQueryClient } from './lib/queryClient'
import { theme } from './theme'

const queryClient = createQueryClient()

/**
 * L'authentification est initialisée avant le routeur : au retour de Keycloak, l'URL /auth/callback
 * est traitée puis remplacée par la page d'origine avant que le routeur ne la lise.
 */
async function start() {
  await initAuth()
  const { router } = await import('./routes')
  createRoot(document.getElementById('root')!).render(
    <StrictMode>
      <ThemeProvider theme={theme}>
        <CssBaseline />
        <SnackbarProvider maxSnack={3} anchorOrigin={{ vertical: 'bottom', horizontal: 'right' }} autoHideDuration={5000}>
          <QueryClientProvider client={queryClient}>
            <App router={router} />
          </QueryClientProvider>
        </SnackbarProvider>
      </ThemeProvider>
    </StrictMode>,
  )
}

void start()
