import type { FieldValues, Path, UseFormSetError } from 'react-hook-form'
import { isApiError } from './api'
import { errorMessage } from './errors'

/**
 * Reporte une erreur serveur sur le formulaire : chaque erreur de validation (400) sur son champ,
 * sinon un message global. Renvoie le message global à afficher, ou null si tout est sur les champs.
 */
export function applyServerErrors<T extends FieldValues>(
  error: unknown,
  setError: UseFormSetError<T>,
  knownFields: readonly Path<T>[],
): string | null {
  if (isApiError(error) && error.status === 400) {
    const unknown: string[] = []
    for (const [field, message] of Object.entries(error.fieldErrors)) {
      if ((knownFields as readonly string[]).includes(field)) {
        setError(field as Path<T>, { type: 'server', message })
      } else {
        unknown.push(`${field} : ${message}`)
      }
    }
    if (Object.keys(error.fieldErrors).length > 0) return unknown.length ? unknown.join(' · ') : null
  }
  return errorMessage(error)
}

/** Chaîne vide d'un champ facultatif → null attendu par l'API */
export function emptyToNull(value: string | null | undefined): string | null {
  const trimmed = value?.trim() ?? ''
  return trimmed === '' ? null : trimmed
}
