// Contrat de l'API AssetPilot (Gateway, /api/v1), aligné sur docs/openapi/openapi.yaml

export const EQUIPMENT_TYPES = [
  'LAPTOP', 'DESKTOP', 'MONITOR', 'PRINTER', 'SERVER', 'PHONE', 'TABLET', 'NETWORK', 'OTHER',
] as const
export type EquipmentType = (typeof EQUIPMENT_TYPES)[number]

export const EQUIPMENT_STATUSES = ['AVAILABLE', 'ASSIGNED', 'IN_MAINTENANCE', 'RETIRED'] as const
export type EquipmentStatus = (typeof EQUIPMENT_STATUSES)[number]
/** Seuls ces statuts se positionnent à la main ; les autres sont posés par le serveur. */
export const MANUAL_EQUIPMENT_STATUSES = ['AVAILABLE', 'RETIRED'] as const
export type ManualEquipmentStatus = (typeof MANUAL_EQUIPMENT_STATUSES)[number]

export type AssignmentStatus = 'ACTIVE' | 'RETURNED'

export type WarrantyStatus = 'ACTIVE' | 'EXPIRED' | 'VOIDED' | 'PENDING' | 'NOT_FOUND' | 'UNKNOWN'
export type CoverageType = 'STANDARD' | 'PREMIUM' | 'EXTENDED' | 'PARTS_ONLY' | 'LABOR_ONLY'

export type MaintenanceRequestStatus = 'UNSPECIFIED' | 'OPEN' | 'SCHEDULED' | 'RESOLVED' | 'CANCELLED'

export const INTERVENTION_STATUSES = ['SCHEDULED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED'] as const
export type InterventionStatus = (typeof INTERVENTION_STATUSES)[number]

// ------------------------------------------------------------------ équipements

export interface EquipmentRequest {
  assetTag: string
  name: string
  type: EquipmentType
  serialNumber: string
  brand?: string | null
  model?: string | null
  /** Date ISO YYYY-MM-DD */
  purchaseDate?: string | null
  status?: ManualEquipmentStatus | null
}

export interface EquipmentResponse {
  id: number
  assetTag: string
  name: string
  type: EquipmentType
  brand: string | null
  model: string | null
  serialNumber: string
  purchaseDate: string | null
  status: EquipmentStatus
}

export type EquipmentRecommendationReasonCode =
  | 'TYPE_MATCH'
  | 'AVAILABLE'
  | 'PURCHASE_DATE_KNOWN'
  | 'PURCHASE_DATE_UNKNOWN'

export interface EquipmentRecommendationReason {
  code: EquipmentRecommendationReasonCode
  detail: string
}

export interface RecommendedEquipment {
  id: number
  assetTag: string
  name: string
  type: EquipmentType
  brand: string | null
  model: string | null
  purchaseDate: string | null
  status: EquipmentStatus
}

export interface EquipmentRecommendation {
  rank: number
  equipment: RecommendedEquipment
  reasons: EquipmentRecommendationReason[]
}

export interface EquipmentRecommendationsResponse {
  requestedType: EquipmentType
  limit: number
  recommendations: EquipmentRecommendation[]
}

/** Un équipement et l'ETag de la version lue : nécessaire pour PUT / DELETE (If-Match). */
export interface Versioned<T> {
  data: T
  etag: string
}

// ------------------------------------------------------------------ employés

export interface EmployeeRequest {
  firstName: string
  lastName: string
  email: string
  department?: string | null
  jobTitle?: string | null
}

export interface EmployeeResponse {
  id: number
  firstName: string
  lastName: string
  email: string
  department: string | null
  jobTitle: string | null
}

// ------------------------------------------------------------------ affectations

export interface AssignmentRequest {
  equipmentId: number
  employeeId: number
  assignedAt?: string | null
  notes?: string | null
}

export interface ReturnAssignmentRequest {
  returnedAt?: string | null
  notes?: string | null
}

export interface AssignmentResponse {
  id: number
  equipmentId: number
  assetTag: string
  employeeId: number
  employeeName: string
  assignedAt: string
  returnedAt: string | null
  status: AssignmentStatus
  notes: string | null
}

// ------------------------------------------------------------------ garantie (SOAP côté serveur)

export interface WarrantyCoverage {
  assetTag: string
  covered: boolean
  status: WarrantyStatus
  expiryDate: string | null
  coverageType: CoverageType | null
  message: string | null
  /** false : réponse de repli, le Warranty Service n'a pas pu être interrogé */
  verified: boolean
}

export interface WarrantyDetails {
  id: string
  assetTag: string
  contractNumber: string
  provider: string
  startDate: string
  endDate: string
  status: Exclude<WarrantyStatus, 'NOT_FOUND' | 'UNKNOWN'>
  coverageType: CoverageType
  slaLevel: string | null
  terms: string | null
  supportContact: string | null
}

/** Garantie expirant ou expirée (US-121 / US-053). */
export interface ExpiringWarrantyItem {
  assetId: string
  warrantyId: string
  contractNumber: string
  provider: string
  endDate: string
  status: Exclude<WarrantyStatus, 'NOT_FOUND' | 'UNKNOWN'>
  coverageType: CoverageType
  slaLevel: string | null
  equipmentName: string | null
  equipmentType: EquipmentType | null
}

/** Données pour le renouvellement / enregistrement d'une garantie. */
export interface WarrantyRenewalRequest {
  contractNumber: string
  provider: string
  startDate: string
  endDate: string
  coverageType: CoverageType
  slaLevel?: string | null
  terms?: string | null
  supportContact?: string | null
}

// ------------------------------------------------------------------ maintenance (gRPC côté serveur)

export interface CreateMaintenanceRequest {
  description: string
  /** ISO date-time ; si présent, l'intervention est planifiée dans la foulée */
  scheduledAt?: string | null
}

export interface ScheduleInterventionRequest {
  scheduledAt: string
}

export interface UpdateInterventionStatusRequest {
  status: InterventionStatus
}

export interface MaintenanceRequestInfo {
  id: string
  assetTag: string
  description: string
  createdAt: string
  status: MaintenanceRequestStatus
}

export interface InterventionInfo {
  id: string
  maintenanceRequestId: string
  assetTag: string
  scheduledAt: string
  status: InterventionStatus
}

export interface MaintenanceTicket {
  equipmentId: number
  assetTag: string
  warranty: WarrantyCoverage
  maintenanceRequest: MaintenanceRequestInfo
  intervention: InterventionInfo | null
}

/** Événement `status` du flux SSE /interventions/{id}/status-stream */
export interface InterventionStatusEvent {
  interventionId: string
  previousStatus: InterventionStatus | null
  currentStatus: InterventionStatus
  changedAt: string
}

/** Événement `error` du flux SSE, émis par le serveur avant de fermer le flux */
export interface StreamErrorEvent {
  service: string
  code: string
  message: string
}

// ------------------------------------------------------------------ erreurs (RFC 7807)

export interface ProblemDetail {
  type?: string
  title: string
  status: number
  detail?: string
  instance?: string
  timestamp?: string
  /** Erreurs de validation champ par champ (400) */
  errors?: Record<string, string>
  /** Service distant en cause (502 / 503 / 504) */
  service?: string
  /** Code distant : FAILED_PRECONDITION, CIRCUIT_OPEN, WARRANTY_NOT_FOUND… */
  remoteCode?: string
}

// ------------------------------------------------------------------ portail employé (US-070)

/** GET /me/equipments : équipement actuellement affecté à l'employé connecté */
export interface MyEquipment {
  assignmentId: number
  assignedAt: string
  equipment: EquipmentResponse
}

/** GET /me/tickets : demande déclarée par l'employé ou portant sur l'un de ses équipements */
export interface MyTicket {
  equipmentId: number | null
  equipmentName: string | null
  maintenanceRequest: MaintenanceRequestInfo
  /** Dernière intervention, null si aucune n'est encore planifiée */
  latestIntervention: InterventionInfo | null
  declaredByMe: boolean
}
