import InsightsOutlined from '@mui/icons-material/InsightsOutlined'
import LogoutOutlined from '@mui/icons-material/LogoutOutlined'
import MenuIcon from '@mui/icons-material/Menu'
import AppBar from '@mui/material/AppBar'
import Box from '@mui/material/Box'
import Container from '@mui/material/Container'
import Divider from '@mui/material/Divider'
import Drawer from '@mui/material/Drawer'
import IconButton from '@mui/material/IconButton'
import LinearProgress from '@mui/material/LinearProgress'
import List from '@mui/material/List'
import ListItemButton from '@mui/material/ListItemButton'
import ListItemIcon from '@mui/material/ListItemIcon'
import ListItemText from '@mui/material/ListItemText'
import Toolbar from '@mui/material/Toolbar'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import useMediaQuery from '@mui/material/useMediaQuery'
import { useTheme } from '@mui/material/styles'
import { Suspense, useState } from 'react'
import { Navigate, NavLink, Outlet, useLocation } from 'react-router'
import { isItStaff, logout, type AuthUser } from '../lib/auth'
import { mainRoleLabel, useCurrentUser } from '../lib/useAuth'
import { NotificationBell } from '../features/notifications/NotificationBell'
import { useNotificationStream } from '../features/notifications/useNotificationStream'
import { EMPLOYEE_HOME, isAllowedPath, visibleNavigation } from './navigation'

const DRAWER_WIDTH = 240
const GRAFANA_URL: string = import.meta.env.VITE_GRAFANA_URL ?? 'http://localhost:3001'

function AccountBox({ user }: { user: AuthUser }) {
  return (
    <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, px: 2, py: 1.5 }}>
      <Box sx={{ minWidth: 0, flexGrow: 1 }}>
        <Typography variant="body2" sx={{ fontWeight: 600 }} noWrap>
          {user.name}
        </Typography>
        <Typography variant="caption" color="text.secondary" noWrap component="div">
          {mainRoleLabel(user)}
        </Typography>
      </Box>
      <Tooltip title="Se déconnecter">
        <IconButton aria-label="Se déconnecter" onClick={() => void logout()}>
          <LogoutOutlined />
        </IconButton>
      </Tooltip>
    </Box>
  )
}

export function Layout() {
  const user = useCurrentUser()
  const theme = useTheme()
  const desktop = useMediaQuery(theme.breakpoints.up('md'))
  const [mobileOpen, setMobileOpen] = useState(false)
  const location = useLocation()
  // Un seul flux temps réel pour toute l'application
  useNotificationStream()

  const drawer = (
    <Box sx={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      <Toolbar>
        <Typography variant="h6" component="div" sx={{ fontWeight: 800, color: 'primary.main', flexGrow: 1 }}>
          AssetPilot
        </Typography>
        {desktop && <NotificationBell />}
      </Toolbar>
      <Divider />
      <List component="nav" aria-label="Navigation principale" sx={{ px: 1 }}>
        {visibleNavigation(user).map((item) => (
          <ListItemButton
            key={item.to}
            component={NavLink}
            to={item.to}
            end={item.end}
            onClick={() => setMobileOpen(false)}
            sx={{
              borderRadius: 2,
              mb: 0.5,
              '&.active': { bgcolor: 'primary.main', color: 'primary.contrastText' },
              '&.active .MuiListItemIcon-root': { color: 'primary.contrastText' },
            }}
          >
            <ListItemIcon sx={{ minWidth: 40 }}>{item.icon}</ListItemIcon>
            <ListItemText primary={item.label} />
          </ListItemButton>
        ))}
      </List>
      <Box sx={{ flexGrow: 1 }} />
      {/* La supervision Grafana est un outil du service IT */}
      {(!user || isItStaff(user)) && (
        <>
          <Divider />
          <List sx={{ px: 1 }}>
            <ListItemButton component="a" href={GRAFANA_URL} target="_blank" rel="noopener noreferrer" sx={{ borderRadius: 2 }}>
              <ListItemIcon sx={{ minWidth: 40 }}>
                <InsightsOutlined />
              </ListItemIcon>
              <ListItemText primary="Supervision" secondary="Grafana" />
            </ListItemButton>
          </List>
        </>
      )}
      {user && (
        <>
          <Divider />
          <AccountBox user={user} />
        </>
      )}
    </Box>
  )

  return (
    <Box sx={{ display: 'flex', minHeight: '100vh' }}>
      {!desktop && (
        <AppBar position="fixed" color="inherit" sx={{ borderBottom: 1, borderColor: 'divider' }}>
          <Toolbar>
            <IconButton edge="start" onClick={() => setMobileOpen(true)} aria-label="Ouvrir le menu" sx={{ mr: 1 }}>
              <MenuIcon />
            </IconButton>
            <Typography variant="h6" sx={{ fontWeight: 800, color: 'primary.main', flexGrow: 1 }}>
              AssetPilot
            </Typography>
            <NotificationBell />
          </Toolbar>
        </AppBar>
      )}
      <Box component="nav" sx={{ width: { md: DRAWER_WIDTH }, flexShrink: { md: 0 } }}>
        <Drawer
          variant={desktop ? 'permanent' : 'temporary'}
          open={desktop || mobileOpen}
          onClose={() => setMobileOpen(false)}
          ModalProps={{ keepMounted: true }}
          sx={{ '& .MuiDrawer-paper': { width: DRAWER_WIDTH, boxSizing: 'border-box' } }}
        >
          {drawer}
        </Drawer>
      </Box>
      <Box component="main" sx={{ flexGrow: 1, minWidth: 0 }}>
        {!desktop && <Toolbar />}
        <Container maxWidth="xl" sx={{ py: 4 }}>
          {/* key : le Suspense repart à chaque page chargée en lazy */}
          <Suspense key={location.pathname} fallback={<LinearProgress aria-label="Chargement de la page" />}>
            {isAllowedPath(location.pathname, user) ? <Outlet /> : <Navigate to={EMPLOYEE_HOME} replace />}
          </Suspense>
        </Container>
      </Box>
    </Box>
  )
}
