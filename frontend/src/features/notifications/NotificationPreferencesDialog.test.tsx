import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it, vi } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import { NotificationPreferencesDialog } from './NotificationPreferencesDialog'

describe('NotificationPreferencesDialog', () => {
  it('charge mes préférences puis enregistre les canaux choisis', async () => {
    let saved: unknown = null
    server.use(
      http.get(`${API}/notifications/preferences`, () =>
        HttpResponse.json({ recipient: 'employee:1', inApp: true, email: false, emailAddress: null }),
      ),
      http.put(`${API}/notifications/preferences`, async ({ request }) => {
        saved = await request.json()
        return HttpResponse.json({ recipient: 'employee:1', inApp: false, email: true, emailAddress: 'sami@example.com' })
      }),
    )
    const onClose = vi.fn()
    const user = userEvent.setup()
    renderWithProviders(<NotificationPreferencesDialog open onClose={onClose} />)

    const inApp = await screen.findByRole('switch', { name: "Dans l'application (cloche)" })
    expect(inApp).toBeChecked()
    await user.click(inApp)
    await user.click(screen.getByRole('switch', { name: 'Par email' }))

    const address = screen.getByLabelText('Adresse email')
    await user.type(address, 'pas-une-adresse')
    expect(screen.getByText('Adresse email invalide')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Enregistrer' })).toBeDisabled()

    await user.clear(address)
    await user.type(address, 'sami@example.com')
    await user.click(screen.getByRole('button', { name: 'Enregistrer' }))

    await waitFor(() => expect(onClose).toHaveBeenCalled())
    expect(saved).toEqual({ inApp: false, email: true, emailAddress: 'sami@example.com' })
  })

  it('prévient quand plus aucun canal n’est actif', async () => {
    server.use(
      http.get(`${API}/notifications/preferences`, () =>
        HttpResponse.json({ recipient: 'it-service', inApp: true, email: false, emailAddress: null }),
      ),
    )
    const user = userEvent.setup()
    renderWithProviders(<NotificationPreferencesDialog open onClose={() => {}} />)

    await user.click(await screen.findByRole('switch', { name: "Dans l'application (cloche)" }))
    expect(screen.getByText('Vous ne recevrez plus aucune notification.')).toBeInTheDocument()
  })
})
