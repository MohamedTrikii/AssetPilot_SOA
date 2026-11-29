import FiberManualRecord from '@mui/icons-material/FiberManualRecord'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Chip from '@mui/material/Chip'
import Grid from '@mui/material/Grid'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { Link as RouterLink, useNavigate, useParams } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { StatusBadge } from '../../components/StatusBadge'
import { isApiError } from '../../lib/api'
import { errorMessage } from '../../lib/errors'
import { formatDateTime } from '../../lib/format'
import {
  INTERVENTION_ACTION_LABELS,
  INTERVENTION_STATUS,
  INTERVENTION_TRANSITIONS,
  isFinalInterventionStatus,
} from '../../lib/labels'
import type { InterventionStatus } from '../../types/api'
import { MessageThread } from '../messages/MessageThread'
import { InfoRow } from '../warranty/WarrantyPanel'
import { useIntervention, useUpdateInterventionStatus } from './api'
import { StatusTimeline } from './StatusTimeline'
import { useTrackedTickets } from './trackedTickets'
import { useInterventionStream, type StreamState } from './useInterventionStream'

const STREAM_STATE: Record<StreamState, { label: string; color: 'default' | 'success' | 'warning' | 'error' | 'info' }> = {
  idle: { label: 'Suivi inactif', color: 'default' },
  connecting: { label: 'Connexion…', color: 'info' },
  open: { label: 'En direct', color: 'success' },
  done: { label: 'Terminé', color: 'default' },
  error: { label: 'Flux interrompu', color: 'error' },
}

export default function InterventionDetailPage() {
  const id = decodeURIComponent(useParams().id ?? '')
  const navigate = useNavigate()
  const query = useIntervention(id)
  const update = useUpdateInterventionStatus()
  const ticket = useTrackedTickets().find((t) => t.interventionId === id)

  // Pas de flux à ouvrir pour une intervention déjà clôturée. Une fois ouvert, le suivi reste actif
  // jusqu'à l'événement final du serveur, même si le statut est changé depuis cette page.
  const live = query.data !== undefined && !isFinalInterventionStatus(query.data.status)
  const [tracking, setTracking] = useState(false)
  if (live && !tracking) setTracking(true) // ajustement d'état pendant le rendu (motif React recommandé)
  const stream = useInterventionStream(id, tracking)

  if (query.isPending) return <Skeleton variant="rounded" height={320} />

  if (query.error) {
    const notFound = isApiError(query.error) && query.error.status === 404
    return (
      <Alert
        severity={notFound ? 'info' : 'error'}
        action={<Button color="inherit" onClick={() => void navigate('/interventions')}>Retour</Button>}
      >
        {notFound ? `L'intervention « ${id} » n'existe pas.` : errorMessage(query.error)}
      </Alert>
    )
  }

  const intervention = query.data
  const transitions = INTERVENTION_TRANSITIONS[intervention.status]
  const streamStyle = STREAM_STATE[stream.state]

  const changeStatus = (status: InterventionStatus) => update.mutate({ id, status })

  return (
    <>
      <PageHeader
        breadcrumbs={[{ label: 'Interventions', to: '/interventions' }]}
        title={
          <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
            <span>Intervention {intervention.id}</span>
            <StatusBadge status={intervention.status} styles={INTERVENTION_STATUS} size="medium" />
          </Stack>
        }
        subtitle={`Équipement ${intervention.assetTag} · demande ${intervention.maintenanceRequestId}`}
        actions={transitions.map((status) => (
          <Button
            key={status}
            variant={status === 'CANCELLED' ? 'outlined' : 'contained'}
            color={status === 'CANCELLED' ? 'error' : status === 'COMPLETED' ? 'success' : 'primary'}
            loading={update.isPending && update.variables?.status === status}
            disabled={update.isPending}
            onClick={() => changeStatus(status)}
          >
            {INTERVENTION_ACTION_LABELS[status]}
          </Button>
        ))}
      />

      <Grid container spacing={3}>
        <Grid size={{ xs: 12, md: 5 }}>
          <Paper sx={{ p: 3 }}>
            <Typography variant="h6" gutterBottom>
              Détails
            </Typography>
            <InfoRow label="Statut">
              <StatusBadge status={intervention.status} styles={INTERVENTION_STATUS} />
            </InfoRow>
            <InfoRow label="Planifiée le">{formatDateTime(intervention.scheduledAt)}</InfoRow>
            <InfoRow label="Équipement">
              {ticket ? (
                <RouterLink to={`/equipments/${ticket.equipmentId}?tab=maintenance`}>{intervention.assetTag}</RouterLink>
              ) : (
                intervention.assetTag
              )}
            </InfoRow>
            <InfoRow label="Demande">{intervention.maintenanceRequestId}</InfoRow>
            {ticket && <InfoRow label="Description">{ticket.description}</InfoRow>}
            {transitions.length === 0 && (
              <Alert severity="info" sx={{ mt: 2 }}>
                Intervention clôturée : plus aucune transition n'est possible.
              </Alert>
            )}
          </Paper>
        </Grid>
        <Grid size={{ xs: 12, md: 7 }}>
          <Paper sx={{ p: 3 }}>
            <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 2 }}>
              <Box>
                <Typography variant="h6">Suivi en temps réel</Typography>
                <Typography variant="caption" color="text.secondary">
                  Server-Sent Events, alimentés par le streaming gRPC du Maintenance Service
                </Typography>
              </Box>
              <Chip
                size="small"
                color={streamStyle.color}
                icon={<FiberManualRecord sx={{ fontSize: 12 }} />}
                label={streamStyle.label}
                aria-live="polite"
              />
            </Stack>
            {stream.error && (
              <Alert severity="warning" sx={{ mb: 2 }}>
                {stream.error}
              </Alert>
            )}
            <StatusTimeline events={stream.events} />
            {stream.state === 'idle' && !live && (
              <Typography variant="body2" color="text.secondary">
                Cette intervention est clôturée : il n'y a plus de changement à suivre.
              </Typography>
            )}
          </Paper>
        </Grid>
        <Grid size={12}>
          <Paper sx={{ p: 3 }}>
            <Typography variant="h6">Discussion avec le service IT</Typography>
            <Typography variant="caption" color="text.secondary" component="div" sx={{ mb: 2 }}>
              Messages relayés par le Notification Service (gRPC) ; l'autre partie est prévenue en temps réel
            </Typography>
            <MessageThread interventionId={intervention.id} />
          </Paper>
        </Grid>
      </Grid>
    </>
  )
}

