import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { API, server } from '../test/server'
import { ApiError, request, requestWithMeta } from './api'
import { errorMessage } from './errors'

describe('client API', () => {
  it("renvoie le corps et l'ETag de la réponse", async () => {
    server.use(
      http.get(`${API}/equipments/1`, () =>
        HttpResponse.json({ id: 1, assetTag: 'AST-001' }, { headers: { ETag: '"equipment-1-v3"' } }),
      ),
    )
    const response = await requestWithMeta<{ id: number }>('/equipments/1')
    expect(response.data.id).toBe(1)
    expect(response.etag).toBe('"equipment-1-v3"')
  })

  it("envoie If-Match tel quel et ignore les paramètres de requête vides", async () => {
    let ifMatch: string | null = null
    let url = ''
    server.use(
      http.put(`${API}/equipments/1`, ({ request: req }) => {
        ifMatch = req.headers.get('If-Match')
        url = req.url
        return HttpResponse.json({ id: 1 }, { headers: { ETag: '"equipment-1-v4"' } })
      }),
    )
    await request('/equipments/1', { method: 'PUT', body: {}, ifMatch: '"equipment-1-v3"', query: { status: '', type: undefined } })
    expect(ifMatch).toBe('"equipment-1-v3"')
    expect(url).toBe(`${API}/equipments/1`)
  })

  it('transforme une réponse Problem Details en ApiError typée', async () => {
    server.use(
      http.post(`${API}/equipments`, () =>
        HttpResponse.json(
          { title: 'Requête invalide', status: 400, detail: 'Champs invalides', errors: { assetTag: 'ne doit pas être vide' } },
          { status: 400 },
        ),
      ),
    )
    const error = await request('/equipments', { method: 'POST', body: {} }).catch((e: unknown) => e)
    expect(error).toBeInstanceOf(ApiError)
    expect((error as ApiError).status).toBe(400)
    expect((error as ApiError).fieldErrors).toEqual({ assetTag: 'ne doit pas être vide' })
  })

  it('signale un circuit ouvert de façon compréhensible', async () => {
    server.use(
      http.get(`${API}/equipments/2/warranty`, () =>
        HttpResponse.json(
          { title: 'Service indisponible', status: 503, service: 'warranty-service', remoteCode: 'CIRCUIT_OPEN' },
          { status: 503 },
        ),
      ),
    )
    const error = await request('/equipments/2/warranty').catch((e: unknown) => e)
    expect((error as ApiError).isCircuitOpen).toBe(true)
    expect(errorMessage(error)).toMatch(/service de garantie temporairement indisponible/i)
  })

  it('distingue une Gateway injoignable (statut 0)', async () => {
    server.use(http.get(`${API}/employees`, () => HttpResponse.error()))
    const error = await request('/employees').catch((e: unknown) => e)
    expect((error as ApiError).isNetworkError).toBe(true)
    expect(errorMessage(error)).toMatch(/joindre l'API/)
  })

  it('accepte une réponse 204 sans corps', async () => {
    server.use(http.delete(`${API}/employees/3`, () => new HttpResponse(null, { status: 204 })))
    await expect(request('/employees/3', { method: 'DELETE' })).resolves.toBeUndefined()
  })
})
