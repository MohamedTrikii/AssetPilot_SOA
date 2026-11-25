import CloseIcon from '@mui/icons-material/Close'
import Button from '@mui/material/Button'
import IconButton from '@mui/material/IconButton'
import Link from '@mui/material/Link'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { Link as RouterLink } from 'react-router'
import { EmptyState } from '../../components/QueryState'
import { StatusBadge } from '../../components/StatusBadge'
import { formatDateTime } from '../../lib/format'
import { INTERVENTION_STATUS, WARRANTY_STATUS } from '../../lib/labels'
import { useInterventions } from './api'
import { ScheduleInterventionDialog } from './ScheduleInterventionDialog'
import { trackedTickets, type TrackedTicket } from './trackedTickets'

interface TrackedTicketListProps {
  tickets: TrackedTicket[]
  hideEquipment?: boolean
}

/** Demandes suivies localement, avec l'état à jour de leur intervention relu sur le serveur. */
export function TrackedTicketList({ tickets, hideEquipment = false }: TrackedTicketListProps) {
  const interventionIds = tickets.flatMap((t) => (t.interventionId ? [t.interventionId] : []))
  const interventions = useInterventions(interventionIds)
  const [scheduling, setScheduling] = useState<TrackedTicket | null>(null)

  if (tickets.length === 0) return <EmptyState>Aucune demande de maintenance suivie</EmptyState>

  return (
    <>
      <TableContainer component={Paper}>
        <Table size="small" aria-label="Demandes de maintenance suivies">
          <TableHead>
            <TableRow>
              {!hideEquipment && <TableCell>Équipement</TableCell>}
              <TableCell>Demande</TableCell>
              <TableCell>Garantie</TableCell>
              <TableCell>Intervention</TableCell>
              <TableCell>Planifiée le</TableCell>
              <TableCell align="right">Actions</TableCell>
            </TableRow>
          </TableHead>
          <TableBody>
            {tickets.map((ticket) => {
              const index = ticket.interventionId ? interventionIds.indexOf(ticket.interventionId) : -1
              const intervention = index >= 0 ? interventions[index] : undefined
              return (
                <TableRow key={ticket.maintenanceRequestId} hover>
                  {!hideEquipment && (
                    <TableCell>
                      <Link component={RouterLink} to={`/equipments/${ticket.equipmentId}?tab=maintenance`}>
                        {ticket.assetTag}
                      </Link>
                    </TableCell>
                  )}
                  <TableCell>
                    <Typography variant="body2" sx={{ fontWeight: 600 }}>
                      {ticket.maintenanceRequestId}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      {ticket.description} · {formatDateTime(ticket.createdAt)}
                    </Typography>
                  </TableCell>
                  <TableCell>
                    {ticket.warranty ? <StatusBadge status={ticket.warranty.status} styles={WARRANTY_STATUS} /> : '—'}
                  </TableCell>
                  <TableCell>
                    {!ticket.interventionId ? (
                      <Typography variant="body2" color="text.secondary">Non planifiée</Typography>
                    ) : intervention?.isPending ? (
                      <Skeleton width={90} />
                    ) : intervention?.data ? (
                      <StatusBadge status={intervention.data.status} styles={INTERVENTION_STATUS} />
                    ) : (
                      <Typography variant="body2" color="error">Indisponible</Typography>
                    )}
                  </TableCell>
                  <TableCell>{formatDateTime(intervention?.data?.scheduledAt)}</TableCell>
                  <TableCell align="right">
                    <Stack direction="row" spacing={1} sx={{ justifyContent: 'flex-end' }}>
                      {ticket.interventionId ? (
                        <Button size="small" component={RouterLink} to={`/interventions/${encodeURIComponent(ticket.interventionId)}`}>
                          Suivre
                        </Button>
                      ) : (
                        <Button size="small" onClick={() => setScheduling(ticket)}>
                          Planifier
                        </Button>
                      )}
                      <Tooltip title="Retirer du suivi (la demande reste sur le serveur)">
                        <IconButton size="small" aria-label="Retirer du suivi" onClick={() => trackedTickets.remove(ticket.maintenanceRequestId)}>
                          <CloseIcon fontSize="small" />
                        </IconButton>
                      </Tooltip>
                    </Stack>
                  </TableCell>
                </TableRow>
              )
            })}
          </TableBody>
        </Table>
      </TableContainer>
      <ScheduleInterventionDialog ticket={scheduling} onClose={() => setScheduling(null)} />
    </>
  )
}
