import { z } from 'zod'
import { emptyToNull } from '../../lib/forms'
import type { EmployeeRequest } from '../../types/api'

/** Mêmes contraintes que la validation de l'Asset Service (EmployeeRequest) */
export const employeeFormSchema = z.object({
  firstName: z.string().trim().min(1, 'Le prénom est obligatoire').max(60, '60 caractères maximum'),
  lastName: z.string().trim().min(1, 'Le nom est obligatoire').max(60, '60 caractères maximum'),
  email: z.string().trim().min(1, "L'email est obligatoire").max(120, '120 caractères maximum').pipe(z.email('Email invalide')),
  department: z.string().trim().max(80, '80 caractères maximum'),
  jobTitle: z.string().trim().max(80, '80 caractères maximum'),
})

export type EmployeeFormValues = z.infer<typeof employeeFormSchema>

export const employeeFormFields = ['firstName', 'lastName', 'email', 'department', 'jobTitle'] as const

export function toEmployeeBody(values: EmployeeFormValues): EmployeeRequest {
  return {
    firstName: values.firstName.trim(),
    lastName: values.lastName.trim(),
    email: values.email.trim(),
    department: emptyToNull(values.department),
    jobTitle: emptyToNull(values.jobTitle),
  }
}
