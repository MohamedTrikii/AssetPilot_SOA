import { zodResolver } from '@hookform/resolvers/zod'
import Alert from '@mui/material/Alert'
import Autocomplete from '@mui/material/Autocomplete'
import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import MenuItem from '@mui/material/MenuItem'
import Paper from '@mui/material/Paper'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useCallback, useEffect, useRef, useState } from 'react'
import { Controller, useForm } from 'react-hook-form'
import { z } from 'zod'
import { errorMessage } from '../../lib/errors'
import { applyServerErrors, emptyToNull } from '../../lib/forms'
import { todayIso } from '../../lib/format'
import { EQUIPMENT_TYPE_LABELS } from '../../lib/labels'
import { EQUIPMENT_TYPES, type EmployeeResponse, type EquipmentRecommendation, type EquipmentResponse, type EquipmentType, type RecommendedEquipment } from '../../types/api'
import { fullName, useEmployees } from '../employees/api'
import { fetchEquipmentRecommendations, useEquipments } from '../equipments/api'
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
      <AssignDialogContent key={props.open ? 'open' : 'closed'} {...props} mutation={mutation} />
    </Dialog>
  )
}

/** Monté à l'ouverture et démonté à la fermeture par MUI : chaque ouverture repart d'un état neuf. */
function AssignDialogContent({ open, onClose, equipment, employee, mutation }: AssignDialogProps & { mutation: ReturnType<typeof useCreateAssignment> }) {
  const employees = useEmployees()
  // Seuls les équipements disponibles peuvent être affectés (sinon 409 côté serveur)
  const available = useEquipments({ status: 'AVAILABLE' })
  const [formError, setFormError] = useState<string | null>(null)
  const [requestedType, setRequestedType] = useState<EquipmentType | ''>('')
  const [recommendations, setRecommendations] = useState<EquipmentRecommendation[] | null>(null)
  const [recommendationError, setRecommendationError] = useState<string | null>(null)
  const [recommendationsLoading, setRecommendationsLoading] = useState(false)
  const [suggestedEquipment, setSuggestedEquipment] = useState<RecommendedEquipment | null>(null)
  const recommendationController = useRef<AbortController | null>(null)
  const recommendationRequestId = useRef(0)

  const resetRecommendations = useCallback((resetType: boolean) => {
    recommendationRequestId.current += 1
    recommendationController.current?.abort()
    recommendationController.current = null
    setRecommendations(null)
    setRecommendationError(null)
    setRecommendationsLoading(false)
    if (resetType) setRequestedType('')
  }, [])

  useEffect(() => () => {
    recommendationRequestId.current += 1
    recommendationController.current?.abort()
  }, [])

  async function suggestEquipment() {
    if (!requestedType || recommendationsLoading || !open) return

    recommendationController.current?.abort()
    const controller = new AbortController()
    recommendationController.current = controller
    const requestId = ++recommendationRequestId.current
    setRecommendations(null)
    setRecommendationError(null)
    setRecommendationsLoading(true)
    try {
      const response = await fetchEquipmentRecommendations(requestedType, controller.signal)
      if (requestId === recommendationRequestId.current) setRecommendations(response.recommendations)
    } catch (error) {
      if (requestId === recommendationRequestId.current && !controller.signal.aborted) {
        setRecommendationError(errorMessage(error))
      }
    } finally {
      if (requestId === recommendationRequestId.current) {
        recommendationController.current = null
        setRecommendationsLoading(false)
      }
    }
  }

  const defaults = (): FormInput => ({
    equipmentId: equipment?.id ?? null,
    employeeId: employee?.id ?? null,
    assignedAt: todayIso(),
    notes: '',
  })
  const { control, handleSubmit, setError, setValue, clearErrors } = useForm<FormInput, unknown, FormOutput>({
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

  const equipmentOptions: Pick<EquipmentResponse, 'id' | 'assetTag' | 'name'>[] = equipment
    ? [equipment]
    : [
        ...(available.data ?? []),
        ...(suggestedEquipment && !available.data?.some((item) => item.id === suggestedEquipment.id)
          ? [suggestedEquipment]
          : []),
      ]

  const handleClose = () => {
    resetRecommendations(true)
    onClose()
  }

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
            {equipment === undefined && (
              <>
                <TextField
                  select
                  label="Type recherché"
                  value={requestedType}
                  onChange={(event) => {
                    resetRecommendations(false)
                    setRequestedType(event.target.value as EquipmentType | '')
                  }}
                  helperText="Sélectionnez un type pour demander des suggestions."
                >
                  <MenuItem value="">Aucun type sélectionné</MenuItem>
                  {EQUIPMENT_TYPES.map((type) => (
                    <MenuItem key={type} value={type}>{EQUIPMENT_TYPE_LABELS[type]}</MenuItem>
                  ))}
                </TextField>
                <Button
                  type="button"
                  variant="outlined"
                  disabled={!requestedType || recommendationsLoading}
                  loading={recommendationsLoading}
                  onClick={() => void suggestEquipment()}
                >
                  Suggérer un équipement
                </Button>
                {recommendationError && <Alert severity="error">{recommendationError}</Alert>}
                {recommendations && recommendations.length === 0 && (
                  <Alert severity="info">Aucun équipement recommandé pour ce type.</Alert>
                )}
                {recommendations && recommendations.length > 0 && (
                  <Stack spacing={1} aria-label="Suggestions d’équipements">
                    {recommendations.map((recommendation) => (
                      <Paper key={recommendation.equipment.id} variant="outlined" sx={{ p: 1.5 }}>
                        <Stack spacing={0.75}>
                          <Typography variant="subtitle2">
                            Rang {recommendation.rank} — {recommendation.equipment.assetTag} — {recommendation.equipment.name}
                          </Typography>
                          <Typography variant="body2">
                            Date d’achat : {recommendation.equipment.purchaseDate ?? 'Date inconnue'}
                          </Typography>
                          {recommendation.reasons.map((reason, index) => (
                            <Typography key={`${reason.code}-${index}`} variant="body2">
                              {reason.detail}
                            </Typography>
                          ))}
                          <Button
                            type="button"
                            size="small"
                            onClick={() => {
                              setSuggestedEquipment(recommendation.equipment)
                              setValue('equipmentId', recommendation.equipment.id, { shouldValidate: true })
                              clearErrors('equipmentId')
                              setFormError(null)
                            }}
                          >
                            Choisir
                          </Button>
                        </Stack>
                      </Paper>
                    ))}
                  </Stack>
                )}
              </>
            )}
            <Controller
              name="equipmentId"
              control={control}
              render={({ field, fieldState }) => (
                <Autocomplete
                  options={equipmentOptions}
                  loading={available.isPending}
                  disabled={equipment !== undefined}
                  value={equipmentOptions.find((e) => e.id === field.value) ?? null}
                  onChange={(_e, value) => {
                    field.onChange(value?.id ?? null)
                    if (value?.id !== suggestedEquipment?.id) setSuggestedEquipment(null)
                  }}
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
          <Button onClick={handleClose} disabled={mutation.isPending}>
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
