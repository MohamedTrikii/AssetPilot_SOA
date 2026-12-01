import { screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import MyTicketsPage from './MyTicketsPage'

describe('MyTicketsPage', () => {
  it('liste mes tickets avec leur statut et le lien vers le fil de messages', async () => {
    let requestedUrl = ''
    server.use(
      http.get(`${API}/me/tickets`, ({ request }) => {
        requestedUrl = request.url
        return HttpResponse.json([
          {
            equipmentId: 1,
            equipmentName: 'Laptop Dell Latitude 5440',
            maintenanceRequest: {
              id: 'REQ-1', assetTag: 'AST-001', description: 'Écran noir',
              createdAt: '2026-12-01T09:00:00Z', status: 'SCHEDULED',
            },
            latestIntervention: {
              id: 'INT-1', maintenanceRequestId: 'REQ-1', assetTag: 'AST-001',
              scheduledAt: '2026-12-02T08:00:00Z', status: 'SCHEDULED',
            },
            declaredByMe: true,
          },
          {
            equipmentId: 1,
            equipmentName: 'Laptop Dell Latitude 5440',
            maintenanceRequest: {
              id: 'REQ-2', assetTag: 'AST-001', description: 'Batterie faible',
              createdAt: '2026-11-30T09:00:00Z', status: 'OPEN',
            },
            latestIntervention: null,
            declaredByMe: false,
          },
        ])
      }),
    )

    renderWithProviders(<MyTicketsPage />)

    expect(await screen.findByText('Écran noir')).toBeInTheDocument()
    expect(screen.getByText('Batterie faible')).toBeInTheDocument()
    expect(screen.getByText('En attente du service IT')).toBeInTheDocument()
    expect(screen.getByText(/déclaré par le service IT/)).toBeInTheDocument()
    expect(screen.getByRole('link', { name: /Ouvrir/ })).toHaveAttribute('href', '/interventions/INT-1')
    // Sans sécurité, l'employé de démonstration passe en paramètre
    expect(new URL(requestedUrl).searchParams.get('employeeId')).toBe('1')
  })
})
