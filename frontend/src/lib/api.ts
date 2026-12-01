import type { ProblemDetail } from '../types/api'

export const API_URL: string = import.meta.env.VITE_API_URL ?? 'http://localhost:8083/api/v1'

/**
 * Erreur d'appel à l'API. `status` vaut 0 quand la Gateway est injoignable (erreur réseau).
 * `problem` porte le corps Problem Details (RFC 7807) renvoyé par le serveur.
 */
export class ApiError extends Error {
  readonly status: number
  readonly problem: ProblemDetail

  constructor(problem: ProblemDetail) {
    super(problem.detail ?? problem.title)
    this.name = 'ApiError'
    this.status = problem.status
    this.problem = problem
  }

  /** Erreurs de validation par champ (400) */
  get fieldErrors(): Record<string, string> {
    return this.problem.errors ?? {}
  }

  get isNetworkError(): boolean {
    return this.status === 0
  }

  get isCircuitOpen(): boolean {
    return this.problem.remoteCode === 'CIRCUIT_OPEN'
  }
}

export function isApiError(error: unknown): error is ApiError {
  return error instanceof ApiError
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: unknown
  query?: Record<string, string | number | null | undefined>
  /** Valeur de l'en-tête If-Match (verrouillage optimiste) */
  ifMatch?: string
  signal?: AbortSignal
}

export interface ApiResponse<T> {
  data: T
  /** En-tête ETag, s'il est présent (équipements) */
  etag: string | null
  /** Tous les en-têtes de la réponse (par exemple X-Total-Count pour une liste paginée) */
  headers: Headers
}

/** Fournit le jeton d'accès courant (null si la sécurité est désactivée ou l'utilisateur déconnecté). */
type AccessTokenProvider = () => string | null

let accessTokenProvider: AccessTokenProvider | null = null
let unauthorizedHandler: (() => void) | null = null

/** Branché par lib/auth quand la sécurité de la Gateway est activée. */
export function setAccessTokenProvider(provider: AccessTokenProvider | null): void {
  accessTokenProvider = provider
}

/** Appelé sur une réponse 401 (session expirée) : relance la connexion. */
export function setUnauthorizedHandler(handler: (() => void) | null): void {
  unauthorizedHandler = handler
}

function accessToken(): string | null {
  return accessTokenProvider ? accessTokenProvider() : null
}

/**
 * URL d'un flux SSE. L'EventSource du navigateur ne peut pas envoyer d'en-tête Authorization :
 * le jeton passe dans le paramètre access_token, que la Gateway n'accepte que sur les flux.
 */
export function buildStreamUrl(path: string): string {
  const token = accessToken()
  return buildUrl(path, token ? { access_token: token } : undefined)
}

export function buildUrl(path: string, query?: RequestOptions['query']): string {
  const url = new URL(API_URL + path)
  for (const [key, value] of Object.entries(query ?? {})) {
    if (value !== undefined && value !== null && value !== '') url.searchParams.set(key, String(value))
  }
  return url.toString()
}

async function readProblem(response: Response): Promise<ProblemDetail> {
  const fallback: ProblemDetail = { status: response.status, title: response.statusText || 'Erreur' }
  const text = await response.text()
  if (!text) return fallback
  try {
    const body = JSON.parse(text) as Partial<ProblemDetail>
    return { ...fallback, ...body, status: body.status ?? response.status }
  } catch {
    return { ...fallback, detail: text.slice(0, 300) }
  }
}

/** Appel à l'API qui renvoie aussi l'ETag de la réponse. */
export async function requestWithMeta<T>(path: string, options: RequestOptions = {}): Promise<ApiResponse<T>> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (options.body !== undefined) headers['Content-Type'] = 'application/json'
  if (options.ifMatch !== undefined) headers['If-Match'] = options.ifMatch
  const token = accessToken()
  if (token) headers.Authorization = `Bearer ${token}`

  let response: Response
  try {
    response = await fetch(buildUrl(path, options.query), {
      method: options.method ?? 'GET',
      headers,
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: options.signal,
    })
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') throw error
    throw new ApiError({
      status: 0,
      title: 'Gateway injoignable',
      detail: "Impossible de joindre l'API. Vérifiez que les services sont démarrés.",
    })
  }

  if (response.status === 401) unauthorizedHandler?.()
  if (!response.ok) throw new ApiError(await readProblem(response))

  const etag = response.headers.get('ETag')
  const responseHeaders = response.headers
  if (response.status === 204) return { data: undefined as T, etag, headers: responseHeaders }
  const text = await response.text()
  return { data: (text ? JSON.parse(text) : undefined) as T, etag, headers: responseHeaders }
}

/** Appel à l'API qui renvoie seulement le corps. */
export async function request<T>(path: string, options: RequestOptions = {}): Promise<T> {
  return (await requestWithMeta<T>(path, options)).data
}
