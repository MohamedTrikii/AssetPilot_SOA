import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import type { AppNotification } from './api'
import { NotificationBell } from './NotificationBell'

const base: AppNotification = {
  id: 'n-1',
  recipient: 'employee:1',
  category: 'MAINTENANCE',
  eventType: 'maintenance.intervention.completed',
  title: 'Intervention terminée',
  message: 'La maintenance de votre équipement AST-001 est terminée.',
  assetId: 'AST-001',
  referenceId: 'INT-1',
  createdAt: '2026-12-01T10:00:00Z',
  read: false,
  readAt: null,
}

describe('NotificationBell', () => {
  // Plusieurs interactions MUI sous jsdom : plus lent que le délai par défaut de 5 s
  it('affiche les non-lues, marque comme lue au clic et marque tout comme lu', { timeout: 30_000 }, async () => {
    const calls: string[] = []
    let unread = 2
    server.use(
      http.get(`${API}/notifications`, () =>
        HttpResponse.json({
          notifications: [base, { ...base, id: 'n-2', eventType: 'asset.equipment.assigned', title: 'Nouvel équipement affecté', referenceId: '7' }],
          unreadCount: unread,
        })),
      http.patch(`${API}/notifications/:id/read`, ({ params }) => {
        calls.push(`read ${String(params.id)}`)
        unread = 1
        return HttpResponse.json({ ...base, read: true })
      }),
      http.post(`${API}/notifications/read-all`, () => {
        calls.push('read-all')
        unread = 0
        return HttpResponse.json({ updatedCount: 1 })
      }),
    )
    const user = userEvent.setup()
    renderWithProviders(<NotificationBell />)

    const bell = await screen.findByRole('button', { name: 'Notifications, 2 non lue(s)' })
    await user.click(bell)
    expect(await screen.findByText('Intervention terminée')).toBeInTheDocument()
    expect(screen.getByText('Nouvel équipement affecté')).toBeInTheDocument()

    // Une affectation ne renvoie vers aucune page : la liste reste ouverte
    await user.click(screen.getByText('Nouvel équipement affecté'))
    await waitFor(() => expect(calls).toContain('read n-2'))
    await waitFor(() => expect(screen.getByRole('button', { name: 'Tout marquer comme lu' })).toBeEnabled())

    await user.click(screen.getByRole('button', { name: 'Tout marquer comme lu' }))
    await waitFor(() => expect(calls).toContain('read-all'))
    // La liste ouverte est modale : la cloche derrière est masquée (aria-hidden)
    await waitFor(() => expect(screen.getByRole('button', { name: 'Notifications', hidden: true })).toBeInTheDocument())
  })

  it('signale un service indisponible', async () => {
    server.use(http.get(`${API}/notifications`, () =>
      HttpResponse.json({ status: 503, title: 'Erreur du service notification-service' }, { status: 503 })))
    const user = userEvent.setup()
    renderWithProviders(<NotificationBell />)

    await user.click(screen.getByRole('button', { name: 'Notifications' }))
    expect(await screen.findByText('Notifications indisponibles pour le moment.')).toBeInTheDocument()
  })
})
