import { screen } from '@testing-library/react'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import { CoverageSummary, WarrantyPanel } from './WarrantyPanel'

describe('garantie', () => {
  it('affiche le bandeau de repli quand la garantie n’a pas pu être vérifiée (UNKNOWN)', () => {
    renderWithProviders(
      <CoverageSummary
        coverage={{
          assetTag: 'AST-003', covered: false, status: 'UNKNOWN', expiryDate: null, coverageType: null,
          message: 'Garantie non vérifiée : service indisponible', verified: false,
        }}
      />,
    )
    expect(screen.getByText('Garantie non vérifiable pour le moment')).toBeInTheDocument()
    expect(screen.getByText(/service indisponible/)).toBeInTheDocument()
  })

  it('indique simplement l’absence de contrat (NOT_FOUND)', () => {
    renderWithProviders(
      <CoverageSummary
        coverage={{ assetTag: 'AST-009', covered: false, status: 'NOT_FOUND', expiryDate: null, coverageType: null, message: null, verified: true }}
      />,
    )
    expect(screen.getByText(/Aucun contrat de garantie/)).toBeInTheDocument()
  })

  it('explique un circuit ouvert sur le Warranty Service', async () => {
    server.use(
      http.get(`${API}/equipments/2/warranty`, () =>
        HttpResponse.json({ title: 'Service indisponible', status: 503, service: 'warranty-service', remoteCode: 'CIRCUIT_OPEN' }, { status: 503 }),
      ),
    )
    renderWithProviders(<WarrantyPanel equipmentId={2} />)
    expect(await screen.findByText('Service de garantie temporairement indisponible')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Réessayer' })).toBeInTheDocument()
  })

  it('affiche une garantie active vérifiée', async () => {
    server.use(
      http.get(`${API}/equipments/1/warranty`, () =>
        HttpResponse.json({ assetTag: 'AST-001', covered: true, status: 'ACTIVE', expiryDate: '2027-06-30', coverageType: 'PREMIUM', message: 'Garantie active', verified: true }),
      ),
    )
    renderWithProviders(<WarrantyPanel equipmentId={1} />)
    expect(await screen.findByText('Premium')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Voir le contrat' })).toBeInTheDocument()
  })
})
