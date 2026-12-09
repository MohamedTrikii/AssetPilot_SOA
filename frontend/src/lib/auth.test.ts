import { http, HttpResponse } from 'msw'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { isAllowedPath, visibleNavigation } from '../components/navigation'
import { API, server } from '../test/server'
import { buildStreamUrl, request, setAccessTokenProvider, setUnauthorizedHandler } from './api'
import { decodeJwtPayload, getAuthState, initAuth, isItStaff, userFromAccessToken, type AuthUser } from './auth'

const GATEWAY = 'http://localhost:8083'

/** Jeton non signé : le front-end lit seulement les claims, la Gateway vérifie la signature. */
function fakeToken(claims: Record<string, unknown>): string {
  const encode = (value: unknown) =>
    btoa(String.fromCharCode(...new TextEncoder().encode(JSON.stringify(value))))
      .replace(/\+/g, '-')
      .replace(/\//g, '_')
      .replace(/=+$/, '')
  return `${encode({ alg: 'RS256' })}.${encode(claims)}.signature`
}

const employee: AuthUser = { username: 'amine.gharbi', name: 'Amine Gharbi', roles: ['EMPLOYEE'], employeeId: 1 }
const itAgent: AuthUser = { username: 'it.agent', name: 'Agent IT', roles: ['IT_AGENT'], employeeId: null }

afterEach(() => {
  setAccessTokenProvider(null)
  setUnauthorizedHandler(null)
})

describe('userFromAccessToken', () => {
  it('lit le compte, les rôles du realm et le numéro d’employé', () => {
    const user = userFromAccessToken(fakeToken({
      preferred_username: 'amine.gharbi',
      given_name: 'Amine',
      family_name: 'Gharbi',
      employee_id: 1,
      realm_access: { roles: ['EMPLOYEE', 'offline_access', 'default-roles-assetpilot'] },
    }))
    expect(user).toEqual(employee)
  })

  it('compte IT : pas de numéro d’employé, nom complet accentué', () => {
    const user = userFromAccessToken(fakeToken({
      preferred_username: 'admin',
      name: 'Sarra Ben Salah — Équipe IT',
      realm_access: { roles: ['IT_AGENT', 'ADMIN'] },
    }))
    expect(user.name).toBe('Sarra Ben Salah — Équipe IT')
    expect(user.roles).toEqual(['IT_AGENT', 'ADMIN'])
    expect(user.employeeId).toBeNull()
    expect(isItStaff(user)).toBe(true)
  })

  it('jeton illisible : aucun rôle', () => {
    expect(decodeJwtPayload('pas-un-jeton')).toEqual({})
    expect(userFromAccessToken('a.!!!.c').roles).toEqual([])
  })
})

describe('initAuth', () => {
  it('sécurité désactivée sur la Gateway : pas de connexion, pas de jeton', async () => {
    server.use(http.get(`${GATEWAY}/auth/config`, () => HttpResponse.json({ enabled: false, issuer: null, clientId: null })))
    let authorization: string | null = 'non appelé'
    server.use(http.get(`${API}/equipments`, ({ request }) => {
      authorization = request.headers.get('Authorization')
      return HttpResponse.json([])
    }))

    expect(await initAuth()).toEqual({ mode: 'disabled' })
    await request('/equipments')
    expect(authorization).toBeNull()
  })

  it('Gateway injoignable : l’application démarre comme sans sécurité', async () => {
    server.use(http.get(`${GATEWAY}/auth/config`, () => HttpResponse.error()))
    expect(await initAuth()).toEqual({ mode: 'disabled' })
  })

  it('sécurité activée sans session : écran de connexion', async () => {
    server.use(http.get(`${GATEWAY}/auth/config`, () =>
      HttpResponse.json({ enabled: true, issuer: 'http://localhost:8180/realms/assetpilot', clientId: 'assetpilot-frontend' })))

    expect(await initAuth()).toEqual({ mode: 'enabled', user: null })
    expect(getAuthState()).toEqual({ mode: 'enabled', user: null })
  })
})

describe('appels authentifiés', () => {
  it('envoie le jeton et relance la connexion sur 401', async () => {
    setAccessTokenProvider(() => 'jeton-123')
    const onUnauthorized = vi.fn()
    setUnauthorizedHandler(onUnauthorized)
    let authorization: string | null = null
    server.use(
      http.get(`${API}/equipments`, ({ request }) => {
        authorization = request.headers.get('Authorization')
        return HttpResponse.json([])
      }),
      http.get(`${API}/employees`, () =>
        HttpResponse.json({ status: 401, title: 'Authentification requise' }, { status: 401 })),
    )

    await request('/equipments')
    expect(authorization).toBe('Bearer jeton-123')
    await expect(request('/employees')).rejects.toMatchObject({ status: 401 })
    expect(onUnauthorized).toHaveBeenCalledOnce()
  })

  it('flux SSE : jeton dans access_token, seulement s’il existe', () => {
    expect(buildStreamUrl('/interventions/I-1/status-stream')).toBe(`${API}/interventions/I-1/status-stream`)
    setAccessTokenProvider(() => 'jeton-123')
    expect(buildStreamUrl('/interventions/I-1/status-stream'))
      .toBe(`${API}/interventions/I-1/status-stream?access_token=jeton-123`)
  })
})

describe('menu selon le rôle', () => {
  const labels = (user: AuthUser | null) => visibleNavigation(user).map((item) => item.label)

  const it_menu = ['Tableau de bord', 'Équipements', 'Garanties', 'Employés', 'Affectations', 'Interventions']
  const portal = ['Mes équipements', 'Mes tickets']

  it('sans sécurité : tout le menu, portail employé compris', () => {
    expect(labels(null)).toEqual([...it_menu, ...portal])
  })

  it('service IT sans fiche employé : tout sauf le portail employé', () => {
    expect(labels(itAgent)).toEqual(it_menu)
  })

  it('employé : seulement son portail', () => {
    expect(labels(employee)).toEqual(portal)
  })
})

describe('pages autorisées selon le rôle', () => {
  it('employé : son portail et le détail d’une intervention, pas les pages du service IT', () => {
    expect(isAllowedPath('/me/equipments', employee)).toBe(true)
    expect(isAllowedPath('/me/tickets', employee)).toBe(true)
    expect(isAllowedPath('/interventions/I-42', employee)).toBe(true)
    for (const path of ['/', '/equipments', '/equipments/3', '/warranties', '/employees', '/assignments', '/interventions']) {
      expect(isAllowedPath(path, employee)).toBe(false)
    }
  })

  it('service IT et mode sans sécurité : toutes les pages', () => {
    for (const user of [itAgent, null]) {
      expect(isAllowedPath('/', user)).toBe(true)
      expect(isAllowedPath('/equipments/3', user)).toBe(true)
    }
  })
})
