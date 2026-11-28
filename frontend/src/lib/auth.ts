import { UserManager, WebStorageStateStore, type User } from 'oidc-client-ts'
import { API_URL, setAccessTokenProvider, setUnauthorizedHandler } from './api'

/** Rôles du realm Keycloak « assetpilot » */
export type Role = 'EMPLOYEE' | 'IT_AGENT' | 'ADMIN'

const ROLES: readonly Role[] = ['EMPLOYEE', 'IT_AGENT', 'ADMIN']

export interface AuthUser {
  username: string
  name: string
  roles: Role[]
  /** Identifiant de l'employé dans l'Asset Service (claim employee_id), null pour un compte IT */
  employeeId: number | null
}

/** Configuration servie par la Gateway sur /auth/config */
export interface AuthConfig {
  enabled: boolean
  issuer: string | null
  clientId: string | null
}

export type AuthState =
  | { mode: 'disabled' }
  | { mode: 'enabled'; user: AuthUser | null }

export const CALLBACK_PATH = '/auth/callback'

/** Origine de la Gateway, déduite de VITE_API_URL (http://localhost:8083/api/v1 → http://localhost:8083) */
export const GATEWAY_URL = new URL(API_URL).origin

let manager: UserManager | null = null
/** Session OIDC courante, tenue à jour à chaque connexion et renouvellement du jeton */
let session: User | null = null
let state: AuthState = { mode: 'disabled' }
const listeners = new Set<(state: AuthState) => void>()

function setState(next: AuthState) {
  state = next
  listeners.forEach((listener) => listener(state))
}

export function getAuthState(): AuthState {
  return state
}

export function subscribeAuth(listener: (state: AuthState) => void): () => void {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

/** Lit les claims d'un jeton JWT (sans vérifier la signature : c'est le rôle de la Gateway). */
export function decodeJwtPayload(token: string): Record<string, unknown> {
  const part = token.split('.')[1]
  if (!part) return {}
  try {
    const base64 = part.replace(/-/g, '+').replace(/_/g, '/').padEnd(Math.ceil(part.length / 4) * 4, '=')
    const bytes = Uint8Array.from(atob(base64), (c) => c.charCodeAt(0))
    return JSON.parse(new TextDecoder().decode(bytes)) as Record<string, unknown>
  } catch {
    return {}
  }
}

/** Utilisateur de l'application, déduit des claims du jeton d'accès Keycloak. */
export function userFromAccessToken(accessToken: string): AuthUser {
  const claims = decodeJwtPayload(accessToken)
  const realmAccess = claims.realm_access as { roles?: unknown } | undefined
  const roles = Array.isArray(realmAccess?.roles)
    ? ROLES.filter((role) => (realmAccess.roles as unknown[]).includes(role))
    : []
  const username = typeof claims.preferred_username === 'string' ? claims.preferred_username : ''
  const fullName = [claims.given_name, claims.family_name].filter((v) => typeof v === 'string' && v).join(' ')
  const employeeId = Number(claims.employee_id)
  return {
    username,
    name: (typeof claims.name === 'string' && claims.name) || fullName || username,
    roles,
    employeeId: Number.isInteger(employeeId) && employeeId > 0 ? employeeId : null,
  }
}

export function hasAnyRole(user: AuthUser | null, ...roles: Role[]): boolean {
  return !!user && roles.some((role) => user.roles.includes(role))
}

/** Un compte IT (agent ou administrateur) gère le parc ; un employé consulte et déclare des pannes. */
export function isItStaff(user: AuthUser | null): boolean {
  return hasAnyRole(user, 'IT_AGENT', 'ADMIN')
}

function toAuthUser(user: User | null): AuthUser | null {
  return user && !user.expired ? userFromAccessToken(user.access_token) : null
}

async function fetchConfig(): Promise<AuthConfig> {
  try {
    const response = await fetch(`${GATEWAY_URL}/auth/config`, { headers: { Accept: 'application/json' } })
    if (!response.ok) return { enabled: false, issuer: null, clientId: null }
    return (await response.json()) as AuthConfig
  } catch {
    // Gateway injoignable : l'application s'affiche et chaque écran signale l'erreur, comme sans sécurité
    return { enabled: false, issuer: null, clientId: null }
  }
}

/**
 * Initialise l'authentification avant le premier rendu : lit /auth/config sur la Gateway, termine la
 * connexion au retour de Keycloak (CALLBACK_PATH) et restaure la session de l'onglet.
 */
export async function initAuth(): Promise<AuthState> {
  const config = await fetchConfig()
  if (!config.enabled || !config.issuer || !config.clientId) {
    setAccessTokenProvider(null)
    setUnauthorizedHandler(null)
    setState({ mode: 'disabled' })
    return state
  }

  const origin = window.location.origin
  manager = new UserManager({
    authority: config.issuer,
    client_id: config.clientId,
    redirect_uri: origin + CALLBACK_PATH,
    post_logout_redirect_uri: origin + '/',
    response_type: 'code',
    scope: 'openid profile email',
    automaticSilentRenew: true,
    userStore: new WebStorageStateStore({ store: window.sessionStorage }),
  })

  let user: User | null = null
  if (window.location.pathname === CALLBACK_PATH) {
    try {
      user = await manager.signinRedirectCallback()
    } catch {
      user = null
    }
    const returnTo = typeof user?.state === 'string' && user.state.startsWith('/') ? user.state : '/'
    window.history.replaceState(null, '', returnTo)
  } else {
    user = await manager.getUser()
    if (user?.expired) {
      user = await manager.signinSilent().catch(() => null)
    }
  }

  session = user
  manager.events.addUserLoaded((loaded) => {
    session = loaded
    setState({ mode: 'enabled', user: toAuthUser(loaded) })
  })
  manager.events.addUserUnloaded(() => {
    session = null
    setState({ mode: 'enabled', user: null })
  })
  manager.events.addSilentRenewError(() => {
    session = null
    setState({ mode: 'enabled', user: null })
  })

  setAccessTokenProvider(() => (session && !session.expired ? session.access_token : null))
  setUnauthorizedHandler(() => {
    void login()
  })
  setState({ mode: 'enabled', user: toAuthUser(user) })
  return state
}

/** Redirige vers la page de connexion Keycloak ; retour ensuite sur la page courante. */
export async function login(returnTo = window.location.pathname + window.location.search): Promise<void> {
  await manager?.signinRedirect({ state: returnTo === CALLBACK_PATH ? '/' : returnTo })
}

export async function logout(): Promise<void> {
  await manager?.signoutRedirect()
}
