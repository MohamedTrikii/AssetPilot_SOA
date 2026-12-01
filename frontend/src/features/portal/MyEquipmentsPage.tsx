import ReportProblemOutlined from '@mui/icons-material/ReportProblemOutlined'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardActions from '@mui/material/CardActions'
import CardContent from '@mui/material/CardContent'
import Grid from '@mui/material/Grid'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { QueryState } from '../../components/QueryState'
import { StatusBadge } from '../../components/StatusBadge'
import { formatDate } from '../../lib/format'
import { EQUIPMENT_STATUS, EQUIPMENT_TYPE_LABELS } from '../../lib/labels'
import type { EquipmentResponse } from '../../types/api'
import { DeclareBreakdownDialog } from '../maintenance/DeclareBreakdownDialog'
import { portalKeys, useMyEquipments, usePortalEmployee } from './api'
import { PortalEmployeePicker } from './PortalEmployeePicker'

/** Portail employé (US-070) : mes équipements, et la déclaration d'une panne sur l'un d'eux. */
export default function MyEquipmentsPage() {
  const { employeeId, securityEnabled, setDemoId } = usePortalEmployee()
  const query = useMyEquipments(employeeId, securityEnabled)
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [declaring, setDeclaring] = useState<EquipmentResponse | null>(null)

  return (
    <>
      <PageHeader title="Mes équipements" subtitle="Équipements qui vous sont affectés" />
      <Stack spacing={3}>
        <PortalEmployeePicker employeeId={employeeId} securityEnabled={securityEnabled} onChange={setDemoId} />
        {employeeId !== null && (
          <QueryState query={query} isEmpty={(items) => items.length === 0} empty="Aucun équipement ne vous est affecté.">
            {(items) => (
              <Grid container spacing={2}>
                {items.map(({ assignmentId, assignedAt, equipment }) => (
                  <Grid key={assignmentId} size={{ xs: 12, sm: 6, md: 4 }}>
                    <Card variant="outlined" sx={{ height: '100%', display: 'flex', flexDirection: 'column' }}>
                      <CardContent sx={{ flexGrow: 1 }}>
                        <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'flex-start', mb: 1 }}>
                          <Typography variant="subtitle1" sx={{ fontWeight: 600 }}>
                            {equipment.name}
                          </Typography>
                          <StatusBadge status={equipment.status} styles={EQUIPMENT_STATUS} />
                        </Stack>
                        <Typography variant="body2" color="text.secondary">
                          {equipment.assetTag} · {EQUIPMENT_TYPE_LABELS[equipment.type]}
                          {equipment.brand ? ` · ${equipment.brand}` : ''}
                        </Typography>
                        <Typography variant="body2" color="text.secondary">
                          Affecté le {formatDate(assignedAt)}
                        </Typography>
                      </CardContent>
                      <CardActions>
                        <Button
                          color="warning"
                          startIcon={<ReportProblemOutlined />}
                          onClick={() => setDeclaring(equipment)}
                          disabled={equipment.status === 'RETIRED'}
                        >
                          Déclarer une panne
                        </Button>
                      </CardActions>
                    </Card>
                  </Grid>
                ))}
              </Grid>
            )}
          </QueryState>
        )}
      </Stack>
      {declaring && (
        <DeclareBreakdownDialog
          open
          equipment={declaring}
          allowSchedule={false}
          onClose={() => setDeclaring(null)}
          onDeclared={() => {
            // Le service IT est notifié par le Notification Service ; le ticket apparaît dans « Mes tickets »
            void queryClient.invalidateQueries({ queryKey: portalKeys.all })
            void navigate('/me/tickets')
          }}
        />
      )}
    </>
  )
}
