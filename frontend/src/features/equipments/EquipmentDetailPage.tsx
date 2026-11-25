import AssignmentReturnOutlined from '@mui/icons-material/AssignmentReturnOutlined'
import BlockOutlined from '@mui/icons-material/BlockOutlined'
import BuildOutlined from '@mui/icons-material/BuildOutlined'
import DeleteOutlined from '@mui/icons-material/DeleteOutlined'
import EditOutlined from '@mui/icons-material/EditOutlined'
import PersonAddOutlined from '@mui/icons-material/PersonAddOutlined'
import RestoreOutlined from '@mui/icons-material/RestoreOutlined'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Tab from '@mui/material/Tab'
import Tabs from '@mui/material/Tabs'
import Tooltip from '@mui/material/Tooltip'
import { useState } from 'react'
import { useNavigate, useParams, useSearchParams } from 'react-router'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { ConflictDialog } from '../../components/ConflictDialog'
import { PageHeader } from '../../components/PageHeader'
import { StatusBadge } from '../../components/StatusBadge'
import { isApiError } from '../../lib/api'
import { errorMessage } from '../../lib/errors'
import { formatDate } from '../../lib/format'
import { EQUIPMENT_STATUS, EQUIPMENT_TYPE_LABELS } from '../../lib/labels'
import type { AssignmentResponse, MaintenanceTicket } from '../../types/api'
import { useAssignments } from '../assignments/api'
import { AssignDialog } from '../assignments/AssignDialog'
import { AssignmentTable } from '../assignments/AssignmentTable'
import { ReturnDialog } from '../assignments/ReturnDialog'
import { DeclareBreakdownDialog } from '../maintenance/DeclareBreakdownDialog'
import { EquipmentMaintenancePanel } from '../maintenance/EquipmentMaintenancePanel'
import { InfoRow, WarrantyPanel } from '../warranty/WarrantyPanel'
import { toEquipmentRequest, useDeleteEquipment, useEquipment, useUpdateEquipment } from './api'
import { EquipmentFormDialog } from './EquipmentFormDialog'

const TABS = ['details', 'warranty', 'assignments', 'maintenance'] as const
type TabKey = (typeof TABS)[number]

export default function EquipmentDetailPage() {
  const id = Number(useParams().id)
  const navigate = useNavigate()
  const [params, setParams] = useSearchParams()
  const tab: TabKey = TABS.includes(params.get('tab') as TabKey) ? (params.get('tab') as TabKey) : 'details'

  const query = useEquipment(id)
  const assignments = useAssignments({ equipmentId: id })
  const update = useUpdateEquipment()
  const remove = useDeleteEquipment()

  const [editing, setEditing] = useState(false)
  const [assigning, setAssigning] = useState(false)
  const [returning, setReturning] = useState<AssignmentResponse | null>(null)
  const [declaring, setDeclaring] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)
  const [conflict, setConflict] = useState(false)
  const [lastTicket, setLastTicket] = useState<MaintenanceTicket | null>(null)

  const setTab = (next: TabKey) => {
    const copy = new URLSearchParams(params)
    copy.set('tab', next)
    setParams(copy, { replace: true })
  }

  if (!Number.isFinite(id)) return <Alert severity="error">Identifiant d'équipement invalide</Alert>

  if (query.isPending) {
    return (
      <Stack spacing={2}>
        <Skeleton variant="text" width={300} height={48} />
        <Skeleton variant="rounded" height={300} />
      </Stack>
    )
  }

  if (query.error) {
    const notFound = isApiError(query.error) && query.error.status === 404
    return (
      <Alert
        severity={notFound ? 'info' : 'error'}
        action={<Button color="inherit" onClick={() => void navigate('/equipments')}>Retour à la liste</Button>}
      >
        {notFound ? "Cet équipement n'existe pas ou a été supprimé." : errorMessage(query.error)}
      </Alert>
    )
  }

  const { data: equipment, etag } = query.data
  const activeAssignment = assignments.data?.find((a) => a.status === 'ACTIVE') ?? null
  const hasHistory = (assignments.data?.length ?? 0) > 0

  /** Hors service / remise à disposition : PUT protégé par If-Match */
  const changeStatus = async (status: 'AVAILABLE' | 'RETIRED') => {
    try {
      await update.mutateAsync({ id, etag, body: toEquipmentRequest(equipment, { status }) })
    } catch (error) {
      if (isApiError(error) && error.status === 412) setConflict(true)
    }
  }

  const deleteEquipment = async () => {
    try {
      await remove.mutateAsync({ id, etag })
      setConfirmDelete(false)
      void navigate('/equipments', { replace: true })
    } catch (error) {
      setConfirmDelete(false)
      if (isApiError(error) && error.status === 412) setConflict(true)
    }
  }

  const deleteBlockedReason =
    equipment.status === 'IN_MAINTENANCE'
      ? 'Un équipement en maintenance ne peut pas être supprimé'
      : hasHistory
        ? "Cet équipement a un historique d'affectation : mettez-le hors service plutôt que de le supprimer"
        : null

  return (
    <>
      <PageHeader
        breadcrumbs={[{ label: 'Équipements', to: '/equipments' }]}
        title={
          <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center' }}>
            <span>{equipment.name}</span>
            <StatusBadge status={equipment.status} styles={EQUIPMENT_STATUS} size="medium" />
          </Stack>
        }
        subtitle={`${equipment.assetTag} · ${EQUIPMENT_TYPE_LABELS[equipment.type]}`}
        actions={
          <>
            <Button startIcon={<EditOutlined />} variant="outlined" onClick={() => setEditing(true)}>
              Modifier
            </Button>
            {equipment.status === 'AVAILABLE' && (
              <Button startIcon={<PersonAddOutlined />} variant="outlined" onClick={() => setAssigning(true)}>
                Affecter
              </Button>
            )}
            {activeAssignment && (
              <Button startIcon={<AssignmentReturnOutlined />} variant="outlined" onClick={() => setReturning(activeAssignment)}>
                Restituer
              </Button>
            )}
            {equipment.status !== 'RETIRED' && equipment.status !== 'IN_MAINTENANCE' && (
              <Button startIcon={<BuildOutlined />} variant="contained" color="warning" onClick={() => setDeclaring(true)}>
                Déclarer une panne
              </Button>
            )}
            {equipment.status === 'AVAILABLE' && (
              <Button startIcon={<BlockOutlined />} color="inherit" loading={update.isPending} onClick={() => void changeStatus('RETIRED')}>
                Mettre hors service
              </Button>
            )}
            {equipment.status === 'RETIRED' && (
              <Button startIcon={<RestoreOutlined />} color="inherit" loading={update.isPending} onClick={() => void changeStatus('AVAILABLE')}>
                Remettre en service
              </Button>
            )}
            <Tooltip title={deleteBlockedReason ?? ''}>
              <span>
                <Button startIcon={<DeleteOutlined />} color="error" disabled={deleteBlockedReason !== null} onClick={() => setConfirmDelete(true)}>
                  Supprimer
                </Button>
              </span>
            </Tooltip>
          </>
        }
      />

      <Paper>
        <Tabs value={tab} onChange={(_e, value: TabKey) => setTab(value)} sx={{ borderBottom: 1, borderColor: 'divider', px: 2 }} variant="scrollable">
          <Tab value="details" label="Détails" />
          <Tab value="warranty" label="Garantie" />
          <Tab value="assignments" label="Affectations" />
          <Tab value="maintenance" label="Maintenance" />
        </Tabs>
        <Box sx={{ p: 3 }}>
          {tab === 'details' && (
            <Box>
              <InfoRow label="Étiquette d'inventaire">{equipment.assetTag}</InfoRow>
              <InfoRow label="Nom">{equipment.name}</InfoRow>
              <InfoRow label="Type">{EQUIPMENT_TYPE_LABELS[equipment.type]}</InfoRow>
              <InfoRow label="Marque">{equipment.brand}</InfoRow>
              <InfoRow label="Modèle">{equipment.model}</InfoRow>
              <InfoRow label="Numéro de série">{equipment.serialNumber}</InfoRow>
              <InfoRow label="Date d'achat">{formatDate(equipment.purchaseDate)}</InfoRow>
              <InfoRow label="Affecté à">{activeAssignment ? activeAssignment.employeeName : '—'}</InfoRow>
              <InfoRow label="Version (ETag)">
                <code>{etag}</code>
              </InfoRow>
            </Box>
          )}
          {tab === 'warranty' && <WarrantyPanel equipmentId={id} />}
          {tab === 'assignments' && <AssignmentTable query={assignments} hideEquipment onReturn={setReturning} />}
          {tab === 'maintenance' && (
            <EquipmentMaintenancePanel equipmentId={id} lastTicket={lastTicket} onDeclare={() => setDeclaring(true)}
              canDeclare={equipment.status !== 'RETIRED' && equipment.status !== 'IN_MAINTENANCE'} />
          )}
        </Box>
      </Paper>

      <EquipmentFormDialog open={editing} onClose={() => setEditing(false)} equipment={query.data} />
      <AssignDialog open={assigning} onClose={() => setAssigning(false)} equipment={equipment} />
      <ReturnDialog assignment={returning} onClose={() => setReturning(null)} />
      <DeclareBreakdownDialog
        open={declaring}
        equipment={equipment}
        onClose={() => setDeclaring(false)}
        onDeclared={(ticket) => {
          setLastTicket(ticket)
          setTab('maintenance')
        }}
      />
      <ConfirmDialog
        open={confirmDelete}
        title="Supprimer l'équipement ?"
        confirmLabel="Supprimer"
        destructive
        pending={remove.isPending}
        onConfirm={() => void deleteEquipment()}
        onClose={() => setConfirmDelete(false)}
      >
        {equipment.assetTag} — {equipment.name} sera définitivement supprimé.
      </ConfirmDialog>
      <ConflictDialog
        open={conflict}
        reloading={query.isFetching}
        onReload={() => void query.refetch().then(() => setConflict(false))}
        onClose={() => setConflict(false)}
      />
    </>
  )
}
