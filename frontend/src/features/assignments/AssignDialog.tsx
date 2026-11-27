import { zodResolver } from '@hookform/resolvers/zod'
import Alert from '@mui/material/Alert'
import Autocomplete from '@mui/material/Autocomplete'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import { useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { z } from 'zod'
import { applyServerErrors, emptyToNull } from '../../lib/forms'
import { todayIso } from '../../lib/format'
import type { EmployeeResponse, EquipmentResponse } from '../../types/api'
import { fullName, useEmployees } from '../employees/api'
import { useEquipments } from '../equipments/api'
import { useCreateAssignment } from './api'

/** Choix obligatoire : null pendant la saisie, un identifiant une fois validé */
const requiredId = (message: string) =>
  z.number().nullable().refine((v) => v !== null, message).transform((v) => v as number)

const schema = z.object({
  equipmentId: requiredId('Choisissez un équipement'),
  employeeId: requiredId('Choisissez un employé'),
  assignedAt: z.string().refine((v) => v === '' || v <= todayIso(), 'La date ne peut pas être dans le futur'),
  notes: z.string().max(500, '500 caractères maximum'),
})
type FormInput = z.input<typeof schema>
type FormOutput = z.output<typeof schema>

interface AssignDialogProps {
  open: boolean
  onClose: () => void
  /** Équipement imposé (depuis sa fiche) */
  equipment?: EquipmentResponse
  /** Employé imposé (depuis sa fiche) */
  employee?: EmployeeResponse
}

/** Affecter un équipement disponible à un employé. */
export function AssignDialog(props: AssignDialogProps) {
  const mutation = useCreateAssignment()
  return (
    <Dialog open={props.open} onClose={mutation.isPending ? undefined : props.onClose} maxWidth="sm" fullWidth>
      <AssignDialogContent {...props} mutation={mutation} />
    </Dialog>
  )
}

/** Monté à l'ouverture et démonté à la fermeture par MUI : chaque ouverture repart d'un état neuf. */
function AssignDialogContent({ onClose, equipment, employee, mutation }: AssignDialogProps & { mutation: ReturnType<typeof useCreateAssignment> }) {
  const employees = useEmployees()
  // Seuls les équipements disponibles peuvent être affectés (sinon 409 côté serveur)
  const available = useEquipments({ status: 'AVAILABLE' })
  const [formError, setFormError] = useState<string | null>(null)

  const defaults = (): FormInput => ({
    equipmentId: equipment?.id ?? null,
    employeeId: employee?.id ?? null,
    assignedAt: todayIso(),
    notes: '',
  })
  const { control, handleSubmit, setError } = useForm<FormInput, unknown, FormOutput>({
    resolver: zodResolver(schema),
    defaultValues: defaults(),
  })


  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      await mutation.mutateAsync({
        equipmentId: values.equipmentId,
        employeeId: values.employeeId,
        assignedAt: emptyToNull(values.assignedAt),
        notes: emptyToNull(values.notes),
      })
      onClose()
    } catch (error) {
      setFormError(applyServerErrors(error, setError, ['equipmentId', 'employeeId', 'assignedAt', 'notes']))
    }
  })

  const equipmentOptions = equipment ? [equipment] : (available.data ?? [])

  return (
    <>
      <form onSubmit={onSubmit} noValidate>
        <DialogTitle>Affecter un équipement</DialogTitle>
        <DialogContent dividers>
          {formError && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {formError}
            </Alert>
          )}
          <Stack spacing={2}>
            <Controller
              name="equipmentId"
              control={control}
              render={({ field, fieldState }) => (
                <Autocomplete
                  options={equipmentOptions}
                  loading={available.isPending}
                  disabled={equipment !== undefined}
                  value={equipmentOptions.find((e) => e.id === field.value) ?? null}
                  onChange={(_e, value) => field.onChange(value?.id ?? null)}
                  getOptionLabel={(e) => `${e.assetTag} — ${e.name}`}
                  isOptionEqualToValue={(a, b) => a.id === b.id}
                  noOptionsText="Aucun équipement disponible"
                  renderInput={(params) => (
                    <TextField {...params} label="Équipement disponible" required error={!!fieldState.error}
                      helperText={fieldState.error?.message} />
                  )}
                />
              )}
            />
            <Controller
              name="employeeId"
              control={control}
              render={({ field, fieldState }) => (
                <Autocomplete
                  options={employee ? [employee] : (employees.data ?? [])}
                  loading={employees.isPending}
                  disabled={employee !== undefined}
                  value={(employee ? [employee] : (employees.data ?? [])).find((e) => e.id === field.value) ?? null}
                  onChange={(_e, value) => field.onChange(value?.id ?? null)}
                  getOptionLabel={(e) => `${fullName(e)} (${e.email})`}
                  isOptionEqualToValue={(a, b) => a.id === b.id}
                  noOptionsText="Aucun employé"
                  renderInput={(params) => (
                    <TextField {...params} label="Employé" required error={!!fieldState.error} helperText={fieldState.error?.message} />
                  )}
                />
              )}
            />
            <Controller
              name="assignedAt"
              control={control}
              render={({ field, fieldState }) => (
                <TextField {...field} type="date" label="Date d'affectation"
                  slotProps={{ inputLabel: { shrink: true }, htmlInput: { max: todayIso() } }}
                  error={!!fieldState.error} helperText={fieldState.error?.message} />
              )}
            />
            <Controller
              name="notes"
              control={control}
              render={({ field, fieldState }) => (
                <TextField {...field} label="Notes" multiline minRows={2} error={!!fieldState.error} helperText={fieldState.error?.message} />
              )}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={mutation.isPending}>
            Annuler
          </Button>
          <Button type="submit" variant="contained" loading={mutation.isPending}>
            Affecter
          </Button>
        </DialogActions>
      </form>
    </>
  )
}
