const dateFormatter = new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium' })
const dateTimeFormatter = new Intl.DateTimeFormat('fr-FR', { dateStyle: 'medium', timeStyle: 'short' })

/** Date ISO (YYYY-MM-DD) → « 12 nov. 2026 ». Une date seule est lue en heure locale. */
export function formatDate(value: string | null | undefined): string {
  if (!value) return '—'
  const date = /^\d{4}-\d{2}-\d{2}$/.test(value) ? new Date(`${value}T00:00:00`) : new Date(value)
  return Number.isNaN(date.getTime()) ? value : dateFormatter.format(date)
}

/** Date-heure ISO → « 12 nov. 2026, 09:30 » */
export function formatDateTime(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  return Number.isNaN(date.getTime()) ? value : dateTimeFormatter.format(date)
}

/** Aujourd'hui au format YYYY-MM-DD (heure locale), pour les champs type="date" */
export function todayIso(): string {
  const now = new Date()
  const offset = now.getTimezoneOffset() * 60_000
  return new Date(now.getTime() - offset).toISOString().slice(0, 10)
}

/** Valeur d'un champ datetime-local (heure locale) → ISO 8601 UTC attendu par l'API */
export function localDateTimeToIso(value: string): string {
  return new Date(value).toISOString()
}

/** Demain à 9 h, au format datetime-local, comme valeur par défaut de planification */
export function tomorrowMorningLocal(): string {
  const date = new Date()
  date.setDate(date.getDate() + 1)
  date.setHours(9, 0, 0, 0)
  const offset = date.getTimezoneOffset() * 60_000
  return new Date(date.getTime() - offset).toISOString().slice(0, 16)
}
