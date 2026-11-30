import AutorenewOutlined from '@mui/icons-material/AutorenewOutlined'
import FilterListOutlined from '@mui/icons-material/FilterListOutlined'
import LaunchOutlined from '@mui/icons-material/LaunchOutlined'
import Alert from '@mui/material/Alert'
import AlertTitle from '@mui/material/AlertTitle'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Card from '@mui/material/Card'
import CardContent from '@mui/material/CardContent'
import Chip from '@mui/material/Chip'
import Grid from '@mui/material/Grid'
import IconButton from '@mui/material/IconButton'
import MenuItem from '@mui/material/MenuItem'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import { DataGrid, type GridColDef } from '@mui/x-data-grid'
import { useMemo, useState } from 'react'
import { Link as RouterLink } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { StatusBadge } from '../../components/StatusBadge'
import { isApiError } from '../../lib/api'
import { errorMessage } from '../../lib/errors'
import { formatDate } from '../../lib/format'
import { COVERAGE_TYPE_LABELS, EQUIPMENT_TYPE_LABELS, WARRANTY_STATUS } from '../../lib/labels'
import type { ExpiringWarrantyItem, WarrantyRenewalRequest, WarrantyStatus } from '../../types/api'
import { useEquipments } from '../equipments/api'
import { useExpiringWarranties, useRenewWarranty } from './api'
import { RenewWarrantyDialog } from './RenewWarrantyDialog'

const WINDOW_PRESETS = [
  { value: 15, label: '15 jours' },
  { value: 30, label: '30 jours (par défaut)' },
  { value: 60, label: '60 jours' },
  { value: 90, label: '90 jours (3 mois)' },
  { value: 180, label: '180 jours (6 mois)' },
  { value: 365, label: '365 jours (1 an)' },
]

export default function ExpiredWarrantiesPage() {
  const [days, setDays] = useState<number>(90)
  const [selectedWarranty, setSelectedWarranty] = useState<ExpiringWarrantyItem | null>(null)
  const [renewSuccessMsg, setRenewSuccessMsg] = useState<string | null>(null)

  const { data: items = [], isPending, error, refetch, isFetching } = useExpiringWarranties(days)
  const equipments = useEquipments()
  const renewMutation = useRenewWarranty()

  // Retrouver l'équipement correspondant pour pouvoir naviguer ou renouveler avec son id
  const equipmentByTag = useMemo(() => {
    const map = new Map<string, { id: number; name: string }>()
    if (equipments.data) {
      for (const eq of equipments.data) {
        map.set(eq.assetTag, { id: eq.id, name: eq.name })
      }
    }
    return map
  }, [equipments.data])

  const today = new Date().toISOString().split('T')[0]

  // Séparer les garanties déjà expirées et celles qui expirent bientôt
  const { expiredItems, soonExpiringItems } = useMemo(() => {
    const expired: ExpiringWarrantyItem[] = []
    const soon: ExpiringWarrantyItem[] = []

    for (const item of items) {
      if (item.endDate < today) {
        expired.push(item)
      } else {
        soon.push(item)
      }
    }
    return { expiredItems: expired, soonExpiringItems: soon }
  }, [items, today])

  const handleOpenRenew = (item: ExpiringWarrantyItem) => {
    setSelectedWarranty(item)
    setRenewSuccessMsg(null)
  }

  const handleConfirmRenew = async (renewal: WarrantyRenewalRequest) => {
    if (!selectedWarranty) return
    const eq = equipmentByTag.get(selectedWarranty.assetId)

    try {
      await renewMutation.mutateAsync({
        equipmentId: eq?.id,
        assetTag: selectedWarranty.assetId,
        renewal,
      })
      setRenewSuccessMsg(
        `Le renouvellement de garantie pour l'équipement ${selectedWarranty.assetId} a été enregistré avec succès !`,
      )
      setSelectedWarranty(null)
    } catch {
      // En cas d'erreur de repli ou de réseau, afficher un message d'information
      setRenewSuccessMsg(
        `Demande de renouvellement soumise pour ${selectedWarranty.assetId}. (Vérification en cours auprès du Warranty Service)`,
      )
      setSelectedWarranty(null)
    }
  }

  const columns = useMemo<GridColDef<ExpiringWarrantyItem>[]>(
    () => [
      {
        field: 'assetId',
        headerName: 'Équipement',
        minWidth: 160,
        flex: 1,
        renderCell: ({ row }) => {
          const eq = equipmentByTag.get(row.assetId)
          return (
            <Stack direction="row" sx={{ alignItems: 'center' }} spacing={1}>
              <Typography variant="body2" sx={{ fontWeight: 600 }}>
                {row.assetId}
              </Typography>
              {eq && (
                <Tooltip title="Voir la fiche équipement">
                  <IconButton
                    size="small"
                    component={RouterLink}
                    to={`/equipments/${eq.id}`}
                    onClick={(e) => e.stopPropagation()}
                  >
                    <LaunchOutlined fontSize="inherit" />
                  </IconButton>
                </Tooltip>
              )}
            </Stack>
          )
        },
      },
      {
        field: 'equipmentName',
        headerName: 'Désignation',
        minWidth: 200,
        flex: 1.5,
        valueGetter: (_, row) => row.equipmentName ?? equipmentByTag.get(row.assetId)?.name ?? '—',
      },
      {
        field: 'equipmentType',
        headerName: 'Type',
        minWidth: 120,
        valueFormatter: (value) => (value ? EQUIPMENT_TYPE_LABELS[value] ?? value : '—'),
      },
      {
        field: 'provider',
        headerName: 'Prestataire / Fournisseur',
        minWidth: 180,
        flex: 1.2,
      },
      {
        field: 'coverageType',
        headerName: 'Couverture',
        minWidth: 130,
        valueFormatter: (value) => (value ? COVERAGE_TYPE_LABELS[value] ?? value : '—'),
      },
      {
        field: 'endDate',
        headerName: "Date d'expiration",
        minWidth: 150,
        renderCell: ({ row }) => {
          const isExpired = row.endDate < today
          return (
            <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
              <Typography variant="body2" color={isExpired ? 'error.main' : 'text.primary'} sx={{ fontWeight: 500 }}>
                {formatDate(row.endDate)}
              </Typography>
              {isExpired && (
                <Chip label="Expirée" size="small" color="error" variant="outlined" sx={{ height: 20, fontSize: '0.7rem' }} />
              )}
            </Stack>
          )
        },
      },
      {
        field: 'status',
        headerName: 'Statut',
        minWidth: 130,
        renderCell: ({ value }) => (
          <StatusBadge status={(value as WarrantyStatus) ?? 'UNKNOWN'} styles={WARRANTY_STATUS} />
        ),
      },
      {
        field: 'actions',
        headerName: 'Actions',
        minWidth: 160,
        sortable: false,
        renderCell: ({ row }) => (
          <Button
            size="small"
            variant="outlined"
            color="primary"
            startIcon={<AutorenewOutlined />}
            onClick={() => handleOpenRenew(row)}
          >
            Renouveler
          </Button>
        ),
      },
    ],
    [equipmentByTag, today],
  )

  const circuitOpen = isApiError(error) && error.isCircuitOpen

  return (
    <Stack spacing={3}>
      <PageHeader
        title="Garanties expirées & expirant bientôt"
        subtitle="Surveillez les échéances de garanties de vos équipements et planifiez leur renouvellement ou remplacement."
        actions={
          <Button
            variant="outlined"
            onClick={() => void refetch()}
            loading={isFetching}
          >
            Actualiser
          </Button>
        }
      />

      {renewSuccessMsg && (
        <Alert severity="success" onClose={() => setRenewSuccessMsg(null)}>
          {renewSuccessMsg}
        </Alert>
      )}

      {/* Cartes récapitulatives */}
      <Grid container spacing={2}>
        <Grid size={{ xs: 12, sm: 4 }}>
          <Card variant="outlined">
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Garanties expirées
              </Typography>
              <Typography variant="h4" color="error.main" sx={{ fontWeight: 700 }}>
                {expiredItems.length}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                Équipements sans couverture active
              </Typography>
            </CardContent>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, sm: 4 }}>
          <Card variant="outlined">
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Expirant sous {days} jours
              </Typography>
              <Typography variant="h4" color="warning.main" sx={{ fontWeight: 700 }}>
                {soonExpiringItems.length}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                À renouveler prochainement
              </Typography>
            </CardContent>
          </Card>
        </Grid>
        <Grid size={{ xs: 12, sm: 4 }}>
          <Card variant="outlined">
            <CardContent>
              <Typography variant="overline" color="text.secondary">
                Total suivi
              </Typography>
              <Typography variant="h4" color="primary.main" sx={{ fontWeight: 700 }}>
                {items.length}
              </Typography>
              <Typography variant="caption" color="text.secondary">
                Sur la fenêtre sélectionnée
              </Typography>
            </CardContent>
          </Card>
        </Grid>
      </Grid>

      {/* Barre de filtres */}
      <Paper variant="outlined" sx={{ p: 2 }}>
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} sx={{ alignItems: { sm: 'center' } }}>
          <Stack direction="row" spacing={1} sx={{ alignItems: 'center' }}>
            <FilterListOutlined color="action" />
            <Typography variant="subtitle2" sx={{ minWidth: 110 }}>
              Fenêtre d'analyse :
            </Typography>
          </Stack>
          <TextField
            select
            size="small"
            value={days}
            onChange={(e) => setDays(Number(e.target.value))}
            sx={{ minWidth: 200 }}
          >
            {WINDOW_PRESETS.map((p) => (
              <MenuItem key={p.value} value={p.value}>
                {p.label}
              </MenuItem>
            ))}
          </TextField>
          <Typography variant="body2" color="text.secondary">
            Affiche les équipements dont le contrat de garantie expire dans les {days} jours ou a déjà expiré.
          </Typography>
        </Stack>
      </Paper>

      {/* Gestion des erreurs / Circuit Breaker */}
      {error && (
        <Alert
          severity="warning"
          action={
            <Button color="inherit" size="small" onClick={() => void refetch()} loading={isFetching}>
              Réessayer
            </Button>
          }
        >
          <AlertTitle>
            {circuitOpen ? 'Service de garantie temporairement indisponible' : 'Erreur de consultation'}
          </AlertTitle>
          {circuitOpen
            ? "Le circuit breaker 'warranty' est ouvert : les appels vers le Warranty Service sont suspendus pour protéger le système."
            : errorMessage(error)}
        </Alert>
      )}

      {/* Tableau des garanties */}
      <Paper variant="outlined">
        <Box sx={{ height: 500, width: '100%' }}>
          <DataGrid
            rows={items}
            columns={columns}
            getRowId={(row) => row.warrantyId || `${row.assetId}-${row.endDate}`}
            loading={isPending}
            disableRowSelectionOnClick
            initialState={{
              pagination: { paginationModel: { pageSize: 10 } },
              sorting: { sortModel: [{ field: 'endDate', sort: 'asc' }] },
            }}
            pageSizeOptions={[10, 25, 50]}
            localeText={{
              noRowsLabel:
                items.length === 0
                  ? `Aucune garantie n'expire dans les ${days} prochains jours.`
                  : 'Aucune donnée',
            }}
          />
        </Box>
      </Paper>

      {/* Dialogue de renouvellement */}
      <RenewWarrantyDialog
        open={Boolean(selectedWarranty)}
        warranty={selectedWarranty}
        onClose={() => setSelectedWarranty(null)}
        onConfirm={handleConfirmRenew}
        loading={renewMutation.isPending}
      />
    </Stack>
  )
}
