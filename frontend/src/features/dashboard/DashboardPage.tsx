import ArrowForward from '@mui/icons-material/ArrowForward'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardActionArea from '@mui/material/CardActionArea'
import CardContent from '@mui/material/CardContent'
import Grid from '@mui/material/Grid'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { Link as RouterLink } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { errorMessage } from '../../lib/errors'
import { EQUIPMENT_STATUS } from '../../lib/labels'
import { EQUIPMENT_STATUSES } from '../../types/api'
import { useAssignments } from '../assignments/api'
import { AssignmentTable } from '../assignments/AssignmentTable'
import { useEquipments } from '../equipments/api'
import { TrackedTicketList } from '../maintenance/TrackedTicketList'
import { useTrackedTickets } from '../maintenance/trackedTickets'

export default function DashboardPage() {
  const equipments = useEquipments()
  const activeAssignments = useAssignments({ status: 'ACTIVE' })
  const tickets = useTrackedTickets().slice(0, 5)

  const counts = EQUIPMENT_STATUSES.map((status) => ({
    status,
    count: equipments.data?.filter((e) => e.status === status).length ?? 0,
  }))

  return (
    <>
      <PageHeader title="Tableau de bord" subtitle="Vue d'ensemble du parc informatique" />
      {equipments.error && (
        <Alert severity="error" sx={{ mb: 3 }}>
          {errorMessage(equipments.error)}
        </Alert>
      )}
      <Grid container spacing={2} sx={{ mb: 3 }}>
        {counts.map(({ status, count }) => (
          <Grid key={status} size={{ xs: 6, md: 3 }}>
            <Card>
              <CardActionArea component={RouterLink} to={`/equipments?status=${status}`}>
                <CardContent>
                  <Typography variant="body2" color="text.secondary">
                    {EQUIPMENT_STATUS[status].label}
                  </Typography>
                  {equipments.isPending ? (
                    <Skeleton width={60} height={48} />
                  ) : (
                    <Typography variant="h4" component="p" color={EQUIPMENT_STATUS[status].color === 'default' ? 'text.secondary' : `${EQUIPMENT_STATUS[status].color}.main`}>
                      {count}
                    </Typography>
                  )}
                </CardContent>
              </CardActionArea>
            </Card>
          </Grid>
        ))}
      </Grid>
      <Grid container spacing={3}>
        <Grid size={{ xs: 12, lg: 6 }}>
          <Paper sx={{ p: 3 }}>
            <SectionTitle title="Affectations en cours" to="/assignments?status=ACTIVE" />
            <AssignmentTable query={activeAssignments} />
          </Paper>
        </Grid>
        <Grid size={{ xs: 12, lg: 6 }}>
          <Paper sx={{ p: 3 }}>
            <SectionTitle title="Dernières interventions suivies" to="/interventions" />
            <TrackedTicketList tickets={tickets} />
          </Paper>
        </Grid>
      </Grid>
    </>
  )
}

function SectionTitle({ title, to }: { title: string; to: string }) {
  return (
    <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1 }}>
      <Typography variant="h6">{title}</Typography>
      <Box>
        <Button component={RouterLink} to={to} endIcon={<ArrowForward />} size="small">
          Tout voir
        </Button>
      </Box>
    </Stack>
  )
}
