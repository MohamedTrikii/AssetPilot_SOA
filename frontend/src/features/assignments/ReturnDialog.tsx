import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { useState } from 'react'
import { errorMessage } from '../../lib/errors'
import { emptyToNull } from '../../lib/forms'
import { formatDate, todayIso } from '../../lib/format'
import type { AssignmentResponse } from '../../types/api'
import { useReturnAssignment } from './api'

interface ReturnDialogProps {
  assignment: AssignmentResponse | null
  onClose: () => void
}

/** Restituer un équipement : l'affectation est clôturée et l'équipement redevient disponible. */
export function ReturnDialog(props: ReturnDialogProps) {
  const mutation = useReturnAssignment()
  return (
    <Dialog open={props.assignment !== null} onClose={mutation.isPending ? undefined : props.onClose} maxWidth="xs" fullWidth>
      <ReturnDialogContent {...props} mutation={mutation} />
    </Dialog>
  )
}

/** Monté à l'ouverture et démonté à la fermeture par MUI : chaque ouverture repart d'un état neuf. */
function ReturnDialogContent({ assignment, onClose, mutation }: ReturnDialogProps & { mutation: ReturnType<typeof useReturnAssignment> }) {
  const [returnedAt, setReturnedAt] = useState(todayIso())
  const [notes, setNotes] = useState(assignment?.notes ?? '')
  const [formError, setFormError] = useState<string | null>(null)

  const tooEarly = assignment !== null && returnedAt !== '' && returnedAt < assignment.assignedAt
  const inFuture = returnedAt > todayIso()

  const submit = async () => {
    if (!assignment || tooEarly || inFuture) return
    try {
      await mutation.mutateAsync({ id: assignment.id, body: { returnedAt: emptyToNull(returnedAt), notes: emptyToNull(notes) } })
      onClose()
    } catch (error) {
      setFormError(errorMessage(error))
    }
  }

  return (
    <>
      <DialogTitle>Restituer l'équipement</DialogTitle>
      <DialogContent dividers>
        {assignment && (
          <DialogContentText sx={{ mb: 2 }}>
            {assignment.assetTag}, affecté à {assignment.employeeName} depuis le {formatDate(assignment.assignedAt)}.
          </DialogContentText>
        )}
        {formError && (
          <Alert severity="error" sx={{ mb: 2 }}>
            {formError}
          </Alert>
        )}
        <Stack spacing={2}>
          <TextField
            type="date"
            label="Date de restitution"
            value={returnedAt}
            onChange={(e) => setReturnedAt(e.target.value)}
            slotProps={{ inputLabel: { shrink: true }, htmlInput: { min: assignment?.assignedAt, max: todayIso() } }}
            error={tooEarly || inFuture}
            helperText={
              tooEarly ? "La date de retour ne peut pas précéder la date d'affectation"
                : inFuture ? 'La date ne peut pas être dans le futur' : undefined
            }
          />
          <TextField label="Notes" value={notes} onChange={(e) => setNotes(e.target.value)} multiline minRows={2} />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={mutation.isPending}>
          Annuler
        </Button>
        <Button variant="contained" onClick={() => void submit()} loading={mutation.isPending} disabled={tooEarly || inFuture}>
          Restituer
        </Button>
      </DialogActions>
    </>
  )
}
