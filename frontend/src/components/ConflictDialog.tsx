import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import Typography from '@mui/material/Typography'

interface ConflictDialogProps {
  open: boolean
  /** Relit la version actuelle sur le serveur (et son ETag) */
  onReload: () => void
  onClose: () => void
  reloading?: boolean
}

/**
 * Conflit de verrouillage optimiste (HTTP 412) : quelqu'un a modifié la ressource depuis sa lecture.
 * On n'écrase jamais silencieusement : l'utilisateur recharge, puis refait sa modification.
 */
export function ConflictDialog({ open, onReload, onClose, reloading = false }: ConflictDialogProps) {
  return (
    <Dialog open={open} onClose={onClose} maxWidth="sm" fullWidth aria-labelledby="conflict-title">
      <DialogTitle id="conflict-title">Modifié par quelqu'un d'autre</DialogTitle>
      <DialogContent>
        <Alert severity="warning" sx={{ mb: 2 }}>
          Cet équipement a été modifié par quelqu'un d'autre depuis que vous l'avez ouvert.
        </Alert>
        <Typography variant="body2" color="text.secondary">
          Vos changements n'ont pas été enregistrés, pour ne pas écraser les siens. Rechargez la version actuelle,
          puis refaites votre modification.
        </Typography>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Annuler</Button>
        <Button onClick={onReload} variant="contained" loading={reloading}>
          Recharger
        </Button>
      </DialogActions>
    </Dialog>
  )
}
