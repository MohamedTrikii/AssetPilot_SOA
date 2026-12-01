import ForumOutlined from '@mui/icons-material/ForumOutlined'
import Button from '@mui/material/Button'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import Table from '@mui/material/Table'
import TableBody from '@mui/material/TableBody'
import TableCell from '@mui/material/TableCell'
import TableContainer from '@mui/material/TableContainer'
import TableHead from '@mui/material/TableHead'
import TableRow from '@mui/material/TableRow'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { QueryState } from '../../components/QueryState'
import { StatusBadge } from '../../components/StatusBadge'
import { formatDateTime } from '../../lib/format'
import { INTERVENTION_STATUS, MAINTENANCE_REQUEST_STATUS } from '../../lib/labels'
import { useMyTickets, usePortalEmployee } from './api'
import { PortalEmployeePicker } from './PortalEmployeePicker'

/** Portail employé (US-070) : mes demandes de maintenance, leur statut et le fil de messages. */
export default function MyTicketsPage() {
  const { employeeId, securityEnabled, setDemoId } = usePortalEmployee()
  const query = useMyTickets(employeeId, securityEnabled)

  return (
    <>
      <PageHeader title="Mes tickets" subtitle="Pannes que vous avez déclarées ou qui concernent vos équipements" />
      <Stack spacing={3}>
        <PortalEmployeePicker employeeId={employeeId} securityEnabled={securityEnabled} onChange={setDemoId} />
        {employeeId !== null && (
          <QueryState query={query} isEmpty={(tickets) => tickets.length === 0} empty="Aucun ticket pour le moment.">
            {(tickets) => (
              <TableContainer component={Paper} variant="outlined">
                <Table size="small" aria-label="Mes tickets">
                  <TableHead>
                    <TableRow>
                      <TableCell>Déclaré le</TableCell>
                      <TableCell>Équipement</TableCell>
                      <TableCell>Description</TableCell>
                      <TableCell>Demande</TableCell>
                      <TableCell>Intervention</TableCell>
                      <TableCell align="right">Fil de messages</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {tickets.map(({ maintenanceRequest, latestIntervention, equipmentName, declaredByMe }) => (
                      <TableRow key={maintenanceRequest.id} hover>
                        <TableCell>{formatDateTime(maintenanceRequest.createdAt)}</TableCell>
                        <TableCell>
                          <Typography variant="body2">{equipmentName ?? maintenanceRequest.assetTag}</Typography>
                          <Typography variant="caption" color="text.secondary">
                            {maintenanceRequest.assetTag}
                            {declaredByMe ? '' : ' · déclaré par le service IT'}
                          </Typography>
                        </TableCell>
                        <TableCell sx={{ maxWidth: 320 }}>{maintenanceRequest.description}</TableCell>
                        <TableCell>
                          <StatusBadge status={maintenanceRequest.status} styles={MAINTENANCE_REQUEST_STATUS} />
                        </TableCell>
                        <TableCell>
                          {latestIntervention ? (
                            <Stack spacing={0.5}>
                              <StatusBadge status={latestIntervention.status} styles={INTERVENTION_STATUS} />
                              <Typography variant="caption" color="text.secondary">
                                {formatDateTime(latestIntervention.scheduledAt)}
                              </Typography>
                            </Stack>
                          ) : (
                            <Typography variant="body2" color="text.secondary">
                              En attente du service IT
                            </Typography>
                          )}
                        </TableCell>
                        <TableCell align="right">
                          {latestIntervention ? (
                            <Button
                              size="small"
                              startIcon={<ForumOutlined />}
                              component={RouterLink}
                              to={`/interventions/${encodeURIComponent(latestIntervention.id)}`}
                            >
                              Ouvrir
                            </Button>
                          ) : (
                            <Typography variant="caption" color="text.secondary">
                              Dès la planification
                            </Typography>
                          )}
                        </TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </QueryState>
        )}
      </Stack>
    </>
  )
}
