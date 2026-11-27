import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardActions from '@mui/material/CardActions'
import CardContent from '@mui/material/CardContent'
import Divider from '@mui/material/Divider'
import Grid from '@mui/material/Grid'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'
import { StatusBadge } from '../../components/StatusBadge'
import { formatDateTime } from '../../lib/format'
import { INTERVENTION_STATUS, MAINTENANCE_REQUEST_STATUS } from '../../lib/labels'
import type { MaintenanceTicket } from '../../types/api'
import { CoverageSummary, InfoRow } from '../warranty/WarrantyPanel'

/** Résultat d'une déclaration de panne : garantie (SOAP), demande et intervention (gRPC). */
export function TicketCard({ ticket }: { ticket: MaintenanceTicket }) {
  const { maintenanceRequest: request, intervention, warranty } = ticket
  return (
    <Card variant="outlined">
      <CardContent>
        <Typography variant="h6" gutterBottom>
          Demande {request.id}
        </Typography>
        <Grid container spacing={3}>
          <Grid size={{ xs: 12, md: 6 }}>
            <Typography variant="overline" color="text.secondary">
              Garantie vérifiée (SOAP)
            </Typography>
            <CoverageSummary coverage={warranty} />
          </Grid>
          <Grid size={{ xs: 12, md: 6 }}>
            <Typography variant="overline" color="text.secondary">
              Maintenance (gRPC)
            </Typography>
            <InfoRow label="Demande">
              <StatusBadge status={request.status} styles={MAINTENANCE_REQUEST_STATUS} />
            </InfoRow>
            <InfoRow label="Créée le">{formatDateTime(request.createdAt)}</InfoRow>
            <InfoRow label="Description">{request.description}</InfoRow>
            <Divider sx={{ my: 1 }} />
            {intervention ? (
              <>
                <InfoRow label="Intervention">
                  <StatusBadge status={intervention.status} styles={INTERVENTION_STATUS} />
                </InfoRow>
                <InfoRow label="Planifiée le">{formatDateTime(intervention.scheduledAt)}</InfoRow>
              </>
            ) : (
              <Alert severity="info">Aucune intervention planifiée pour le moment.</Alert>
            )}
          </Grid>
        </Grid>
      </CardContent>
      <CardActions>
        {intervention ? (
          <Button component={RouterLink} to={`/interventions/${encodeURIComponent(intervention.id)}`} variant="contained">
            Suivre l'intervention en direct
          </Button>
        ) : (
          <Button component={RouterLink} to="/interventions" variant="outlined">
            Planifier depuis les interventions
          </Button>
        )}
      </CardActions>
    </Card>
  )
}
