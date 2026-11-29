import type {
  AssignmentStatus,
  CoverageType,
  EquipmentStatus,
  EquipmentType,
  InterventionStatus,
  MaintenanceRequestStatus,
  WarrantyStatus,
} from '../types/api'

/** Couleurs MUI des puces de statut : définies une seule fois pour toute l'application. */
export type StatusColor = 'default' | 'primary' | 'secondary' | 'success' | 'warning' | 'error' | 'info'

interface StatusStyle {
  label: string
  color: StatusColor
}

export const EQUIPMENT_TYPE_LABELS: Record<EquipmentType, string> = {
  LAPTOP: 'Ordinateur portable',
  DESKTOP: 'Ordinateur fixe',
  MONITOR: 'Écran',
  PRINTER: 'Imprimante',
  SERVER: 'Serveur physique',
  PHONE: 'Téléphone',
  TABLET: 'Tablette',
  NETWORK: 'Materiel réseau',
  OTHER: 'Autre',
}

export const EQUIPMENT_STATUS: Record<EquipmentStatus, StatusStyle> = {
  AVAILABLE: { label: 'Disponible', color: 'success' },
  ASSIGNED: { label: 'Affecté', color: 'info' },
  IN_MAINTENANCE: { label: 'En maintenance', color: 'warning' },
  RETIRED: { label: 'Hors service', color: 'default' },
}

export const ASSIGNMENT_STATUS: Record<AssignmentStatus, StatusStyle> = {
  ACTIVE: { label: 'Active', color: 'info' },
  RETURNED: { label: 'Restituée', color: 'default' },
}

export const WARRANTY_STATUS: Record<WarrantyStatus, StatusStyle> = {
  ACTIVE: { label: 'Active', color: 'success' },
  EXPIRED: { label: 'Expirée', color: 'error' },
  VOIDED: { label: 'Annulée', color: 'error' },
  PENDING: { label: 'En attente', color: 'warning' },
  NOT_FOUND: { label: 'Aucun contrat', color: 'default' },
  UNKNOWN: { label: 'Non vérifiée', color: 'warning' },
}

export const COVERAGE_TYPE_LABELS: Record<CoverageType, string> = {
  STANDARD: 'Standard',
  PREMIUM: 'Premium',
  EXTENDED: 'Étendue',
  PARTS_ONLY: 'Pièces uniquement',
  LABOR_ONLY: "Main-d'œuvre uniquement",
}

export const MAINTENANCE_REQUEST_STATUS: Record<MaintenanceRequestStatus, StatusStyle> = {
  UNSPECIFIED: { label: 'Indéterminé', color: 'default' },
  OPEN: { label: 'Ouverte', color: 'warning' },
  SCHEDULED: { label: 'Planifiée', color: 'info' },
  RESOLVED: { label: 'Résolue', color: 'success' },
  CANCELLED: { label: 'Annulée', color: 'default' },
}

export const INTERVENTION_STATUS: Record<InterventionStatus, StatusStyle> = {
  SCHEDULED: { label: 'Planifiée', color: 'info' },
  IN_PROGRESS: { label: 'En cours', color: 'warning' },
  COMPLETED: { label: 'Terminée', color: 'success' },
  CANCELLED: { label: 'Annulée', color: 'default' },
}

/** Transitions autorisées par le Maintenance Service (une autre répond 409 FAILED_PRECONDITION) */
export const INTERVENTION_TRANSITIONS: Record<InterventionStatus, InterventionStatus[]> = {
  SCHEDULED: ['IN_PROGRESS', 'CANCELLED'],
  IN_PROGRESS: ['COMPLETED', 'CANCELLED'],
  COMPLETED: [],
  CANCELLED: [],
}

export const INTERVENTION_ACTION_LABELS: Record<InterventionStatus, string> = {
  SCHEDULED: 'Replanifier',
  IN_PROGRESS: 'Démarrer',
  COMPLETED: 'Terminer',
  CANCELLED: 'Annuler',
}

export function isFinalInterventionStatus(status: InterventionStatus): boolean {
  return INTERVENTION_TRANSITIONS[status].length === 0
}
