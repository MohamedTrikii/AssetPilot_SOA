import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogContentText from '@mui/material/DialogContentText'
import DialogTitle from '@mui/material/DialogTitle'
import FormControlLabel from '@mui/material/FormControlLabel'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Switch from '@mui/material/Switch'
import TextField from '@mui/material/TextField'
import { useState, type FormEvent } from 'react'
import { errorMessage } from '../../lib/errors'
import {
  useNotificationPreferences,
  useUpdateNotificationPreferences,
  type NotificationPreferences,
} from './api'

interface NotificationPreferencesDialogProps {
  open: boolean
  onClose: () => void
}

const EMAIL = /^[^@\s]+@[^@\s]+\.[^@\s]+$/

/** Choix des canaux de notification (US-072) : dans l'application et/ou par email. */
export function NotificationPreferencesDialog({ open, onClose }: NotificationPreferencesDialogProps) {
  const query = useNotificationPreferences(open)
  return (
    <Dialog open={open} onClose={onClose} maxWidth="xs" fullWidth aria-labelledby="notification-preferences-title">
      <DialogTitle id="notification-preferences-title">Mes préférences de notification</DialogTitle>
      {query.isPending && (
        <DialogContent dividers>
          <Skeleton variant="rounded" height={120} aria-label="Chargement" />
        </DialogContent>
      )}
      {query.isError && (
        <DialogContent dividers>
          <Alert severity="error">{errorMessage(query.error)}</Alert>
        </DialogContent>
      )}
      {/* Clé : formulaire remis à zéro à chaque ouverture, à partir des valeurs du serveur */}
      {query.data && <PreferencesForm key={String(open)} initial={query.data} onClose={onClose} />}
    </Dialog>
  )
}

function PreferencesForm({ initial, onClose }: { initial: NotificationPreferences; onClose: () => void }) {
  const mutation = useUpdateNotificationPreferences()
  const [inApp, setInApp] = useState(initial.inApp)
  const [email, setEmail] = useState(initial.email)
  const [address, setAddress] = useState(initial.emailAddress ?? '')
  const [error, setError] = useState<string | null>(null)

  const trimmed = address.trim()
  const addressError = trimmed !== '' && !EMAIL.test(trimmed) ? 'Adresse email invalide' : null

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    if (addressError) return
    setError(null)
    try {
      await mutation.mutateAsync({ inApp, email, emailAddress: trimmed || null })
      onClose()
    } catch (e) {
      setError(errorMessage(e))
    }
  }

  return (
    <form onSubmit={(e) => void submit(e)} noValidate>
      <DialogContent dividers>
        <DialogContentText sx={{ mb: 2 }}>
          Choisissez comment être prévenu : pannes, interventions, affectations, garanties qui expirent.
        </DialogContentText>
        {error && (
          <Alert severity="error" sx={{ mb: 2 }}>
            {error}
          </Alert>
        )}
        <Stack spacing={1.5}>
          <FormControlLabel
            control={<Switch checked={inApp} onChange={(e) => setInApp(e.target.checked)} />}
            label="Dans l'application (cloche)"
          />
          <FormControlLabel
            control={<Switch checked={email} onChange={(e) => setEmail(e.target.checked)} />}
            label="Par email"
          />
          {email && (
            <TextField
              label="Adresse email"
              type="email"
              value={address}
              onChange={(e) => setAddress(e.target.value)}
              error={addressError !== null}
              helperText={addressError ?? "Laisser vide pour utiliser l'adresse de votre fiche"}
            />
          )}
          {!inApp && !email && (
            <Alert severity="warning">Vous ne recevrez plus aucune notification.</Alert>
          )}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={mutation.isPending}>
          Annuler
        </Button>
        <Button type="submit" variant="contained" loading={mutation.isPending} disabled={addressError !== null}>
          Enregistrer
        </Button>
      </DialogActions>
    </form>
  )
}
