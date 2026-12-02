import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import { notificationLink, type AppNotification } from './api'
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

describe('notificationLink', () => {
  it("renvoie vers la page détaillée d'intervention pour un événement d'intervention avec identifiant", () => {
    expect(notificationLink(base)).toBe('/interventions/INT-1')
  })

  it("renvoie vers l'onglet Interventions pour une demande de maintenance", () => {
    const notif: AppNotification = {
      ...base,
      id: 'n-m1',
      eventType: 'maintenance.request.created',
      referenceId: 'MR-1',
    }
    expect(notificationLink(notif)).toBe('/interventions')
  })

  it("renvoie vers l'onglet Affectations pour une affectation d'équipement", () => {
    const notif: AppNotification = {
      ...base,
      id: 'n-2',
      category: 'ASSIGNMENT',
      eventType: 'asset.equipment.assigned',
      referenceId: '7',
    }
    expect(notificationLink(notif)).toBe('/assignments')
  })

  it("renvoie vers l'onglet Affectations pour un retour d'équipement", () => {
    const notif: AppNotification = {
      ...base,
      id: 'n-3',
      category: 'ASSIGNMENT',
      eventType: 'asset.equipment.returned',
      referenceId: '7',
    }
    expect(notificationLink(notif)).toBe('/assignments')
  })

  it("renvoie vers l'onglet Garanties pour une notification de renouvellement", () => {
    const notif: AppNotification = {
      ...base,
      id: 'n-4',
      category: 'MAINTENANCE',
      eventType: 'asset.warranty.renewed',
      referenceId: '42',
    }
    expect(notificationLink(notif)).toBe('/equipments/42?tab=warranty')
  })

  it('retombe sur la liste des garanties si la notification de renouvellement n’a pas d’identifiant numérique', () => {
    const notif: AppNotification = {
      ...base,
      id: 'n-4-old',
      category: 'MAINTENANCE',
      eventType: 'asset.warranty.renewed',
      referenceId: 'CONTRACT-2026-001',
    }
    expect(notificationLink(notif)).toBe('/warranties')
  })

  it("renvoie vers l'onglet Garanties pour une notification d'expiration", () => {
    const notif: AppNotification = {
      ...base,
      id: 'n-4-expiring',
      category: 'WARRANTY',
      eventType: 'warranty.expiring',
      referenceId: null,
    }
    expect(notificationLink(notif)).toBe('/warranties')
  })

  it('renvoie null pour un événement non reconnu sans catégorie correspondante', () => {
    const notif: AppNotification = {
      ...base,
      id: 'n-5',
      category: '',
      eventType: 'unknown.custom.event',
      referenceId: null,
    }
    expect(notificationLink(notif)).toBeNull()
  })
})

describe('NotificationBell', () => {
  // Plusieurs interactions MUI sous jsdom : plus lent que le délai par défaut de 5 s
  it('affiche les non-lues, navigue au clic vers l’onglet concerné et marque comme lue', { timeout: 30_000 }, async () => {
    const calls: string[] = []
    let unread = 2
    server.use(
      http.get(`${API}/notifications`, () =>
        HttpResponse.json({
          notifications: [
            base,
            { ...base, id: 'n-2', category: 'ASSIGNMENT', eventType: 'asset.equipment.assigned', title: 'Nouvel équipement affecté', referenceId: '7' },
          ],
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

    // Cliquer sur une notification marque comme lu et navigue vers l'onglet associé (fermant le popover)
    await user.click(screen.getByText('Nouvel équipement affecté'))
    await waitFor(() => expect(calls).toContain('read n-2'))
    // Le popover se ferme après la navigation
    await waitFor(() => expect(screen.queryByRole('presentation')).not.toBeInTheDocument())
  })

  it('permet de marquer toutes les notifications comme lues', { timeout: 30_000 }, async () => {
    const calls: string[] = []
    server.use(
      http.get(`${API}/notifications`, () =>
        HttpResponse.json({
          notifications: [base],
          unreadCount: 1,
        })),
      http.post(`${API}/notifications/read-all`, () => {
        calls.push('read-all')
        return HttpResponse.json({ updatedCount: 1 })
      }),
    )
    const user = userEvent.setup()
    renderWithProviders(<NotificationBell />)

    const bell = await screen.findByRole('button', { name: 'Notifications, 1 non lue(s)' })
    await user.click(bell)
    expect(await screen.findByText('Intervention terminée')).toBeInTheDocument()

    const markAllBtn = screen.getByRole('button', { name: 'Tout marquer comme lu' })
    expect(markAllBtn).toBeEnabled()
    await user.click(markAllBtn)
    await waitFor(() => expect(calls).toContain('read-all'))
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
