import LockOutlined from '@mui/icons-material/LockOutlined'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Paper from '@mui/material/Paper'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { login } from '../lib/auth'

/**
 * Comptes du realm (keycloak/assetpilot-realm.json) : un compte de démonstration (portail employé) et les
 * membres de l'équipe, administrateurs du parc (mot de passe = prénom).
 */
const DEMO_ACCOUNTS = [
  { username: 'demo', password: 'demo', role: 'Employée (portail, employée n° 1)' },
  { username: 'mohamed.triki', password: 'mohamed', role: 'Administrateur' },
  { username: 'omar.ezzeddine', password: 'omar', role: 'Administrateur' },
  { username: 'ibrahim.benabdallah', password: 'ibrahim', role: 'Administrateur' },
  { username: 'yessine.koubaa', password: 'yessine', role: 'Administrateur' },
]

/** Écran affiché quand la sécurité est activée et que personne n'est connecté. */
export function LoginPage() {
  const [pending, setPending] = useState(false)

  return (
    <Box sx={{ minHeight: '100vh', display: 'grid', placeItems: 'center', p: 2, bgcolor: 'background.default' }}>
      <Paper variant="outlined" sx={{ p: 4, maxWidth: 480, width: '100%' }}>
        <Box sx={{ display: 'flex', alignItems: 'center', gap: 1.5, mb: 2 }}>
          <LockOutlined color="primary" />
          <Typography variant="h5" component="h1" sx={{ fontWeight: 800, color: 'primary.main' }}>
            AssetPilot
          </Typography>
        </Box>
        <Typography sx={{ mb: 3 }} color="text.secondary">
          Connectez-vous avec votre compte employé ou service IT pour accéder au parc informatique.
        </Typography>
        <Button
          variant="contained"
          size="large"
          fullWidth
          disabled={pending}
          onClick={() => {
            setPending(true)
            login().catch(() => setPending(false))
          }}
        >
          Se connecter
        </Button>
        <Typography variant="subtitle2" sx={{ mt: 4, mb: 1 }}>
          Comptes de démonstration
        </Typography>
        <Table size="small" aria-label="Comptes de démonstration">
          <TableHead>
            <TableRow>
              <TableCell>Identifiant</TableCell>
              <TableCell>Mot de passe</TableCell>
              <TableCell>Rôle</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {DEMO_ACCOUNTS.map((account) => (
              <TableRow key={account.username}>
                <TableCell sx={{ fontFamily: 'monospace' }}>{account.username}</TableCell>
                <TableCell sx={{ fontFamily: 'monospace' }}>{account.password}</TableCell>
                <TableCell>{account.role}</TableCell>
              </TableRow>
            ))}
          </TableBody>
        </Table>
      </Paper>
    </Box>
  )
}
