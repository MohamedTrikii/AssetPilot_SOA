import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import type { InterventionMessage } from './api'
import { MessageThread } from './MessageThread'

const question: InterventionMessage = {
  id: 'm-1',
  interventionId: 'INT-1',
  assetId: 'AST-001',
  author: 'employee:1',
  authorName: 'Amine Gharbi',
  body: "L'écran clignote encore.",
  createdAt: '2026-12-01T10:00:00Z',
  mine: false,
}

describe('MessageThread', () => {
  it('affiche le fil et envoie un message', { timeout: 30_000 }, async () => {
    let sent: unknown
    server.use(
      http.get(`${API}/interventions/INT-1/messages`, () => HttpResponse.json([question])),
      http.post(`${API}/interventions/INT-1/messages`, async ({ request }) => {
        sent = await request.json()
        return HttpResponse.json(
          { ...question, id: 'm-2', author: 'it-service', authorName: 'it.agent', body: 'Nous passons demain.', mine: true },
          { status: 201 },
        )
      }),
    )
    const user = userEvent.setup()
    renderWithProviders(<MessageThread interventionId="INT-1" />)

    expect(await screen.findByText("L'écran clignote encore.")).toBeInTheDocument()
    await user.type(screen.getByLabelText('Votre message'), 'Nous passons demain.')
    await user.click(screen.getByRole('button', { name: 'Envoyer' }))

    expect(await screen.findByText('Nous passons demain.')).toBeInTheDocument()
    expect(sent).toEqual({ body: 'Nous passons demain.' })
    await waitFor(() => expect(screen.getByLabelText('Votre message')).toHaveValue(''))
  })

  it("explique le refus d'accès", async () => {
    server.use(http.get(`${API}/interventions/INT-1/messages`, () =>
      HttpResponse.json({ status: 403, title: 'Forbidden' }, { status: 403 })))
    renderWithProviders(<MessageThread interventionId="INT-1" />)

    expect(await screen.findByText(/Seuls le service IT et l'employé/)).toBeInTheDocument()
  })
})
