import { zodResolver } from '@hookform/resolvers/zod'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import FormControlLabel from '@mui/material/FormControlLabel'
import Stack from '@mui/material/Stack'
import Switch from '@mui/material/Switch'
import TextField from '@mui/material/TextField'
import { useState } from 'react'
import { Controller, useForm, useWatch } from 'react-hook-form'
import { z } from 'zod'
import { applyServerErrors } from '../../lib/forms'
import { localDateTimeToIso, tomorrowMorningLocal } from '../../lib/format'
import type { EquipmentResponse, MaintenanceTicket } from '../../types/api'
import { useDeclareBreakdown } from './api'

const schema = z
  .object({
    description: z.string().trim().min(1, 'Décrivez la panne').max(1000, '1000 caractères maximum'),
    schedule: z.boolean(),
    scheduledAt: z.string(),
  })
  .superRefine((values, ctx) => {
    if (!values.schedule) return
    const date = new Date(values.scheduledAt)
    if (Number.isNaN(date.getTime())) ctx.addIssue({ code: 'custom', path: ['scheduledAt'], message: 'Date invalide' })
    else if (date <= new Date()) ctx.addIssue({ code: 'custom', path: ['scheduledAt'], message: 'La date doit être dans le futur' })
  })

type FormValues = z.infer<typeof schema>

interface DeclareBreakdownDialogProps {
  open: boolean
  equipment: EquipmentResponse
  onClose: () => void
  onDeclared: (ticket: MaintenanceTicket) => void
  /** Proposer de planifier l'intervention (service IT) ; un employé déclare seulement la panne (US-070) */
  allowSchedule?: boolean
}

/** Déclarer une panne : vérification de garantie (SOAP) puis demande et intervention (gRPC). */
export function DeclareBreakdownDialog(props: DeclareBreakdownDialogProps) {
  const mutation = useDeclareBreakdown()
  return (
    <Dialog open={props.open} onClose={mutation.isPending ? undefined : props.onClose} maxWidth="sm" fullWidth>
      <DeclareBreakdownDialogContent {...props} mutation={mutation} />
    </Dialog>
  )
}

/** Monté à l'ouverture et démonté à la fermeture par MUI : chaque ouverture repart d'un état neuf. */
function DeclareBreakdownDialogContent({ equipment, onClose, onDeclared, mutation, allowSchedule = true }: DeclareBreakdownDialogProps & { mutation: ReturnType<typeof useDeclareBreakdown> }) {
  const [formError, setFormError] = useState<string | null>(null)
  const { control, handleSubmit, setError } = useForm<FormValues>({
    resolver: zodResolver(schema),
    defaultValues: { description: '', schedule: allowSchedule, scheduledAt: tomorrowMorningLocal() },
  })
  const schedule = useWatch({ control, name: 'schedule' })


  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      const ticket = await mutation.mutateAsync({
        equipmentId: equipment.id,
        body: {
          description: values.description.trim(),
          scheduledAt: values.schedule ? localDateTimeToIso(values.scheduledAt) : null,
        },
      })
      onDeclared(ticket)
      onClose()
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ['description', 'scheduledAt']))
    }
  })

  return (
    <>
      <form onSubmit={onSubmit} noValidate>
        <DialogTitle>Déclarer une panne — {equipment.assetTag}</DialogTitle>
        <DialogContent dividers>
          <DialogContentText sx={{ mb: 2 }}>
            La garantie est vérifiée auprès du Warranty Service (SOAP), puis la demande est créée dans le Maintenance
            Service (gRPC). L'équipement passe en maintenance.
          </DialogContentText>
          {formError && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {formError}
            </Alert>
          )}
          <Stack spacing={2}>
            <Controller
              name="description"
              control={control}
              render={({ field, fieldState }) => (
                <TextField {...field} label="Description de la panne" required multiline minRows={3} autoFocus
                  error={!!fieldState.error} helperText={fieldState.error?.message} />
              )}
            />
            {allowSchedule && <Controller
              name="schedule"
              control={control}
              render={({ field }) => (
                <FormControlLabel
                  control={<Switch checked={field.value} onChange={(e) => field.onChange(e.target.checked)} />}
                  label="Planifier une intervention maintenant"
                />
              )}
            />}
            {schedule && (
              <Controller
                name="scheduledAt"
                control={control}
                render={({ field, fieldState }) => (
                  <TextField {...field} type="datetime-local" label="Date de l'intervention"
                    slotProps={{ inputLabel: { shrink: true } }}
                    error={!!fieldState.error} helperText={fieldState.error?.message} />
                )}
              />
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={mutation.isPending}>
            Annuler
          </Button>
          <Button type="submit" variant="contained" color="warning" loading={mutation.isPending}>
            Déclarer la panne
          </Button>
        </DialogActions>
      </form>
    </>
  )
}
