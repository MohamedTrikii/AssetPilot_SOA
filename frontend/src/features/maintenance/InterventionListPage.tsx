import SearchIcon from '@mui/icons-material/Search'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { TrackedTicketList } from './TrackedTicketList'
import { useTrackedTickets } from './trackedTickets'

export default function InterventionListPage() {
  const tickets = useTrackedTickets()
  const navigate = useNavigate()
  const [searchId, setSearchId] = useState('')

  const openIntervention = (event: FormEvent) => {
    event.preventDefault()
    const id = searchId.trim()
    if (id) void navigate(`/interventions/${encodeURIComponent(id)}`)
  }

  return (
    <>
      <PageHeader
        title="Interventions"
        subtitle="Demandes de maintenance et interventions du Maintenance Service (gRPC)"
      />
      <Stack spacing={3}>
        <Paper component="form" onSubmit={openIntervention} sx={{ p: 2 }}>
          <Typography variant="subtitle1" sx={{ fontWeight: 600, mb: 1 }}>
            Ouvrir une intervention par son identifiant
          </Typography>
          <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
            <TextField
              label="Identifiant de l'intervention"
              placeholder="Ex. INT-010"
              value={searchId}
              onChange={(e) => setSearchId(e.target.value)}
            />
            <Button type="submit" variant="contained" startIcon={<SearchIcon />} disabled={!searchId.trim()} sx={{ minWidth: 140 }}>
              Ouvrir
            </Button>
          </Stack>
        </Paper>
        <Alert severity="info" variant="outlined">
          L'API ne propose pas de liste des demandes ni des interventions : cette page affiche celles déclarées depuis ce
          navigateur. Leur état est relu en direct sur le serveur.
        </Alert>
        <TrackedTicketList tickets={tickets} />
      </Stack>
    </>
  )
}
