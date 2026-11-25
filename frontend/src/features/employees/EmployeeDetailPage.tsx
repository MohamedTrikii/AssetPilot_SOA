import DeleteOutlined from '@mui/icons-material/DeleteOutlined'
import EditOutlined from '@mui/icons-material/EditOutlined'
import PersonAddOutlined from '@mui/icons-material/PersonAddOutlined'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Grid from '@mui/material/Grid'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { useNavigate, useParams } from 'react-router'
import { ConfirmDialog } from '../../components/ConfirmDialog'
import { PageHeader } from '../../components/PageHeader'
import { isApiError } from '../../lib/api'
import { errorMessage } from '../../lib/errors'
import type { AssignmentResponse } from '../../types/api'
import { useAssignments } from '../assignments/api'
import { AssignDialog } from '../assignments/AssignDialog'
import { AssignmentTable } from '../assignments/AssignmentTable'
import { ReturnDialog } from '../assignments/ReturnDialog'
import { InfoRow } from '../warranty/WarrantyPanel'
import { fullName, useDeleteEmployee, useEmployee } from './api'
import { EmployeeFormDialog } from './EmployeeFormDialog'

export default function EmployeeDetailPage() {
  const id = Number(useParams().id)
  const navigate = useNavigate()
  const query = useEmployee(id)
  const assignments = useAssignments({ employeeId: id })
  const remove = useDeleteEmployee()
  const [editing, setEditing] = useState(false)
  const [assigning, setAssigning] = useState(false)
  const [returning, setReturning] = useState<AssignmentResponse | null>(null)
  const [confirmDelete, setConfirmDelete] = useState(false)

  if (!Number.isFinite(id)) return <Alert severity="error">Identifiant d'employé invalide</Alert>
  if (query.isPending) return <Skeleton variant="rounded" height={300} />
  if (query.error) {
    const notFound = isApiError(query.error) && query.error.status === 404
    return (
      <Alert severity={notFound ? 'info' : 'error'} action={<Button color="inherit" onClick={() => void navigate('/employees')}>Retour à la liste</Button>}>
        {notFound ? "Cet employé n'existe pas ou a été supprimé." : errorMessage(query.error)}
      </Alert>
    )
  }

  const employee = query.data
  const activeCount = assignments.data?.filter((a) => a.status === 'ACTIVE').length ?? 0

  const deleteEmployee = async () => {
    try {
      await remove.mutateAsync(id)
      void navigate('/employees', { replace: true })
    } finally {
      setConfirmDelete(false)
    }
  }

  return (
    <>
      <PageHeader
        breadcrumbs={[{ label: 'Employés', to: '/employees' }]}
        title={fullName(employee)}
        subtitle={[employee.jobTitle, employee.department].filter(Boolean).join(' · ') || employee.email}
        actions={
          <>
            <Button startIcon={<EditOutlined />} variant="outlined" onClick={() => setEditing(true)}>
              Modifier
            </Button>
            <Button startIcon={<PersonAddOutlined />} variant="outlined" onClick={() => setAssigning(true)}>
              Affecter un équipement
            </Button>
            <Tooltip title={activeCount > 0 ? "Restituez d'abord ses équipements" : ''}>
              <span>
                <Button startIcon={<DeleteOutlined />} color="error" disabled={activeCount > 0} onClick={() => setConfirmDelete(true)}>
                  Supprimer
                </Button>
              </span>
            </Tooltip>
          </>
        }
      />
      <Grid container spacing={3}>
        <Grid size={{ xs: 12, md: 4 }}>
          <Paper sx={{ p: 3 }}>
            <Typography variant="h6" gutterBottom>
              Coordonnées
            </Typography>
            <InfoRow label="Email">{employee.email}</InfoRow>
            <InfoRow label="Service">{employee.department}</InfoRow>
            <InfoRow label="Poste">{employee.jobTitle}</InfoRow>
            <InfoRow label="Équipements actuels">{activeCount}</InfoRow>
          </Paper>
        </Grid>
        <Grid size={{ xs: 12, md: 8 }}>
          <Paper sx={{ p: 3 }}>
            <Typography variant="h6" gutterBottom>
              Affectations
            </Typography>
            <AssignmentTable query={assignments} hideEmployee onReturn={setReturning} />
          </Paper>
        </Grid>
      </Grid>
      <EmployeeFormDialog open={editing} onClose={() => setEditing(false)} employee={employee} />
      <AssignDialog open={assigning} onClose={() => setAssigning(false)} employee={employee} />
      <ReturnDialog assignment={returning} onClose={() => setReturning(null)} />
      <ConfirmDialog
        open={confirmDelete}
        title="Supprimer l'employé ?"
        confirmLabel="Supprimer"
        destructive
        pending={remove.isPending}
        onConfirm={() => void deleteEmployee().catch(() => undefined)}
        onClose={() => setConfirmDelete(false)}
      >
        {fullName(employee)} sera définitivement supprimé.
      </ConfirmDialog>
    </>
  )
}
