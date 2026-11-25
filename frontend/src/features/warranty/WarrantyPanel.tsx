import Alert from '@mui/material/Alert'
import AlertTitle from '@mui/material/AlertTitle'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Collapse from '@mui/material/Collapse'
import Divider from '@mui/material/Divider'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { useState, type ReactNode } from 'react'
import { StatusBadge } from '../../components/StatusBadge'
import { isApiError } from '../../lib/api'
import { errorMessage } from '../../lib/errors'
import { formatDate } from '../../lib/format'
import { COVERAGE_TYPE_LABELS, WARRANTY_STATUS } from '../../lib/labels'
import type { WarrantyCoverage } from '../../types/api'
import { useWarrantyCoverage, useWarrantyDetails } from './api'

export function InfoRow({ label, children }: { label: string; children: ReactNode }) {
  return (
    <Stack direction="row" spacing={2} sx={{ py: 0.75 }}>
      <Typography variant="body2" color="text.secondary" sx={{ minWidth: 170 }}>
        {label}
      </Typography>
      <Typography variant="body2" component="div" sx={{ fontWeight: 500 }}>
        {children ?? '—'}
      </Typography>
    </Stack>
  )
}

/** Bandeau à afficher quand la couverture n'a pas pu être vérifiée (repli Resilience4j). */
export function UnverifiedWarrantyAlert({ coverage }: { coverage: WarrantyCoverage }) {
  return (
    <Alert severity="warning" variant="outlined">
      <AlertTitle>Garantie non vérifiable pour le moment</AlertTitle>
      Le service de garantie ne répond pas : la couverture est inconnue (repli). Les autres opérations continuent
      de fonctionner.
      {coverage.message && (
        <Typography variant="caption" component="div" sx={{ mt: 0.5, opacity: 0.8 }}>
          {coverage.message}
        </Typography>
      )}
    </Alert>
  )
}

export function CoverageSummary({ coverage }: { coverage: WarrantyCoverage }) {
  if (coverage.status === 'UNKNOWN' || !coverage.verified) return <UnverifiedWarrantyAlert coverage={coverage} />
  if (coverage.status === 'NOT_FOUND') {
    return <Alert severity="info">Aucun contrat de garantie n'est enregistré pour {coverage.assetTag}.</Alert>
  }
  return (
    <Box>
      <InfoRow label="Statut">
        <StatusBadge status={coverage.status} styles={WARRANTY_STATUS} />
      </InfoRow>
      <InfoRow label="Couvert">{coverage.covered ? 'Oui' : 'Non'}</InfoRow>
      <InfoRow label="Type de couverture">{coverage.coverageType ? COVERAGE_TYPE_LABELS[coverage.coverageType] : '—'}</InfoRow>
      <InfoRow label="Expiration">{formatDate(coverage.expiryDate)}</InfoRow>
      {coverage.message && <InfoRow label="Message">{coverage.message}</InfoRow>}
    </Box>
  )
}

/** Onglet garantie : couverture (SOAP CheckWarranty) puis détail du contrat (SOAP GetWarrantyDetails). */
export function WarrantyPanel({ equipmentId }: { equipmentId: number }) {
  const coverage = useWarrantyCoverage(equipmentId)
  const [showDetails, setShowDetails] = useState(false)
  const hasContract = coverage.data !== undefined && coverage.data.status !== 'NOT_FOUND' && coverage.data.verified
  const details = useWarrantyDetails(equipmentId, showDetails && hasContract)

  if (coverage.isPending) return <Skeleton variant="rounded" height={160} />

  if (coverage.error) {
    const circuitOpen = isApiError(coverage.error) && coverage.error.isCircuitOpen
    return (
      <Alert
        severity="warning"
        action={
          <Button color="inherit" size="small" onClick={() => void coverage.refetch()} loading={coverage.isFetching}>
            Réessayer
          </Button>
        }
      >
        <AlertTitle>{circuitOpen ? 'Service de garantie temporairement indisponible' : 'Garantie indisponible'}</AlertTitle>
        {circuitOpen
          ? "Le circuit breaker est ouvert après plusieurs échecs : l'Asset Service n'interroge plus le Warranty Service pendant quelques secondes."
          : errorMessage(coverage.error)}
      </Alert>
    )
  }

  return (
    <Stack spacing={2}>
      <CoverageSummary coverage={coverage.data} />
      {hasContract && (
        <>
          <Box>
            <Button variant="outlined" onClick={() => setShowDetails((v) => !v)}>
              {showDetails ? 'Masquer le contrat' : 'Voir le contrat'}
            </Button>
          </Box>
          <Collapse in={showDetails} unmountOnExit>
            <Divider sx={{ mb: 1 }} />
            {details.isPending ? (
              <Skeleton variant="rounded" height={200} />
            ) : details.error ? (
              <Alert severity="error">{errorMessage(details.error)}</Alert>
            ) : (
              <Box>
                <InfoRow label="N° de contrat">{details.data.contractNumber}</InfoRow>
                <InfoRow label="Fournisseur">{details.data.provider}</InfoRow>
                <InfoRow label="Période">
                  {formatDate(details.data.startDate)} → {formatDate(details.data.endDate)}
                </InfoRow>
                <InfoRow label="Niveau de service (SLA)">{details.data.slaLevel}</InfoRow>
                <InfoRow label="Contact support">{details.data.supportContact}</InfoRow>
                <InfoRow label="Conditions">{details.data.terms}</InfoRow>
              </Box>
            )}
          </Collapse>
        </>
      )}
    </Stack>
  )
}
