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
