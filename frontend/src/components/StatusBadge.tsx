import Chip from '@mui/material/Chip'
import type { StatusColor } from '../lib/labels'

interface StatusBadgeProps<S extends string> {
  status: S
  styles: Record<S, { label: string; color: StatusColor }>
  size?: 'small' | 'medium'
}

/** Puce de statut : libellé et couleur viennent des tables de lib/labels.ts */
export function StatusBadge<S extends string>({ status, styles, size = 'small' }: StatusBadgeProps<S>) {
  const style = styles[status] ?? { label: status, color: 'default' }
  return <Chip label={style.label} color={style.color} size={size} variant={style.color === 'default' ? 'outlined' : 'filled'} />
}
