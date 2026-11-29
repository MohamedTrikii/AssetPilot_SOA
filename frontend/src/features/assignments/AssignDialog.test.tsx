import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it, vi } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import type { EquipmentRecommendationsResponse } from '../../types/api'
import { AssignDialog } from './AssignDialog'

const recommendationResponse: EquipmentRecommendationsResponse = {
  requestedType: 'LAPTOP',
  limit: 5,
  recommendations: [
    {
      rank: 1,
      equipment: {
        id: 21,
        assetTag: 'AST-021',
        name: 'Portable Dell',
        type: 'LAPTOP',
        brand: 'Dell',
        model: 'Latitude',
        purchaseDate: '2024-06-15',
        status: 'AVAILABLE',
      },
      reasons: [
        { code: 'TYPE_MATCH', detail: 'Le type correspond.' },
        { code: 'PURCHASE_DATE_KNOWN', detail: 'Date disponible pour le classement.' },
      ],
    },
  ],
}

function installFormApi() {
  server.use(
    http.get(`${API}/employees`, () => HttpResponse.json([])),
    http.get(`${API}/equipments`, () => HttpResponse.json([])),
  )
}

async function requestLaptopSuggestions(user: ReturnType<typeof userEvent.setup>) {
  await user.click(screen.getByRole('combobox', { name: 'Type recherché' }))
  await user.click(screen.getByRole('option', { name: 'Ordinateur portable' }))
  await user.click(screen.getByRole('button', { name: 'Suggérer un équipement' }))
}

async function waitForRequest(ms: number) {
  await new Promise((resolve) => setTimeout(resolve, ms))
}

describe('suggestions d’équipements dans l’affectation', () => {
  it('récupère les recommandations et remplit le choix sans soumettre le formulaire', async () => {
    installFormApi()
    let requestUrl = ''
    const createAssignment = vi.fn()
    server.use(
      http.get(`${API}/equipments/recommendations`, ({ request }) => {
        requestUrl = request.url
        return HttpResponse.json(recommendationResponse)
      }),
      http.post(`${API}/assignments`, () => {
        createAssignment()
        return HttpResponse.json({})
      }),
    )
    const user = userEvent.setup()
    renderWithProviders(<AssignDialog open onClose={vi.fn()} />)

    await requestLaptopSuggestions(user)

    expect(await screen.findByText('Rang 1 — AST-021 — Portable Dell')).toBeInTheDocument()
    expect(screen.getByText('Date d’achat : 2024-06-15')).toBeInTheDocument()
    expect(screen.getByText('Date disponible pour le classement.')).toBeInTheDocument()
    expect(new URL(requestUrl).pathname).toBe('/api/v1/equipments/recommendations')
    expect(new URL(requestUrl).searchParams.get('type')).toBe('LAPTOP')
    expect(new URL(requestUrl).searchParams.get('limit')).toBe('5')

    const suggestion = screen.getByText('Rang 1 — AST-021 — Portable Dell').closest('.MuiPaper-root')
    if (!(suggestion instanceof HTMLElement)) throw new Error('Suggestion card was not rendered')
    await user.click(within(suggestion).getByRole('button', { name: 'Choisir' }))

    expect(screen.getByRole('combobox', { name: 'Équipement disponible' })).toHaveValue('AST-021 — Portable Dell')
    expect(createAssignment).not.toHaveBeenCalled()
    expect(screen.getByRole('button', { name: 'Affecter' })).toBeInTheDocument()
  })

  it('affiche explicitement une date inconnue', async () => {
    installFormApi()
    server.use(
      http.get(`${API}/equipments/recommendations`, () =>
        HttpResponse.json({
          ...recommendationResponse,
          recommendations: [{
            ...recommendationResponse.recommendations[0],
            equipment: { ...recommendationResponse.recommendations[0].equipment, purchaseDate: null },
          }],
        }),
      ),
    )
    const user = userEvent.setup()
    renderWithProviders(<AssignDialog open onClose={vi.fn()} />)

    await requestLaptopSuggestions(user)

    expect(await screen.findByText('Date d’achat : Date inconnue')).toBeInTheDocument()
  })

  it('annule une réponse en cours lorsque le type recherché change', async () => {
    installFormApi()
    let laptopRequestAborted = false
    let laptopRequestStarted = false
    let laptopResponseFinished = false
    const desktopResponse: EquipmentRecommendationsResponse = {
      requestedType: 'DESKTOP',
      limit: 5,
      recommendations: [{
        ...recommendationResponse.recommendations[0],
        equipment: {
          ...recommendationResponse.recommendations[0].equipment,
          id: 22,
          assetTag: 'AST-022',
          name: 'Poste fixe',
          type: 'DESKTOP',
        },
      }],
    }
    server.use(
      http.get(`${API}/equipments/recommendations`, async ({ request }) => {
        const type = new URL(request.url).searchParams.get('type')
        if (type === 'LAPTOP') {
          laptopRequestStarted = true
          request.signal.addEventListener('abort', () => { laptopRequestAborted = true })
          await waitForRequest(1000)
          laptopResponseFinished = true
          return HttpResponse.json(recommendationResponse)
        }
        return HttpResponse.json(desktopResponse)
      }),
    )
    const user = userEvent.setup()
    renderWithProviders(<AssignDialog open onClose={vi.fn()} />)
    await user.click(screen.getByRole('combobox', { name: 'Type recherché' }))
    await user.click(screen.getByRole('option', { name: 'Ordinateur portable' }))
    await user.click(screen.getByRole('button', { name: 'Suggérer un équipement' }))
    await waitFor(() => expect(laptopRequestStarted).toBe(true))
    expect(screen.getByRole('button', { name: 'Suggérer un équipement' })).toBeDisabled()

    await user.click(screen.getByRole('combobox', { name: 'Type recherché' }))
    await user.click(screen.getByRole('option', { name: 'Ordinateur fixe' }))
    await waitFor(() => expect(laptopRequestAborted).toBe(true))
    await user.click(screen.getByRole('button', { name: 'Suggérer un équipement' }))

    expect(await screen.findByText('Rang 1 — AST-022 — Poste fixe')).toBeInTheDocument()
    await waitFor(() => expect(laptopResponseFinished).toBe(true), { timeout: 1500 })
    expect(screen.queryByText('Rang 1 — AST-021 — Portable Dell')).not.toBeInTheDocument()
  })

  it('annule une réponse en cours à la fermeture et ne la réutilise pas à la réouverture', async () => {
    installFormApi()
    let requestStarted = false
    let requestAborted = false
    let responseFinished = false
    server.use(
      http.get(`${API}/equipments/recommendations`, async ({ request }) => {
        requestStarted = true
        request.signal.addEventListener('abort', () => { requestAborted = true })
        await waitForRequest(1000)
        responseFinished = true
        return HttpResponse.json(recommendationResponse)
      }),
    )
    const user = userEvent.setup()
    const { rerender } = renderWithProviders(<AssignDialog open onClose={vi.fn()} />)
    await user.click(screen.getByRole('combobox', { name: 'Type recherché' }))
    await user.click(screen.getByRole('option', { name: 'Ordinateur portable' }))
    await user.click(screen.getByRole('button', { name: 'Suggérer un équipement' }))
    await waitFor(() => expect(requestStarted).toBe(true))

    rerender(<AssignDialog open={false} onClose={vi.fn()} />)
    await waitFor(() => expect(requestAborted).toBe(true))
    rerender(<AssignDialog open onClose={vi.fn()} />)
    await waitFor(() => expect(responseFinished).toBe(true), { timeout: 1500 })
    expect(screen.queryByText('Rang 1 — AST-021 — Portable Dell')).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Suggérer un équipement' })).toBeDisabled()
  })

  it('conserve le contrôle d’affectation et permet un nouveau choix après un conflit de disponibilité', async () => {
    server.use(
      http.get(`${API}/employees`, () =>
        HttpResponse.json([{
          id: 3,
          firstName: 'Ada',
          lastName: 'Lovelace',
          email: 'ada@example.test',
          department: null,
          jobTitle: null,
        }]),
      ),
      http.get(`${API}/equipments`, () => HttpResponse.json([])),
      http.get(`${API}/equipments/recommendations`, () => HttpResponse.json(recommendationResponse)),
      http.post(`${API}/assignments`, () =>
        HttpResponse.json(
          { title: 'Conflit', status: 409, detail: 'Cet équipement vient de devenir indisponible.' },
          { status: 409 },
        ),
      ),
    )
    const user = userEvent.setup()
    renderWithProviders(<AssignDialog open onClose={vi.fn()} />)
    await requestLaptopSuggestions(user)
    const suggestion = screen.getByText('Rang 1 — AST-021 — Portable Dell').closest('.MuiPaper-root')
    if (!(suggestion instanceof HTMLElement)) throw new Error('Suggestion card was not rendered')
    await user.click(within(suggestion).getByRole('button', { name: 'Choisir' }))

    await user.click(screen.getByRole('combobox', { name: 'Employé' }))
    await user.click(await screen.findByRole('option', { name: 'Ada Lovelace (ada@example.test)' }))
    await user.click(screen.getByRole('button', { name: 'Affecter' }))

    expect(await screen.findByText('Cet équipement vient de devenir indisponible.')).toBeInTheDocument()
    await user.click(within(suggestion).getByRole('button', { name: 'Choisir' }))
    expect(screen.getByRole('combobox', { name: 'Équipement disponible' })).toHaveValue('AST-021 — Portable Dell')
  })

  it('indique quand aucune recommandation ne correspond', async () => {
    installFormApi()
    server.use(
      http.get(`${API}/equipments/recommendations`, () =>
        HttpResponse.json({ ...recommendationResponse, recommendations: [] }),
      ),
    )
    const user = userEvent.setup()
    renderWithProviders(<AssignDialog open onClose={vi.fn()} />)

    await requestLaptopSuggestions(user)

    expect(await screen.findByText('Aucun équipement recommandé pour ce type.')).toBeInTheDocument()
  })

  it('affiche les erreurs API et réseau', async () => {
    installFormApi()
    server.use(
      http.get(`${API}/equipments/recommendations`, () =>
        HttpResponse.json(
          { title: 'Service indisponible', status: 503, detail: 'Réessayez plus tard.' },
          { status: 503 },
        ),
      ),
    )
    const user = userEvent.setup()
    const { rerender } = renderWithProviders(<AssignDialog open onClose={vi.fn()} />)
    await requestLaptopSuggestions(user)
    expect(await screen.findByText(/Réessayez plus tard/)).toBeInTheDocument()

    server.use(http.get(`${API}/equipments/recommendations`, () => HttpResponse.error()))
    rerender(<AssignDialog open={false} onClose={vi.fn()} />)
    rerender(<AssignDialog open onClose={vi.fn()} />)
    await requestLaptopSuggestions(user)
    expect(await screen.findByText(/Impossible de joindre l’API|Impossible de joindre l'API/)).toBeInTheDocument()
  })

  it('désactive les suggestions sans type, et réinitialise leur contenu à la fermeture', async () => {
    installFormApi()
    server.use(
      http.get(`${API}/equipments/recommendations`, () => HttpResponse.json(recommendationResponse)),
    )
    const user = userEvent.setup()
    const { rerender } = renderWithProviders(<AssignDialog open onClose={vi.fn()} />)
    const suggestButton = screen.getByRole('button', { name: 'Suggérer un équipement' })
    expect(suggestButton).toBeDisabled()

    await requestLaptopSuggestions(user)
    expect(await screen.findByText('Rang 1 — AST-021 — Portable Dell')).toBeInTheDocument()

    rerender(<AssignDialog open={false} onClose={vi.fn()} />)
    await waitFor(() => expect(screen.queryByText('Rang 1 — AST-021 — Portable Dell')).not.toBeInTheDocument())
    rerender(<AssignDialog open onClose={vi.fn()} />)
    expect(screen.queryByText('Rang 1 — AST-021 — Portable Dell')).not.toBeInTheDocument()
  })
})
