import AssignmentIndOutlined from '@mui/icons-material/AssignmentIndOutlined'
import BuildOutlined from '@mui/icons-material/BuildOutlined'
import DashboardOutlined from '@mui/icons-material/DashboardOutlined'
import DevicesOutlined from '@mui/icons-material/DevicesOutlined'
import InsightsOutlined from '@mui/icons-material/InsightsOutlined'
import MenuIcon from '@mui/icons-material/Menu'
import PeopleOutlined from '@mui/icons-material/PeopleOutlined'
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
import Typography from '@mui/material/Typography'
import useMediaQuery from '@mui/material/useMediaQuery'
import { useTheme } from '@mui/material/styles'
import { Suspense, useState, type ReactNode } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router'

const DRAWER_WIDTH = 240
const GRAFANA_URL: string = import.meta.env.VITE_GRAFANA_URL ?? 'http://localhost:3001'

const NAVIGATION: { to: string; label: string; icon: ReactNode; end?: boolean }[] = [
  { to: '/', label: 'Tableau de bord', icon: <DashboardOutlined />, end: true },
  { to: '/equipments', label: 'Équipements', icon: <DevicesOutlined /> },
  { to: '/employees', label: 'Employés', icon: <PeopleOutlined /> },
  { to: '/assignments', label: 'Affectations', icon: <AssignmentIndOutlined /> },
  { to: '/interventions', label: 'Interventions', icon: <BuildOutlined /> },
]

export function Layout() {
  const theme = useTheme()
  const desktop = useMediaQuery(theme.breakpoints.up('md'))
  const [mobileOpen, setMobileOpen] = useState(false)
  const location = useLocation()

  const drawer = (
    <Box sx={{ display: 'flex', flexDirection: 'column', height: '100%' }}>
      <Toolbar>
        <Typography variant="h6" component="div" sx={{ fontWeight: 800, color: 'primary.main' }}>
          AssetPilot
        </Typography>
      </Toolbar>
      <Divider />
      <List component="nav" aria-label="Navigation principale" sx={{ px: 1 }}>
        {NAVIGATION.map((item) => (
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
      <Divider />
      <List sx={{ px: 1 }}>
        <ListItemButton component="a" href={GRAFANA_URL} target="_blank" rel="noopener noreferrer" sx={{ borderRadius: 2 }}>
          <ListItemIcon sx={{ minWidth: 40 }}>
            <InsightsOutlined />
          </ListItemIcon>
          <ListItemText primary="Supervision" secondary="Grafana" />
        </ListItemButton>
      </List>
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
            <Typography variant="h6" sx={{ fontWeight: 800, color: 'primary.main' }}>
              AssetPilot
            </Typography>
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
            <Outlet />
          </Suspense>
        </Container>
      </Box>
    </Box>
  )
}
