import AssignmentIndOutlined from '@mui/icons-material/AssignmentIndOutlined'
import BuildOutlined from '@mui/icons-material/BuildOutlined'
import ConfirmationNumberOutlined from '@mui/icons-material/ConfirmationNumberOutlined'
import LaptopMacOutlined from '@mui/icons-material/LaptopMacOutlined'
import DashboardOutlined from '@mui/icons-material/DashboardOutlined'
import DevicesOutlined from '@mui/icons-material/DevicesOutlined'
import PeopleOutlined from '@mui/icons-material/PeopleOutlined'
import ShieldOutlined from '@mui/icons-material/ShieldOutlined'
import type { ReactNode } from 'react'
import { isItStaff, type AuthUser } from '../lib/auth'

export interface NavigationItem {
  to: string
  label: string
  icon: ReactNode
  end?: boolean
  /** Réservé au service IT (agents et administrateurs) quand la sécurité est activée */
  itOnly?: boolean
  /** Portail employé (US-070) : comptes reliés à un employé, ou tout le monde sans sécurité */
  employeeOnly?: boolean
}

const NAVIGATION: NavigationItem[] = [
  { to: '/', label: 'Tableau de bord', icon: <DashboardOutlined />, end: true, itOnly: true },
  { to: '/equipments', label: 'Équipements', icon: <DevicesOutlined />, itOnly: true },
  { to: '/warranties', label: 'Garanties', icon: <ShieldOutlined />, itOnly: true },
  { to: '/employees', label: 'Employés', icon: <PeopleOutlined />, itOnly: true },
  { to: '/assignments', label: 'Affectations', icon: <AssignmentIndOutlined />, itOnly: true },
  { to: '/interventions', label: 'Interventions', icon: <BuildOutlined />, itOnly: true },
  { to: '/me/equipments', label: 'Mes équipements', icon: <LaptopMacOutlined />, employeeOnly: true },
  { to: '/me/tickets', label: 'Mes tickets', icon: <ConfirmationNumberOutlined />, employeeOnly: true },
]

/** Entrées du menu visibles : tout sans sécurité, sinon selon le rôle du compte connecté. */
export function visibleNavigation(user: AuthUser | null): NavigationItem[] {
  return NAVIGATION.filter(
    (item) =>
      (!item.itOnly || !user || isItStaff(user)) && (!item.employeeOnly || !user || user.employeeId !== null),
  )
}

/** Page d'accueil d'un employé connecté : son portail. */
export const EMPLOYEE_HOME = '/me/equipments'

/**
 * Un employé connecté ne voit que son portail : ses équipements, ses tickets, et le détail d'une de ses
 * interventions (ouvert depuis « Mes tickets »). Les pages du service IT le renvoient vers son portail.
 */
export function isAllowedPath(pathname: string, user: AuthUser | null): boolean {
  if (!user || isItStaff(user)) return true
  return pathname.startsWith('/me/') || /^\/interventions\/[^/]+\/?$/.test(pathname)
}
