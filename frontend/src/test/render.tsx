import CssBaseline from '@mui/material/CssBaseline'
import { ThemeProvider } from '@mui/material/styles'
import { QueryClientProvider, type QueryClient } from '@tanstack/react-query'
import { render, type RenderOptions } from '@testing-library/react'
import { SnackbarProvider } from 'notistack'
import type { ReactElement, ReactNode } from 'react'
import { MemoryRouter } from 'react-router'
import { createQueryClient } from '../lib/queryClient'
import { theme } from '../theme'

interface Options extends Omit<RenderOptions, 'wrapper'> {
  route?: string
  queryClient?: QueryClient
}

/** Rendu avec les mêmes fournisseurs que l'application (thème, cache, notifications, routeur). */
export function renderWithProviders(ui: ReactElement, { route = '/', queryClient = createQueryClient(), ...options }: Options = {}) {
  function Providers({ children }: { children: ReactNode }) {
    return (
      <ThemeProvider theme={theme}>
        <CssBaseline />
        <SnackbarProvider>
          <QueryClientProvider client={queryClient}>
            <MemoryRouter initialEntries={[route]}>{children}</MemoryRouter>
          </QueryClientProvider>
        </SnackbarProvider>
      </ThemeProvider>
    )
  }
  return { queryClient, ...render(ui, { wrapper: Providers, ...options }) }
}
