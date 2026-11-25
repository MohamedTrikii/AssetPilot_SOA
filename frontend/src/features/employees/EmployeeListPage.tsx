import AddIcon from '@mui/icons-material/Add'
import SearchIcon from '@mui/icons-material/Search'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import InputAdornment from '@mui/material/InputAdornment'
import Paper from '@mui/material/Paper'
import TextField from '@mui/material/TextField'
import { DataGrid, type GridColDef } from '@mui/x-data-grid'
import { useMemo, useState } from 'react'
import { useNavigate } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { errorMessage } from '../../lib/errors'
import type { EmployeeResponse } from '../../types/api'
import { fullName, useEmployees } from './api'
import { EmployeeFormDialog } from './EmployeeFormDialog'

const columns: GridColDef<EmployeeResponse>[] = [
  { field: 'name', headerName: 'Nom', minWidth: 200, flex: 1.2, valueGetter: (_v, row) => fullName(row) },
  { field: 'email', headerName: 'Email', minWidth: 220, flex: 1.4 },
  { field: 'department', headerName: 'Service', minWidth: 140, flex: 1 },
  { field: 'jobTitle', headerName: 'Poste', minWidth: 160, flex: 1 },
]

export default function EmployeeListPage() {
  const navigate = useNavigate()
  const query = useEmployees()
  const [search, setSearch] = useState('')
  const [creating, setCreating] = useState(false)

  const rows = useMemo(() => {
    const term = search.trim().toLowerCase()
    if (!term) return query.data ?? []
    return (query.data ?? []).filter((e) =>
      [fullName(e), e.email, e.department ?? '', e.jobTitle ?? ''].some((v) => v.toLowerCase().includes(term)),
    )
  }, [query.data, search])

  return (
    <>
      <PageHeader
        title="Employés"
        subtitle="Personnes auxquelles un équipement peut être affecté"
        actions={
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreating(true)}>
            Nouvel employé
          </Button>
        }
      />
      <Paper sx={{ p: 2 }}>
        <TextField
          label="Rechercher"
          placeholder="Nom, email, service…"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
          slotProps={{ input: { startAdornment: <InputAdornment position="start"><SearchIcon /></InputAdornment> } }}
          sx={{ mb: 2, maxWidth: 480 }}
        />
        {query.error && (
          <Alert severity="error" sx={{ mb: 2 }} action={<Button color="inherit" size="small" onClick={() => void query.refetch()}>Réessayer</Button>}>
            {errorMessage(query.error)}
          </Alert>
        )}
        <DataGrid
          rows={rows}
          columns={columns}
          loading={query.isPending}
          autoHeight
          disableRowSelectionOnClick
          onRowClick={({ row }) => void navigate(`/employees/${row.id}`)}
          initialState={{ pagination: { paginationModel: { pageSize: 25 } }, sorting: { sortModel: [{ field: 'name', sort: 'asc' }] } }}
          pageSizeOptions={[10, 25, 50]}
          localeText={{ noRowsLabel: search ? 'Aucun employé ne correspond à la recherche' : 'Aucun employé' }}
          sx={{ border: 0, '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Paper>
      <EmployeeFormDialog open={creating} onClose={() => setCreating(false)} onSaved={(saved) => void navigate(`/employees/${saved.id}`)} />
    </>
  )
}
