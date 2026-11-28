import { useSyncExternalStore } from 'react'
import { getAuthState, subscribeAuth, type AuthState, type AuthUser, type Role } from './auth'

/** État d'authentification courant (mis à jour à la connexion, au renouvellement et à la déconnexion). */
export function useAuth(): AuthState {
  return useSyncExternalStore(subscribeAuth, getAuthState, getAuthState)
}

/** Utilisateur connecté, ou null si la sécurité est désactivée ou personne n'est connecté. */
export function useCurrentUser(): AuthUser | null {
  const state = useAuth()
  return state.mode === 'enabled' ? state.user : null
}

export const ROLE_LABELS: Record<Role, string> = {
  EMPLOYEE: 'Employé',
  IT_AGENT: 'Service IT',
  ADMIN: 'Administrateur',
}

/** Rôle principal affiché : le plus élevé du compte. */
export function mainRoleLabel(user: AuthUser): string {
  const role = (['ADMIN', 'IT_AGENT', 'EMPLOYEE'] as const).find((r) => user.roles.includes(r))
  return role ? ROLE_LABELS[role] : 'Aucun rôle'
}
