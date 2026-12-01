import Button from '@mui/material/Button'
import Dialog from '@mui/material/Dialog'
import DialogActions from '@mui/material/DialogActions'
import DialogContent from '@mui/material/DialogContent'
import DialogTitle from '@mui/material/DialogTitle'
import MenuItem from '@mui/material/MenuItem'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { COVERAGE_TYPE_LABELS } from '../../lib/labels'
import type { CoverageType, ExpiringWarrantyItem, WarrantyRenewalRequest } from '../../types/api'

interface RenewWarrantyDialogProps {
  open: boolean
  warranty: ExpiringWarrantyItem | null
  onClose: () => void
  onConfirm: (renewal: WarrantyRenewalRequest) => void
  loading?: boolean
}

const COVERAGE_OPTIONS: CoverageType[] = ['STANDARD', 'PREMIUM', 'EXTENDED', 'PARTS_ONLY', 'LABOR_ONLY']

export function RenewWarrantyDialog({
  open,
  warranty,
  onClose,
  onConfirm,
  loading = false,
}: RenewWarrantyDialogProps) {
  // Calculer une proposition par défaut : date de début = aujourd'hui ou fin précédente + 1 an
  const defaultStartDate = new Date().toISOString().split('T')[0]
  const defaultEndDate = new Date(Date.now() + 365 * 24 * 60 * 60 * 1000).toISOString().split('T')[0]

  const [contractNumber, setContractNumber] = useState(
    warranty?.contractNumber ? `${warranty.contractNumber}-RENEW` : `RENEW-${Date.now().toString().slice(-6)}`,
  )
  const [provider, setProvider] = useState(warranty?.provider ?? 'Dell Technologies Partner Care')
  const [startDate, setStartDate] = useState(defaultStartDate)
  const [endDate, setEndDate] = useState(defaultEndDate)
  const [coverageType, setCoverageType] = useState<CoverageType>(warranty?.coverageType ?? 'STANDARD')
  const [slaLevel, setSlaLevel] = useState(warranty?.slaLevel ?? 'Standard NBD')
  const [supportContact, setSupportContact] = useState('support@partner.assetpilot.com')
  const [terms, setTerms] = useState("Renouvellement annuel du contrat d'assistance et garantie matériel.")

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault()
    onConfirm({
      contractNumber,
      provider,
      startDate,
      endDate,
      coverageType,
      slaLevel,
      supportContact,
      terms,
    })
  }

  return (
    <Dialog open={open} onClose={loading ? undefined : onClose} maxWidth="sm" fullWidth>
      <form onSubmit={handleSubmit}>
        <DialogTitle>
          Renouveler la garantie de {warranty?.assetId}
          {warranty?.equipmentName && (
            <Typography variant="subtitle2" color="text.secondary">
              {warranty.equipmentName}
            </Typography>
          )}
        </DialogTitle>
        <DialogContent dividers>
          <Stack spacing={2} sx={{ pt: 1 }}>
            <TextField
              label="N° de nouveau contrat"
              value={contractNumber}
              onChange={(e) => setContractNumber(e.target.value)}
              required
              fullWidth
            />
            <TextField
              label="Fournisseur / Prestataire"
              value={provider}
              onChange={(e) => setProvider(e.target.value)}
              required
              fullWidth
            />
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                label="Date de début"
                type="date"
                value={startDate}
                onChange={(e) => setStartDate(e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
                required
                fullWidth
              />
              <TextField
                label="Date d'expiration (fin)"
                type="date"
                value={endDate}
                onChange={(e) => setEndDate(e.target.value)}
                slotProps={{ inputLabel: { shrink: true } }}
                required
                fullWidth
              />
            </Stack>
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                label="Type de couverture"
                select
                value={coverageType}
                onChange={(e) => setCoverageType(e.target.value as CoverageType)}
                fullWidth
              >
                {COVERAGE_OPTIONS.map((type) => (
                  <MenuItem key={type} value={type}>
                    {COVERAGE_TYPE_LABELS[type]}
                  </MenuItem>
                ))}
              </TextField>
              <TextField
                label="Niveau de service (SLA)"
                value={slaLevel}
                onChange={(e) => setSlaLevel(e.target.value)}
                fullWidth
              />
            </Stack>
            <TextField
              label="Contact support"
              type="email"
              value={supportContact}
              onChange={(e) => setSupportContact(e.target.value)}
              fullWidth
            />
            <TextField
              label="Conditions particulières"
              value={terms}
              onChange={(e) => setTerms(e.target.value)}
              multiline
              rows={2}
              fullWidth
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={loading}>
            Annuler
          </Button>
          <Button type="submit" variant="contained" loading={loading}>
            Confirmer le renouvellement
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  )
}
