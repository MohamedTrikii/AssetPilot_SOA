import userEvent from '@testing-library/user-event'
import { screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import ExpiredWarrantiesPage from './ExpiredWarrantiesPage'

describe('ExpiredWarrantiesPage', () => {
  it('affiche la liste des garanties expirées et à renouveler', async () => {
    server.use(
      http.get(`${API}/equipments/warranty-expiring`, () =>
        HttpResponse.json([
          {
            assetId: 'AST-001',
            warrantyId: 'WAR-1001',
            contractNumber: 'DELL-2024-001',
            provider: 'Dell Technologies',
            endDate: '2024-01-01',
            status: 'EXPIRED',
            coverageType: 'PREMIUM',
            slaLevel: '4h On-site',
            equipmentName: 'Laptop Dell Latitude 5440',
            equipmentType: 'LAPTOP',
          },
          {
            assetId: 'AST-002',
            warrantyId: 'WAR-1002',
            contractNumber: 'HP-2024-002',
            provider: 'HP Enterprise',
            endDate: '2028-12-31',
            status: 'ACTIVE',
            coverageType: 'STANDARD',
            slaLevel: 'NBD',
            equipmentName: 'Serveur HP ProLiant',
            equipmentType: 'SERVER',
          },
        ]),
      ),
      http.get(`${API}/equipments`, () =>
        HttpResponse.json([
          { id: 1, assetTag: 'AST-001', name: 'Laptop Dell Latitude 5440' },
          { id: 2, assetTag: 'AST-002', name: 'Serveur HP ProLiant' },
        ]),
      ),
    )

    renderWithProviders(<ExpiredWarrantiesPage />)

    expect(
      screen.getByRole('heading', { name: 'Garanties expirées & expirant bientôt' }),
    ).toBeInTheDocument()

    // Vérifier la présence des équipements dans la table
    expect(await screen.findByText('AST-001')).toBeInTheDocument()
    expect(screen.getByText('AST-002')).toBeInTheDocument()

    // Vérifier les boutons d'action
    const renewButtons = screen.getAllByRole('button', { name: /Renouveler/i })
    expect(renewButtons.length).toBeGreaterThanOrEqual(2)
  })

  it('envoie un objet JSON valide lors de la confirmation du renouvellement', async () => {
    let receivedBody: unknown
    server.use(
      http.get(`${API}/equipments/warranty-expiring`, () =>
        HttpResponse.json([
          {
            assetId: 'AST-001',
            warrantyId: 'WAR-1001',
            contractNumber: 'DELL-2024-001',
            provider: 'Dell Technologies',
            endDate: '2024-01-01',
            status: 'EXPIRED',
            coverageType: 'PREMIUM',
            slaLevel: '4h On-site',
            equipmentName: 'Laptop Dell Latitude 5440',
            equipmentType: 'LAPTOP',
          },
        ]),
      ),
      http.get(`${API}/equipments`, () =>
        HttpResponse.json([{ id: 1, assetTag: 'AST-001', name: 'Laptop Dell Latitude 5440' }]),
      ),
      http.post(`${API}/equipments/1/warranty`, async ({ request }) => {
        receivedBody = await request.json()
        return HttpResponse.json({
          assetTag: 'AST-001',
          covered: true,
          status: 'ACTIVE',
          expiryDate: '2027-01-01',
          coverageType: 'PREMIUM',
          message: 'Garantie renouvelée',
          verified: true,
        })
      }),
    )

    renderWithProviders(<ExpiredWarrantiesPage />)

    const user = userEvent.setup()
    await user.click((await screen.findAllByRole('button', { name: /Renouveler/i }))[0])
    await user.click(screen.getByRole('button', { name: 'Confirmer le renouvellement' }))

    expect(await screen.findByText(/a été enregistré avec succès/)).toBeInTheDocument()
    expect(receivedBody).toMatchObject({
      provider: 'Dell Technologies Partner Care',
      coverageType: 'STANDARD',
      startDate: expect.any(String),
      endDate: expect.any(String),
    })
  })

  it('affiche les erreurs du serveur au lieu de signaler que le renouvellement a été soumis', async () => {
    server.use(
      http.get(`${API}/equipments/warranty-expiring`, () =>
        HttpResponse.json([
          {
            assetId: 'AST-001',
            warrantyId: 'WAR-1001',
            contractNumber: 'DELL-2024-001',
            provider: 'Dell Technologies',
            endDate: '2024-01-01',
            status: 'EXPIRED',
            coverageType: 'PREMIUM',
            slaLevel: '4h On-site',
            equipmentName: 'Laptop Dell Latitude 5440',
            equipmentType: 'LAPTOP',
          },
        ]),
      ),
      http.get(`${API}/equipments`, () =>
        HttpResponse.json([{ id: 1, assetTag: 'AST-001', name: 'Laptop Dell Latitude 5440' }]),
      ),
      http.post(`${API}/equipments/1/warranty`, () =>
        HttpResponse.json(
          {
            status: 400,
            title: 'Corps de requête illisible',
            detail: "JSON invalide ou valeur d'énumération inconnue",
          },
          { status: 400 },
        ),
      ),
    )

    renderWithProviders(<ExpiredWarrantiesPage />)

    const user = userEvent.setup()
    await user.click((await screen.findAllByRole('button', { name: /Renouveler/i }))[0])
    await user.click(screen.getByRole('button', { name: 'Confirmer le renouvellement' }))

    expect(await screen.findByRole('alert')).toHaveTextContent("JSON invalide ou valeur d'énumération inconnue")
    expect(screen.queryByText(/Demande de renouvellement soumise/)).not.toBeInTheDocument()
  })

  it('affiche une alerte explicite si le service de garantie est indisponible (503 / circuit breaker)', async () => {
    server.use(
      http.get(`${API}/equipments/warranty-expiring`, () =>
        HttpResponse.json(
          {
            title: 'Service temporairement indisponible',
            status: 503,
            service: 'warranty-service',
            remoteCode: 'CIRCUIT_OPEN',
          },
          { status: 503 },
        ),
      ),
      http.get(`${API}/equipments`, () => HttpResponse.json([])),
    )

    renderWithProviders(<ExpiredWarrantiesPage />)

    expect(
      await screen.findByText('Service de garantie temporairement indisponible'),
    ).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Réessayer' })).toBeInTheDocument()
  })
})
