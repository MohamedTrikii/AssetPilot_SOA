import BuildOutlined from '@mui/icons-material/BuildOutlined'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import type { MaintenanceTicket } from '../../types/api'
import { TicketCard } from './TicketCard'
import { TrackedTicketList } from './TrackedTicketList'
import { useTrackedTickets } from './trackedTickets'

interface EquipmentMaintenancePanelProps {
  equipmentId: number
  /** Ticket renvoyé par la dernière déclaration, affiché en entier */
  lastTicket: MaintenanceTicket | null
  canDeclare: boolean
  onDeclare: () => void
}

export function EquipmentMaintenancePanel({ equipmentId, lastTicket, canDeclare, onDeclare }: EquipmentMaintenancePanelProps) {
  const tickets = useTrackedTickets().filter((t) => t.equipmentId === equipmentId)

  return (
    <Stack spacing={3}>
      {lastTicket && <TicketCard ticket={lastTicket} />}
      <Box>
        <Stack direction="row" sx={{ justifyContent: 'space-between', alignItems: 'center', mb: 1 }}>
          <Typography variant="h6">Demandes suivies</Typography>
          {canDeclare && (
            <Button startIcon={<BuildOutlined />} color="warning" variant="outlined" onClick={onDeclare}>
              Déclarer une panne
            </Button>
          )}
        </Stack>
        <Alert severity="info" variant="outlined" sx={{ mb: 2 }}>
          L'API ne liste pas les demandes de maintenance : seules celles déclarées depuis ce navigateur apparaissent ici.
        </Alert>
        <TrackedTicketList tickets={tickets} hideEquipment />
      </Box>
    </Stack>
  )
}
