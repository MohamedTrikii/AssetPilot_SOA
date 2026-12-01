import Alert from '@mui/material/Alert'
import TextField from '@mui/material/TextField'
import { useState } from 'react'

interface PortalEmployeePickerProps {
  employeeId: number | null
  securityEnabled: boolean
  onChange: (id: number) => void
}

/**
 * Sécurité activée : rien à choisir (compte connecté), sauf un compte IT sans employé.
 * Sécurité désactivée (démo) : choix de l'employé dont on consulte le portail.
 */
export function PortalEmployeePicker({ employeeId, securityEnabled, onChange }: PortalEmployeePickerProps) {
  const [value, setValue] = useState(String(employeeId ?? ''))
  if (securityEnabled) {
    return employeeId === null ? (
      <Alert severity="info">Ce compte n'est relié à aucun employé : le portail employé est vide.</Alert>
    ) : null
  }
  return (
    <TextField
      label="Employé (démo sans sécurité)"
      type="number"
      size="small"
      value={value}
      onChange={(e) => {
        setValue(e.target.value)
        const id = Number(e.target.value)
        if (Number.isInteger(id) && id > 0) onChange(id)
      }}
      helperText="Avec Keycloak, c'est l'employé du compte connecté"
      sx={{ maxWidth: 260 }}
      slotProps={{ htmlInput: { min: 1 } }}
    />
  )
}
