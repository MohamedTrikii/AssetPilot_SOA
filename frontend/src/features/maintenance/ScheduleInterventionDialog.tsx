import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import TextField from '@mui/material/TextField'
import { useState } from 'react'
import { errorMessage } from '../../lib/errors'
import { localDateTimeToIso, tomorrowMorningLocal } from '../../lib/format'
import type { InterventionInfo } from '../../types/api'
import type { TrackedTicket } from './trackedTickets'
import { useScheduleIntervention } from './api'

interface ScheduleInterventionDialogProps {
  ticket: TrackedTicket | null
  onClose: () => void
  onScheduled?: (intervention: InterventionInfo) => void
}

export function ScheduleInterventionDialog(props: ScheduleInterventionDialogProps) {
  const mutation = useScheduleIntervention()
  return (
    <Dialog open={props.ticket !== null} onClose={mutation.isPending ? undefined : props.onClose} maxWidth="xs" fullWidth>
      <ScheduleInterventionDialogContent {...props} mutation={mutation} />
    </Dialog>
  )
}

/** Monté à l'ouverture et démonté à la fermeture par MUI : chaque ouverture repart d'un état neuf. */
function ScheduleInterventionDialogContent({ ticket, onClose, onScheduled, mutation }: ScheduleInterventionDialogProps & { mutation: ReturnType<typeof useScheduleIntervention> }) {
  const [scheduledAt, setScheduledAt] = useState(tomorrowMorningLocal())
  const [formError, setFormError] = useState<string | null>(null)
  // Heure de référence figée à l'ouverture : la date planifiée doit être postérieure
  const [openedAt] = useState(() => Date.now())

  const date = new Date(scheduledAt)
  const invalid = Number.isNaN(date.getTime()) || date.getTime() <= openedAt

  const submit = async () => {
    if (!ticket || invalid) return
    try {
      const intervention = await mutation.mutateAsync({
        maintenanceRequestId: ticket.maintenanceRequestId,
        scheduledAt: localDateTimeToIso(scheduledAt),
      })
      onScheduled?.(intervention)
      onClose()
    } catch (error) {
      setFormError(errorMessage(error))
    }
  }

  return (
    <>
      <DialogTitle>Planifier une intervention</DialogTitle>
      <DialogContent dividers>
        {formError && (
          <Alert severity="error" sx={{ mb: 2 }}>
            {formError}
          </Alert>
        )}
        <TextField
          type="datetime-local"
          label="Date de l'intervention"
          value={scheduledAt}
          onChange={(e) => setScheduledAt(e.target.value)}
          slotProps={{ inputLabel: { shrink: true } }}
          error={invalid}
          helperText={invalid ? 'La date doit être dans le futur' : `Demande ${ticket?.maintenanceRequestId ?? ''}`}
        />
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={mutation.isPending}>
          Annuler
        </Button>
        <Button variant="contained" onClick={() => void submit()} loading={mutation.isPending} disabled={invalid}>
          Planifier
        </Button>
      </DialogActions>
    </>
  )
}
