import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { http, HttpResponse } from 'msw'
import { describe, expect, it, vi } from 'vitest'
import { renderWithProviders } from '../../test/render'
import { API, server } from '../../test/server'
import type { EquipmentResponse } from '../../types/api'
import { EquipmentFormDialog } from './EquipmentFormDialog'

const laptop: EquipmentResponse = {
  id: 7,
  assetTag: 'AST-007',
  name: 'Laptop Dell',
  type: 'LAPTOP',
  brand: 'Dell',
  model: 'Latitude',
  serialNumber: 'SN-007',
  purchaseDate: '2025-01-10',
  status: 'AVAILABLE',
}

describe('modification d’un équipement (verrouillage optimiste)', () => {
  it("envoie l'ETag lu dans If-Match", async () => {
    const ifMatch = vi.fn()
    server.use(
      http.put(`${API}/equipments/7`, async ({ request }) => {
        ifMatch(request.headers.get('If-Match'))
        const body = (await request.json()) as EquipmentResponse
        return HttpResponse.json({ ...laptop, name: body.name }, { headers: { ETag: '"equipment-7-v4"' } })
      }),
    )
    const onClose = vi.fn()
    const user = userEvent.setup()
    renderWithProviders(<EquipmentFormDialog open onClose={onClose} equipment={{ data: laptop, etag: '"equipment-7-v3"' }} />)

    const name = screen.getByLabelText(/^Nom/)
    await user.clear(name)
    await user.type(name, 'Laptop Dell 14"')
    await user.click(screen.getByRole('button', { name: 'Enregistrer' }))

    await waitFor(() => expect(onClose).toHaveBeenCalled())
    expect(ifMatch).toHaveBeenCalledWith('"equipment-7-v3"')
  })

  it('affiche le dialogue de conflit sur 412, puis réessaie avec la version rechargée', async () => {
    const etags: (string | null)[] = []
    server.use(
      http.put(`${API}/equipments/7`, ({ request }) => {
        const etag = request.headers.get('If-Match')
        etags.push(etag)
        if (etag === '"equipment-7-v3"') {
          return HttpResponse.json(
            { title: 'Précondition non satisfaite', status: 412, detail: "L'équipement a changé depuis sa dernière lecture" },
            { status: 412 },
          )
        }
        return HttpResponse.json({ ...laptop, name: 'Renommé' }, { headers: { ETag: '"equipment-7-v5"' } })
      }),
      // Version modifiée entre-temps par quelqu'un d'autre
      http.get(`${API}/equipments/7`, () =>
        HttpResponse.json({ ...laptop, brand: 'Lenovo' }, { headers: { ETag: '"equipment-7-v4"' } }),
      ),
    )
    const onClose = vi.fn()
    const user = userEvent.setup()
    renderWithProviders(<EquipmentFormDialog open onClose={onClose} equipment={{ data: laptop, etag: '"equipment-7-v3"' }} />)

    await user.clear(screen.getByLabelText(/^Nom/))
    await user.type(screen.getByLabelText(/^Nom/), 'Renommé')
    await user.click(screen.getByRole('button', { name: 'Enregistrer' }))

    const conflict = await screen.findByRole('dialog', { name: /modifié par quelqu'un d'autre/i })
    expect(onClose).not.toHaveBeenCalled()

    await user.click(within(conflict).getByRole('button', { name: 'Recharger' }))
    // Le formulaire repart de la version actuelle : la marque modifiée par l'autre utilisateur apparaît
    await waitFor(() => expect(screen.getByLabelText(/^Marque/)).toHaveValue('Lenovo'))
    // Attendre la fin de la fermeture du dialogue de conflit : tant qu'il est affiché, le formulaire est masqué (aria-hidden)
    await waitFor(() => expect(screen.queryByRole('dialog', { name: /modifié par quelqu'un d'autre/i })).not.toBeInTheDocument())

    await user.clear(screen.getByLabelText(/^Nom/))
    await user.type(screen.getByLabelText(/^Nom/), 'Renommé')
    await user.click(screen.getByRole('button', { name: 'Enregistrer' }))

    await waitFor(() => expect(onClose).toHaveBeenCalled())
    expect(etags).toEqual(['"equipment-7-v3"', '"equipment-7-v4"'])
  })

  it('reporte les erreurs de validation du serveur sur les champs', async () => {
    server.use(
      http.post(`${API}/equipments`, () =>
        HttpResponse.json(
          { title: 'Requête invalide', status: 400, errors: { serialNumber: 'Ce numéro de série existe déjà' } },
          { status: 400 },
        ),
      ),
    )
    const user = userEvent.setup()
    renderWithProviders(<EquipmentFormDialog open onClose={vi.fn()} />)

    await user.type(screen.getByLabelText(/^Étiquette d'inventaire/), 'AST-100')
    await user.type(screen.getByLabelText(/^Numéro de série/), 'SN-1')
    await user.type(screen.getByLabelText(/^Nom/), 'Écran')
    await user.click(screen.getByRole('button', { name: 'Créer' }))

    expect(await screen.findByText('Ce numéro de série existe déjà')).toBeInTheDocument()
  })

  it('valide côté client avant tout appel', async () => {
    const user = userEvent.setup()
    renderWithProviders(<EquipmentFormDialog open onClose={vi.fn()} />)
    await user.type(screen.getByLabelText(/^Étiquette d'inventaire/), 'AST 100')
    await user.click(screen.getByRole('button', { name: 'Créer' }))
    expect(await screen.findByText(/Caractères autorisés/)).toBeInTheDocument()
    expect(screen.getByText('Le nom est obligatoire')).toBeInTheDocument()
  })
})
