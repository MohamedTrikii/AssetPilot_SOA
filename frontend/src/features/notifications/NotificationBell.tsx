import NotificationsOutlined from '@mui/icons-material/NotificationsOutlined'
import SettingsOutlined from '@mui/icons-material/SettingsOutlined'
import Badge from '@mui/material/Badge'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Divider from '@mui/material/Divider'
import IconButton from '@mui/material/IconButton'
import List from '@mui/material/List'
import ListItemButton from '@mui/material/ListItemButton'
import ListItemText from '@mui/material/ListItemText'
import Popover from '@mui/material/Popover'
import Tooltip from '@mui/material/Tooltip'
import Typography from '@mui/material/Typography'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { formatDateTime } from '../../lib/format'
import { NotificationPreferencesDialog } from './NotificationPreferencesDialog'
import { notificationLink, useMarkAllAsRead, useMarkAsRead, useNotifications, type AppNotification } from './api'

/** Cloche des notifications : compteur de non-lues et liste des dernières notifications. */
export function NotificationBell() {
  const [anchor, setAnchor] = useState<HTMLElement | null>(null)
  const [preferencesOpen, setPreferencesOpen] = useState(false)
  const navigate = useNavigate()
  const { data, isError } = useNotifications()
  const markAsRead = useMarkAsRead()
  const markAllAsRead = useMarkAllAsRead()
  const unread = data?.unreadCount ?? 0

  const open = (notification: AppNotification) => {
    if (!notification.read) markAsRead.mutate(notification.id)
    const link = notificationLink(notification)
    if (link) {
      setAnchor(null)
      void navigate(link)
    }
  }

  return (
    <>
      <Tooltip title="Notifications">
        <IconButton
          aria-label={unread > 0 ? `Notifications, ${unread} non lue(s)` : 'Notifications'}
          onClick={(event) => setAnchor(event.currentTarget)}
        >
          <Badge badgeContent={unread} color="error" max={99}>
            <NotificationsOutlined />
          </Badge>
        </IconButton>
      </Tooltip>
      <Popover
        open={anchor !== null}
        anchorEl={anchor}
        onClose={() => setAnchor(null)}
        anchorOrigin={{ vertical: 'bottom', horizontal: 'left' }}
        slotProps={{ paper: { sx: { width: 380, maxWidth: '95vw' } } }}
      >
        <Box sx={{ display: 'flex', alignItems: 'center', px: 2, py: 1.5 }}>
          <Typography variant="subtitle1" sx={{ fontWeight: 700, flexGrow: 1 }}>
            Notifications
          </Typography>
          <Button size="small" disabled={unread === 0 || markAllAsRead.isPending} onClick={() => markAllAsRead.mutate()}>
            Tout marquer comme lu
          </Button>
          <Tooltip title="Préférences de notification">
            <IconButton
              size="small"
              aria-label="Préférences de notification"
              onClick={() => {
                setAnchor(null)
                setPreferencesOpen(true)
              }}
            >
              <SettingsOutlined fontSize="small" />
            </IconButton>
          </Tooltip>
        </Box>
        <Divider />
        {isError && (
          <Typography sx={{ p: 2 }} color="text.secondary">
            Notifications indisponibles pour le moment.
          </Typography>
        )}
        {!isError && data?.notifications.length === 0 && (
          <Typography sx={{ p: 2 }} color="text.secondary">
            Aucune notification.
          </Typography>
        )}
        <List dense disablePadding sx={{ maxHeight: 420, overflowY: 'auto' }} aria-label="Liste des notifications">
          {data?.notifications.map((notification) => (
            <ListItemButton
              key={notification.id}
              onClick={() => open(notification)}
              sx={{ alignItems: 'flex-start', bgcolor: notification.read ? undefined : 'action.hover' }}
            >
              <ListItemText
                primary={notification.title}
                secondary={
                  <>
                    {notification.message}
                    <Typography component="span" variant="caption" sx={{ display: 'block', mt: 0.5 }}>
                      {formatDateTime(notification.createdAt)}
                    </Typography>
                  </>
                }
                slotProps={{ primary: { sx: { fontWeight: notification.read ? 400 : 700 } } }}
              />
            </ListItemButton>
          ))}
        </List>
      </Popover>
      <NotificationPreferencesDialog open={preferencesOpen} onClose={() => setPreferencesOpen(false)} />
    </>
  )
}
