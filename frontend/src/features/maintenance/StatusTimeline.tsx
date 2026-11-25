import Box from '@mui/material/Box'
import Stack from '@mui/material/Stack'
import Typography from '@mui/material/Typography'
import { StatusBadge } from '../../components/StatusBadge'
import { formatDateTime } from '../../lib/format'
import { INTERVENTION_STATUS } from '../../lib/labels'
import type { InterventionStatusEvent } from '../../types/api'

/** Frise des changements de statut reçus par le flux SSE, du plus ancien au plus récent. */
export function StatusTimeline({ events }: { events: InterventionStatusEvent[] }) {
  if (events.length === 0) {
    return (
      <Typography variant="body2" color="text.secondary">
        En attente du premier événement…
      </Typography>
    )
  }
  return (
    <Box component="ol" aria-label="Historique des statuts" sx={{ listStyle: 'none', m: 0, p: 0 }}>
      {events.map((event, index) => {
        const color = INTERVENTION_STATUS[event.currentStatus].color
        const last = index === events.length - 1
        return (
          <Box component="li" key={`${event.changedAt}-${index}`} sx={{ display: 'flex', gap: 2 }}>
            <Stack sx={{ alignItems: 'center' }}>
              <Box
                sx={{
                  width: 14,
                  height: 14,
                  mt: 0.75,
                  borderRadius: '50%',
                  bgcolor: color === 'default' ? 'grey.500' : `${color}.main`,
                  boxShadow: last ? 4 : 0,
                }}
              />
              {!last && <Box sx={{ flex: 1, width: 2, bgcolor: 'divider', my: 0.5 }} />}
            </Stack>
            <Box sx={{ pb: last ? 0 : 2.5 }}>
              <Stack direction="row" spacing={1} sx={{ alignItems: 'center', flexWrap: 'wrap' }}>
                {event.previousStatus ? (
                  <>
                    <StatusBadge status={event.previousStatus} styles={INTERVENTION_STATUS} />
                    <Typography component="span" color="text.secondary" aria-label="vers">
                      →
                    </Typography>
                  </>
                ) : (
                  <Typography component="span" variant="body2" color="text.secondary">
                    État initial :
                  </Typography>
                )}
                <StatusBadge status={event.currentStatus} styles={INTERVENTION_STATUS} />
              </Stack>
              <Typography variant="caption" color="text.secondary">
                {formatDateTime(event.changedAt)}
              </Typography>
            </Box>
          </Box>
        )
      })}
    </Box>
  )
}
