import { RouterProvider, type createBrowserRouter } from 'react-router'
import { LoginPage } from './components/LoginPage'
import { useAuth } from './lib/useAuth'

interface Props {
  router: ReturnType<typeof createBrowserRouter>
}

/** Écran de connexion si la sécurité est activée et que personne n'est connecté, sinon l'application. */
export function App({ router }: Props) {
  const auth = useAuth()
  if (auth.mode === 'enabled' && !auth.user) return <LoginPage />
  return <RouterProvider router={router} />
}
