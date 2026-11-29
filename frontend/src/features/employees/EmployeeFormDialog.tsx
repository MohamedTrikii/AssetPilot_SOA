import { zodResolver } from '@hookform/resolvers/zod'
import Alert from '@mui/material/Alert'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import Grid from '@mui/material/Grid'
import TextField from '@mui/material/TextField'
import { useState } from 'react'
import { Controller, useForm, type Path } from 'react-hook-form'
import { isApiError } from '../../lib/api'
import { applyServerErrors } from '../../lib/forms'
import type { EmployeeResponse } from '../../types/api'
import { fullName, useSaveEmployee } from './api'
import { employeeFormFields, employeeFormSchema, toEmployeeBody, type EmployeeFormValues } from './schemas'

interface EmployeeFormDialogProps {
  open: boolean
  onClose: () => void
  employee?: EmployeeResponse
  onSaved?: (saved: EmployeeResponse) => void
}

function toFormValues(employee?: EmployeeResponse): EmployeeFormValues {
  return {
    firstName: employee?.firstName ?? '',
    lastName: employee?.lastName ?? '',
    email: employee?.email ?? '',
    department: employee?.department ?? '',
    jobTitle: employee?.jobTitle ?? '',
  }
}

const FIELDS: { name: Path<EmployeeFormValues>; label: string; required?: boolean; size: number; type?: string }[] = [
  { name: 'firstName', label: 'Prénom', required: true, size: 6 },
  { name: 'lastName', label: 'Nom', required: true, size: 6 },
  { name: 'email', label: 'Email', required: true, size: 12, type: 'email' },
  { name: 'department', label: 'Service', size: 6 },
  { name: 'jobTitle', label: 'Poste', size: 6 },
]

export function EmployeeFormDialog(props: EmployeeFormDialogProps) {
  const mutation = useSaveEmployee()
  return (
    <Dialog open={props.open} onClose={mutation.isPending ? undefined : props.onClose} maxWidth="sm" fullWidth>
      <EmployeeFormDialogContent {...props} mutation={mutation} />
    </Dialog>
  )
}

/** Monté à l'ouverture et démonté à la fermeture par MUI : chaque ouverture repart d'un état neuf. */
function EmployeeFormDialogContent({ onClose, employee, onSaved, mutation }: EmployeeFormDialogProps & { mutation: ReturnType<typeof useSaveEmployee> }) {
  const [formError, setFormError] = useState<string | null>(null)
  const { control, handleSubmit, setError } = useForm<EmployeeFormValues>({
    resolver: zodResolver(employeeFormSchema),
    defaultValues: toFormValues(employee),
  })


  const onSubmit = handleSubmit(async (values) => {
    setFormError(null)
    try {
      const saved = await mutation.mutateAsync({ id: employee?.id, body: toEmployeeBody(values) })
      onSaved?.(saved)
      onClose()
    } catch (error) {
      // 409 de verrouillage optimiste : quelqu'un a modifié l'employé en même temps
      if (isApiError(error) && error.status === 409 && /concurrence/i.test(error.problem.title)) {
        setFormError("Cet employé a été modifié par quelqu'un d'autre. Fermez puis rouvrez le formulaire pour repartir de la version actuelle.")
        return
      }
      setFormError(applyServerErrors(error, setError, employeeFormFields))
    }
  })

  return (
    <>
      <form onSubmit={onSubmit} noValidate>
        <DialogTitle>{employee ? `Modifier ${fullName(employee)}` : 'Nouvel employé'}</DialogTitle>
        <DialogContent dividers>
          {formError && (
            <Alert severity="error" sx={{ mb: 2 }}>
              {formError}
            </Alert>
          )}
          <Grid container spacing={2}>
            {FIELDS.map((f, index) => (
              <Grid key={f.name} size={{ xs: 12, sm: f.size }}>
                <Controller
                  name={f.name}
                  control={control}
                  render={({ field, fieldState }) => (
                    <TextField {...field} label={f.label} required={f.required} type={f.type} autoFocus={index === 0}
                      error={!!fieldState.error} helperText={fieldState.error?.message} />
                  )}
                />
              </Grid>
            ))}
          </Grid>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={mutation.isPending}>
            Annuler
          </Button>
          <Button type="submit" variant="contained" loading={mutation.isPending}>
            {employee ? 'Enregistrer' : 'Créer'}
          </Button>
        </DialogActions>
      </form>
    </>
  )
}
