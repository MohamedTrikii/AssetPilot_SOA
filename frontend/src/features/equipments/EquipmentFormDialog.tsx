import { zodResolver } from '@hookform/resolvers/zod'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import Grid from '@mui/material/Grid'
import MenuItem from '@mui/material/MenuItem'
import TextField from '@mui/material/TextField'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { ConflictDialog } from '../../components/ConflictDialog'
import { isApiError } from '../../lib/api'
import { applyServerErrors } from '../../lib/forms'
import { EQUIPMENT_STATUS, EQUIPMENT_TYPE_LABELS } from '../../lib/labels'
import { todayIso } from '../../lib/format'
import {
  EQUIPMENT_TYPES,
  MANUAL_EQUIPMENT_STATUSES,
  type EquipmentResponse,
  type Versioned,
} from '../../types/api'
import { equipmentKeys, fetchEquipment, useCreateEquipment, useUpdateEquipment } from './api'
import { equipmentFormFields, equipmentFormSchema, toEquipmentBody, type EquipmentFormValues } from './schemas'

interface EquipmentFormDialogProps {
  open: boolean
  onClose: () => void
  /** Équipement à modifier, avec l'ETag de la version lue ; absent pour une création */
  equipment?: Versioned<EquipmentResponse>
  onSaved?: (saved: EquipmentResponse) => void
}

function toFormValues(equipment?: EquipmentResponse): EquipmentFormValues {
  return {
    assetTag: equipment?.assetTag ?? '',
    name: equipment?.name ?? '',
    type: equipment?.type ?? 'LAPTOP',
    serialNumber: equipment?.serialNumber ?? '',
    brand: equipment?.brand ?? '',
    model: equipment?.model ?? '',
    purchaseDate: equipment?.purchaseDate ?? '',
    status: equipment?.status === 'RETIRED' ? 'RETIRED' : 'AVAILABLE',
  }
}

/**
 * Le formulaire est monté à l'intérieur du dialogue : MUI le démonte à la fermeture, donc chaque
 * ouverture repart de la version lue (valeurs et ETag) sans effet de réinitialisation.
 */
export function EquipmentFormDialog(props: EquipmentFormDialogProps) {
  const createMutation = useCreateEquipment()
  const updateMutation = useUpdateEquipment()
  const pending = createMutation.isPending || updateMutation.isPending
  return (
    <Dialog open={props.open} onClose={pending ? undefined : props.onClose} maxWidth="md" fullWidth>
      <EquipmentForm {...props} createMutation={createMutation} updateMutation={updateMutation} pending={pending} />
    </Dialog>
  )
}

interface EquipmentFormProps extends EquipmentFormDialogProps {
  createMutation: ReturnType<typeof useCreateEquipment>
  updateMutation: ReturnType<typeof useUpdateEquipment>
  pending: boolean
}

function EquipmentForm({ onClose, equipment, onSaved, createMutation, updateMutation, pending }: EquipmentFormProps) {
  const editing = equipment !== undefined
  const queryClient = useQueryClient()
  const [formError, setFormError] = useState<string | null>(null)
  const [conflict, setConflict] = useState(false)
  const [reloading, setReloading] = useState(false)
  // Version sur laquelle l'utilisateur travaille : seule elle part dans If-Match
  const [baseEtag, setBaseEtag] = useState(equipment?.etag)

  // Le statut ne se change à la main que depuis AVAILABLE ou RETIRED
  const statusEditable = !editing || equipment.data.status === 'AVAILABLE' || equipment.data.status === 'RETIRED'

  const { control, handleSubmit, reset, setError, formState } = useForm<EquipmentFormValues>({
    resolver: zodResolver(equipmentFormSchema),
    defaultValues: toFormValues(equipment?.data),
  })

  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      if (editing && baseEtag) {
        const saved = await updateMutation.mutateAsync({
          id: equipment.data.id,
          body: toEquipmentBody(values, statusEditable),
          etag: baseEtag,
        })
        onSaved?.(saved.data)
      } else {
        const saved = await createMutation.mutateAsync(toEquipmentBody(values, true))
        onSaved?.(saved.data)
      }
      onClose()
    } catch (error) {
      if (isApiError(error) && error.status === 412) {
        setConflict(true)
        return
      }
      setFormError(applyServerErrors(error, setError, equipmentFormFields))
    }
  })

  /** 412 : relit la version actuelle et son ETag, et recharge le formulaire avec */
  const reload = async () => {
    if (!equipment) return
    setReloading(true)
    try {
      const fresh = await fetchEquipment(equipment.data.id)
      queryClient.setQueryData(equipmentKeys.detail(fresh.data.id), fresh)
      reset(toFormValues(fresh.data))
      setBaseEtag(fresh.etag)
      setConflict(false)
    } catch (error) {
      setFormError(applyServerErrors(error, setError, equipmentFormFields))
      setConflict(false)
    } finally {
      setReloading(false)
    }
  }

  return (
    <>
        <form onSubmit={onSubmit} noValidate>
          <DialogTitle>{editing ? `Modifier ${equipment.data.assetTag}` : 'Nouvel équipement'}</DialogTitle>
          <DialogContent dividers>
            {formError && (
              <Alert severity="error" sx={{ mb: 2 }}>
                {formError}
              </Alert>
            )}
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 6 }}>
                <Controller
                  name="assetTag"
                  control={control}
                  render={({ field, fieldState }) => (
                    <TextField {...field} label="Étiquette d'inventaire" required autoFocus
                      error={!!fieldState.error} helperText={fieldState.error?.message ?? 'Ex. AST-2026-001'} />
                  )}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <Controller
                  name="serialNumber"
                  control={control}
                  render={({ field, fieldState }) => (
                    <TextField {...field} label="Numéro de série" required
                      error={!!fieldState.error} helperText={fieldState.error?.message} />
                  )}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 8 }}>
                <Controller
                  name="name"
                  control={control}
                  render={({ field, fieldState }) => (
                    <TextField {...field} label="Nom" required error={!!fieldState.error} helperText={fieldState.error?.message} />
                  )}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 4 }}>
                <Controller
                  name="type"
                  control={control}
                  render={({ field, fieldState }) => (
                    <TextField {...field} select label="Type" required error={!!fieldState.error} helperText={fieldState.error?.message}>
                      {EQUIPMENT_TYPES.map((type) => (
                        <MenuItem key={type} value={type}>
                          {EQUIPMENT_TYPE_LABELS[type]}
                        </MenuItem>
                      ))}
                    </TextField>
                  )}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 4 }}>
                <Controller
                  name="brand"
                  control={control}
                  render={({ field, fieldState }) => (
                    <TextField {...field} label="Marque" error={!!fieldState.error} helperText={fieldState.error?.message} />
                  )}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 4 }}>
                <Controller
                  name="model"
                  control={control}
                  render={({ field, fieldState }) => (
                    <TextField {...field} label="Modèle" error={!!fieldState.error} helperText={fieldState.error?.message} />
                  )}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 4 }}>
                <Controller
                  name="purchaseDate"
                  control={control}
                  render={({ field, fieldState }) => (
                    <TextField {...field} type="date" label="Date d'achat"
                      slotProps={{ inputLabel: { shrink: true }, htmlInput: { max: todayIso() } }}
                      error={!!fieldState.error} helperText={fieldState.error?.message} />
                  )}
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <Controller
                  name="status"
                  control={control}
                  render={({ field }) => (
                    <TextField {...field} select label="Statut" disabled={!statusEditable}
                      helperText={statusEditable ? 'Affecté et en maintenance sont gérés automatiquement'
                        : `Statut actuel : ${EQUIPMENT_STATUS[equipment!.data.status].label} (géré automatiquement)`}>
                      {MANUAL_EQUIPMENT_STATUSES.map((status) => (
                        <MenuItem key={status} value={status}>
                          {EQUIPMENT_STATUS[status].label}
                        </MenuItem>
                      ))}
                    </TextField>
                  )}
                />
              </Grid>
            </Grid>
          </DialogContent>
          <DialogActions>
            <Button onClick={onClose} disabled={pending}>
              Annuler
            </Button>
            <Button type="submit" variant="contained" loading={pending} disabled={editing && !formState.isDirty}>
              {editing ? 'Enregistrer' : 'Créer'}
            </Button>
          </DialogActions>
        </form>
      <ConflictDialog open={conflict} reloading={reloading} onReload={() => void reload()} onClose={() => setConflict(false)} />
    </>
  )
}
