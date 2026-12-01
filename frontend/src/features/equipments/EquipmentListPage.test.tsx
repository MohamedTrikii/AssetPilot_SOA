import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import type { EquipmentResponse } from '../../types/api'
import EquipmentListPage from './EquipmentListPage'

function equipment(id: number): EquipmentResponse {
  return {
    id,
    assetTag: `AST-${String(id).padStart(3, '0')}`,
    name: `Laptop ${id}`,
    type: 'LAPTOP',
    brand: 'Dell',
    model: 'Latitude',
    serialNumber: `SN-${id}`,
    purchaseDate: '2025-01-10',
    status: 'AVAILABLE',
  }
}

describe('liste des équipements paginée côté serveur (US-012)', () => {
  it("demande une page à l'API et affiche le total reçu dans X-Total-Count", async () => {
    const calls: URLSearchParams[] = []
    server.use(
      http.get(`${API}/equipments`, ({ request }) => {
        const params = new URL(request.url).searchParams
        calls.push(params)
        const items = params.get('q') === 'dell' ? [equipment(3)] : [equipment(1), equipment(2)]
        const total = params.get('q') === 'dell' ? 1 : 60
        return HttpResponse.json(items, { headers: { 'X-Total-Count': String(total) } })
      }),
    )
    const user = userEvent.setup()
    renderWithProviders(<EquipmentListPage />, { route: '/equipments?status=AVAILABLE' })

    expect(await screen.findByText('AST-001')).toBeInTheDocument()
    expect(screen.getByText(/1–25 sur 60|1–25 of 60/)).toBeInTheDocument()
    expect(Object.fromEntries(calls[0])).toEqual({ status: 'AVAILABLE', page: '0', size: '25', sort: 'assetTag,asc' })

    // La recherche part vers le serveur (après la temporisation), sans filtrer la page en local
    await user.type(screen.getByLabelText('Rechercher'), 'dell')
    expect(await screen.findByText('AST-003')).toBeInTheDocument()
    await waitFor(() => expect(calls.at(-1)?.get('q')).toBe('dell'))
    expect(calls.at(-1)?.get('page')).toBe('0')
    expect(screen.queryByText('AST-001')).not.toBeInTheDocument()
  })
})
