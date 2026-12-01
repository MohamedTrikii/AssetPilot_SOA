import AddIcon from '@mui/icons-material/Add'
import SearchIcon from '@mui/icons-material/Search'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import InputAdornment from '@mui/material/InputAdornment'
import MenuItem from '@mui/material/MenuItem'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { DataGrid, type GridColDef, type GridPaginationModel, type GridSortModel } from '@mui/x-data-grid'
import { useEffect, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { StatusBadge } from '../../components/StatusBadge'
import { errorMessage } from '../../lib/errors'
import { formatDate } from '../../lib/format'
import { EQUIPMENT_STATUS, EQUIPMENT_TYPE_LABELS } from '../../lib/labels'
import { EQUIPMENT_STATUSES, EQUIPMENT_TYPES, type EquipmentResponse, type EquipmentStatus, type EquipmentType } from '../../types/api'
import { useEquipmentPage } from './api'
import { EquipmentFormDialog } from './EquipmentFormDialog'

const columns: GridColDef<EquipmentResponse>[] = [
  { field: 'assetTag', headerName: 'Étiquette', minWidth: 140, flex: 0.8 },
  { field: 'name', headerName: 'Nom', minWidth: 200, flex: 1.5 },
  {
    field: 'type',
    headerName: 'Type',
    minWidth: 150,
    flex: 1,
    valueFormatter: (value: EquipmentType) => EQUIPMENT_TYPE_LABELS[value],
  },
  // Tri côté serveur (US-012) : seuls les champs acceptés par l'API sont triables
  { field: 'brand', headerName: 'Marque', minWidth: 110, flex: 0.8, sortable: false },
  { field: 'serialNumber', headerName: 'N° de série', minWidth: 140, flex: 1, sortable: false },
  {
    field: 'purchaseDate',
    headerName: "Date d'achat",
    minWidth: 130,
    valueFormatter: (value: string | null) => formatDate(value),
  },
  {
    field: 'status',
    headerName: 'Statut',
    minWidth: 150,
    renderCell: ({ value }) => <StatusBadge status={value as EquipmentStatus} styles={EQUIPMENT_STATUS} />,
  },
]

function isStatus(value: string | null): value is EquipmentStatus {
  return EQUIPMENT_STATUSES.includes(value as EquipmentStatus)
}

function isType(value: string | null): value is EquipmentType {
  return EQUIPMENT_TYPES.includes(value as EquipmentType)
}

const DEFAULT_SORT: GridSortModel = [{ field: 'assetTag', sort: 'asc' }]

/** Valeur recopiée après `delay` ms sans changement : évite un appel à l'API par touche. */
function useDebouncedValue<T>(value: T, delay = 300): T {
  const [debounced, setDebounced] = useState(value)
  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delay)
    return () => clearTimeout(timer)
  }, [value, delay])
  return debounced
}

export default function EquipmentListPage() {
  const navigate = useNavigate()
  // Filtres dans l'URL : la vue filtrée se partage et survit au rechargement
  const [params, setParams] = useSearchParams()
  const status = isStatus(params.get('status')) ? (params.get('status') as EquipmentStatus) : ''
  const type = isType(params.get('type')) ? (params.get('type') as EquipmentType) : ''
  const [search, setSearch] = useState('')
  const [creating, setCreating] = useState(false)
  const q = useDebouncedValue(search.trim())
  const [sortModel, setSortModel] = useState<GridSortModel>(DEFAULT_SORT)

  // Retour à la première page quand les filtres ou la recherche changent
  const filterKey = `${status}|${type}|${q}`
  const [pager, setPager] = useState({ key: filterKey, page: 0, pageSize: 25 })
  const paginationModel: GridPaginationModel = {
    page: pager.key === filterKey ? pager.page : 0,
    pageSize: pager.pageSize,
  }

  const sort = sortModel[0]?.sort ? `${sortModel[0].field},${sortModel[0].sort}` : undefined
  const query = useEquipmentPage({ status, type, q, sort, page: paginationModel.page, size: paginationModel.pageSize })

  const setFilter = (key: 'status' | 'type', value: string) => {
    const next = new URLSearchParams(params)
    if (value) next.set(key, value)
    else next.delete(key)
    setParams(next, { replace: true })
  }

  return (
    <>
      <PageHeader
        title="Équipements"
        subtitle="Parc informatique géré par l'Asset Service"
        actions={
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreating(true)}>
            Nouvel équipement
          </Button>
        }
      />
      <Paper sx={{ p: 2 }}>
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2 }}>
          <TextField
            label="Rechercher"
            placeholder="Étiquette, nom, numéro de série…"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            slotProps={{ input: { startAdornment: <InputAdornment position="start"><SearchIcon /></InputAdornment> } }}
            sx={{ flex: 2 }}
          />
          <TextField select label="Statut" value={status} onChange={(e) => setFilter('status', e.target.value)} sx={{ flex: 1 }}>
            <MenuItem value="">Tous</MenuItem>
            {EQUIPMENT_STATUSES.map((s) => (
              <MenuItem key={s} value={s}>
                {EQUIPMENT_STATUS[s].label}
              </MenuItem>
            ))}
          </TextField>
          <TextField select label="Type" value={type} onChange={(e) => setFilter('type', e.target.value)} sx={{ flex: 1 }}>
            <MenuItem value="">Tous</MenuItem>
            {EQUIPMENT_TYPES.map((t) => (
              <MenuItem key={t} value={t}>
                {EQUIPMENT_TYPE_LABELS[t]}
              </MenuItem>
            ))}
          </TextField>
        </Stack>
        {query.error && (
          <Alert severity="error" sx={{ mb: 2 }} action={<Button color="inherit" size="small" onClick={() => void query.refetch()}>Réessayer</Button>}>
            {errorMessage(query.error)}
          </Alert>
        )}
        <DataGrid
          rows={query.data?.items ?? []}
          rowCount={query.data?.total ?? 0}
          columns={columns}
          loading={query.isFetching}
          paginationMode="server"
          sortingMode="server"
          filterMode="server"
          paginationModel={paginationModel}
          onPaginationModelChange={(model) => setPager({ key: filterKey, ...model })}
          sortModel={sortModel}
          onSortModelChange={setSortModel}
          autoHeight
          disableRowSelectionOnClick
          onRowClick={({ row }) => void navigate(`/equipments/${row.id}`)}
          pageSizeOptions={[10, 25, 50]}
          localeText={{ noRowsLabel: search || status || type ? 'Aucun équipement ne correspond aux filtres' : 'Aucun équipement' }}
          sx={{ border: 0, '& .MuiDataGrid-row': { cursor: 'pointer' } }}
        />
      </Paper>
      <EquipmentFormDialog
        open={creating}
        onClose={() => setCreating(false)}
        onSaved={(saved) => void navigate(`/equipments/${saved.id}`)}
      />
    </>
  )
}
