import { isApiError } from './api'

/** Message lisible pour l'utilisateur, à partir de n'importe quelle erreur d'appel. */
export function errorMessage(error: unknown): string {
  if (!isApiError(error)) {
    return error instanceof Error ? error.message : 'Erreur inattendue'
  }
  const { status, problem } = error
  if (error.isNetworkError) return problem.detail ?? 'Gateway injoignable'
  if (error.isCircuitOpen) {
    return `${serviceLabel(problem.service)} temporairement indisponible : réessayez dans quelques secondes.`
  }
  switch (status) {
    case 404:
      return problem.detail ?? 'Ressource introuvable'
    case 409:
    case 412:
    case 428:
      return problem.detail ?? problem.title
    case 502:
    case 503:
      return `${serviceLabel(problem.service)} indisponible${problem.detail ? ` : ${problem.detail}` : ''}`
    case 504:
      return `${serviceLabel(problem.service)} n'a pas répondu à temps`
    default:
      return problem.detail ?? problem.title
  }
}

function serviceLabel(service: string | undefined): string {
  if (!service) return 'Le service'
  if (/warranty/i.test(service)) return 'Le service de garantie'
  if (/maintenance/i.test(service)) return 'Le service de maintenance'
  return `Le service ${service}`
}
