import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Link from '@mui/material/Link'
import { DataGrid, type GridColDef } from '@mui/x-data-grid'
import { useMemo } from 'react'
import { Link as RouterLink } from 'react-router'
import { StatusBadge } from '../../components/StatusBadge'
import { errorMessage } from '../../lib/errors'
import { formatDate } from '../../lib/format'
import { ASSIGNMENT_STATUS } from '../../lib/labels'
import type { AssignmentResponse, AssignmentStatus } from '../../types/api'

interface AssignmentTableProps {
  query: { data: AssignmentResponse[] | undefined; isPending: boolean; error: unknown; refetch: () => unknown }
  hideEquipment?: boolean
  hideEmployee?: boolean
  onReturn?: (assignment: AssignmentResponse) => void
}

export function AssignmentTable({ query, hideEquipment = false, hideEmployee = false, onReturn }: AssignmentTableProps) {
  const columns = useMemo<GridColDef<AssignmentResponse>[]>(() => {
    const all: (GridColDef<AssignmentResponse> | false)[] = [
      !hideEquipment && {
        field: 'assetTag',
        headerName: 'Équipement',
        minWidth: 150,
        flex: 1,
        renderCell: ({ row }) => (
          <Link component={RouterLink} to={`/equipments/${row.equipmentId}`} onClick={(e) => e.stopPropagation()}>
            {row.assetTag}
          </Link>
        ),
      },
      !hideEmployee && {
        field: 'employeeName',
        headerName: 'Employé',
        minWidth: 180,
        flex: 1.2,
        renderCell: ({ row }) => (
          <Link component={RouterLink} to={`/employees/${row.employeeId}`} onClick={(e) => e.stopPropagation()}>
            {row.employeeName}
          </Link>
        ),
      },
      { field: 'assignedAt', headerName: 'Affecté le', minWidth: 130, valueFormatter: (v: string) => formatDate(v) },
      { field: 'returnedAt', headerName: 'Restitué le', minWidth: 130, valueFormatter: (v: string | null) => formatDate(v) },
      {
        field: 'status',
        headerName: 'Statut',
        minWidth: 120,
        renderCell: ({ value }) => <StatusBadge status={value as AssignmentStatus} styles={ASSIGNMENT_STATUS} />,
      },
      { field: 'notes', headerName: 'Notes', minWidth: 160, flex: 1.5, sortable: false },
      onReturn !== undefined && {
        field: 'actions',
        headerName: '',
        minWidth: 120,
        sortable: false,
        filterable: false,
        renderCell: ({ row }) =>
          row.status === 'ACTIVE' ? (
            <Button size="small" onClick={() => onReturn(row)}>
              Restituer
            </Button>
          ) : null,
      },
    ]
    return all.filter((c): c is GridColDef<AssignmentResponse> => c !== false)
  }, [hideEquipment, hideEmployee, onReturn])

  if (query.error) {
    return (
      <Alert severity="error" action={<Button color="inherit" size="small" onClick={() => void query.refetch()}>Réessayer</Button>}>
        {errorMessage(query.error)}
      </Alert>
    )
  }

  return (
    <DataGrid
      rows={query.data ?? []}
      columns={columns}
      loading={query.isPending}
      autoHeight
      disableRowSelectionOnClick
      initialState={{
        pagination: { paginationModel: { pageSize: 10 } },
        sorting: { sortModel: [{ field: 'assignedAt', sort: 'desc' }] },
      }}
      pageSizeOptions={[10, 25, 50]}
      localeText={{ noRowsLabel: 'Aucune affectation' }}
      sx={{ border: 0 }}
    />
  )
}
