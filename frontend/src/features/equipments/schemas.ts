import { z } from 'zod'
import { emptyToNull } from '../../lib/forms'
import { EQUIPMENT_TYPES, MANUAL_EQUIPMENT_STATUSES, type EquipmentRequest } from '../../types/api'

/** Mêmes contraintes que la validation de l'Asset Service (EquipmentRequest) */
export const equipmentFormSchema = z.object({
  assetTag: z
    .string()
    .trim()
    .min(1, "L'étiquette d'inventaire est obligatoire")
    .max(64, '64 caractères maximum')
    .regex(/^[A-Za-z0-9_-]+$/, 'Caractères autorisés : lettres, chiffres, - et _'),
  name: z.string().trim().min(1, 'Le nom est obligatoire').max(120, '120 caractères maximum'),
  type: z.enum(EQUIPMENT_TYPES, { error: 'Choisissez un type' }),
  serialNumber: z.string().trim().min(1, 'Le numéro de série est obligatoire').max(80, '80 caractères maximum'),
  brand: z.string().trim().max(60, '60 caractères maximum'),
  model: z.string().trim().max(60, '60 caractères maximum'),
  purchaseDate: z
    .string()
    .refine((value) => value === '' || !Number.isNaN(Date.parse(value)), 'Date invalide')
    .refine((value) => value === '' || new Date(value) <= new Date(), "La date d'achat ne peut pas être dans le futur"),
  status: z.enum(MANUAL_EQUIPMENT_STATUSES),
})

export type EquipmentFormValues = z.infer<typeof equipmentFormSchema>

export const equipmentFormFields = [
  'assetTag', 'name', 'type', 'serialNumber', 'brand', 'model', 'purchaseDate', 'status',
] as const satisfies readonly (keyof EquipmentFormValues)[]

export function toEquipmentBody(values: EquipmentFormValues, includeStatus: boolean): EquipmentRequest {
  return {
    assetTag: values.assetTag.trim(),
    name: values.name.trim(),
    type: values.type,
    serialNumber: values.serialNumber.trim(),
    brand: emptyToNull(values.brand),
    model: emptyToNull(values.model),
    purchaseDate: emptyToNull(values.purchaseDate),
    status: includeStatus ? values.status : null,
  }
}
