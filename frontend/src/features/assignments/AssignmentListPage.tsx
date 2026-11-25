import AddIcon from '@mui/icons-material/Add'
import Autocomplete from '@mui/material/Autocomplete'
import Button from '@mui/material/Button'
import MenuItem from '@mui/material/MenuItem'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { useState } from 'react'
import { useSearchParams } from 'react-router'
import { PageHeader } from '../../components/PageHeader'
import { ASSIGNMENT_STATUS } from '../../lib/labels'
import type { AssignmentResponse, AssignmentStatus } from '../../types/api'
import { fullName, useEmployees } from '../employees/api'
import { useEquipments } from '../equipments/api'
import { AssignDialog } from './AssignDialog'
import { useAssignments } from './api'
import { AssignmentTable } from './AssignmentTable'
import { ReturnDialog } from './ReturnDialog'

function toId(value: string | null): number | undefined {
  const id = Number(value)
  return value && Number.isFinite(id) ? id : undefined
}

export default function AssignmentListPage() {
  const [params, setParams] = useSearchParams()
  const employeeId = toId(params.get('employeeId'))
  const equipmentId = toId(params.get('equipmentId'))
  const status = (['ACTIVE', 'RETURNED'] as const).find((s) => s === params.get('status')) ?? ''

  const assignments = useAssignments({ employeeId, equipmentId, status })
  const employees = useEmployees()
  const equipments = useEquipments()
  const [creating, setCreating] = useState(false)
  const [returning, setReturning] = useState<AssignmentResponse | null>(null)

  const setFilter = (key: string, value: string | number | undefined) => {
    const next = new URLSearchParams(params)
    if (value === undefined || value === '') next.delete(key)
    else next.set(key, String(value))
    setParams(next, { replace: true })
  }

  return (
    <>
      <PageHeader
        title="Affectations"
        subtitle="Historique des équipements confiés aux employés"
        actions={
          <Button variant="contained" startIcon={<AddIcon />} onClick={() => setCreating(true)}>
            Nouvelle affectation
          </Button>
        }
      />
      <Paper sx={{ p: 2 }}>
        <Stack direction={{ xs: 'column', md: 'row' }} spacing={2} sx={{ mb: 2 }}>
          <Autocomplete
            sx={{ flex: 1 }}
            options={employees.data ?? []}
            value={employees.data?.find((e) => e.id === employeeId) ?? null}
            onChange={(_e, value) => setFilter('employeeId', value?.id)}
            getOptionLabel={fullName}
            isOptionEqualToValue={(a, b) => a.id === b.id}
            renderInput={(p) => <TextField {...p} label="Employé" />}
          />
          <Autocomplete
            sx={{ flex: 1 }}
            options={equipments.data ?? []}
            value={equipments.data?.find((e) => e.id === equipmentId) ?? null}
            onChange={(_e, value) => setFilter('equipmentId', value?.id)}
            getOptionLabel={(e) => `${e.assetTag} — ${e.name}`}
            isOptionEqualToValue={(a, b) => a.id === b.id}
            renderInput={(p) => <TextField {...p} label="Équipement" />}
          />
          <TextField select label="Statut" value={status} onChange={(e) => setFilter('status', e.target.value)} sx={{ flex: 0.6 }}>
            <MenuItem value="">Tous</MenuItem>
            {(['ACTIVE', 'RETURNED'] as AssignmentStatus[]).map((s) => (
              <MenuItem key={s} value={s}>
                {ASSIGNMENT_STATUS[s].label}
              </MenuItem>
            ))}
          </TextField>
        </Stack>
        <AssignmentTable query={assignments} onReturn={setReturning} />
      </Paper>
      <AssignDialog open={creating} onClose={() => setCreating(false)} />
      <ReturnDialog assignment={returning} onClose={() => setReturning(null)} />
    </>
  )
}
