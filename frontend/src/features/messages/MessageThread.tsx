import SendOutlined from '@mui/icons-material/SendOutlined'
import Alert from '@mui/material/Alert'
import Box from '@mui/material/Box'
import Button from '@mui/material/Button'
import Paper from '@mui/material/Paper'
import Skeleton from '@mui/material/Skeleton'
import Stack from '@mui/material/Stack'
import TextField from '@mui/material/TextField'
import Typography from '@mui/material/Typography'
import { useState, type FormEvent } from 'react'
import { isApiError } from '../../lib/api'
import { errorMessage } from '../../lib/errors'
import { formatDateTime } from '../../lib/format'
import { useInterventionMessages, useSendMessage, type InterventionMessage } from './api'

const MAX_LENGTH = 2000

function authorLabel(message: InterventionMessage): string {
  if (message.mine) return 'Vous'
  if (message.author === 'it-service') return message.authorName ? `${message.authorName} (service IT)` : 'Service IT'
  return message.authorName ?? 'Employé'
}

/**
 * Fil de discussion entre l'employé et le service IT (US-069). Les messages de l'autre partie
 * arrivent en temps réel par le flux de notifications, qui rafraîchit ce fil.
 */
export function MessageThread({ interventionId }: { interventionId: string }) {
  const messages = useInterventionMessages(interventionId)
  const send = useSendMessage(interventionId)
  const [draft, setDraft] = useState('')
  const text = draft.trim()

  const submit = (event: FormEvent) => {
    event.preventDefault()
    if (!text || send.isPending) return
    send.mutate(text, { onSuccess: () => setDraft('') })
  }

  if (messages.error && isApiError(messages.error) && messages.error.status === 403) {
    return <Alert severity="info">Seuls le service IT et l'employé qui détient l'équipement accèdent à cette discussion.</Alert>
  }

  return (
    <Stack spacing={2}>
      {messages.isPending && <Skeleton variant="rounded" height={80} />}
      {messages.error && <Alert severity="warning">Messagerie indisponible pour le moment.</Alert>}
      {messages.data?.length === 0 && (
        <Typography variant="body2" color="text.secondary">
          Aucun message. Posez une question ou précisez votre demande.
        </Typography>
      )}
      <Stack spacing={1.5} component="ol" aria-label="Messages" sx={{ listStyle: 'none', p: 0, m: 0, maxHeight: 420, overflowY: 'auto' }}>
        {messages.data?.map((message) => (
          <Box component="li" key={message.id} sx={{ display: 'flex', justifyContent: message.mine ? 'flex-end' : 'flex-start' }}>
            <Paper
              variant="outlined"
              sx={{
                px: 2,
                py: 1,
                maxWidth: '80%',
                bgcolor: message.mine ? 'primary.main' : 'background.paper',
                color: message.mine ? 'primary.contrastText' : 'text.primary',
              }}
            >
              <Typography variant="caption" component="div" sx={{ fontWeight: 600, opacity: 0.9 }}>
                {authorLabel(message)} · {formatDateTime(message.createdAt)}
              </Typography>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap', wordBreak: 'break-word' }}>
                {message.body}
              </Typography>
            </Paper>
          </Box>
        ))}
      </Stack>
      <Box component="form" onSubmit={submit} sx={{ display: 'flex', gap: 1, alignItems: 'flex-start' }}>
        <TextField
          label="Votre message"
          value={draft}
          onChange={(event) => setDraft(event.target.value)}
          multiline
          maxRows={4}
          fullWidth
          size="small"
          slotProps={{ htmlInput: { maxLength: MAX_LENGTH } }}
          error={send.isError}
          helperText={send.isError ? errorMessage(send.error) : undefined}
        />
        <Button type="submit" variant="contained" endIcon={<SendOutlined />} loading={send.isPending} disabled={!text}>
          Envoyer
        </Button>
      </Box>
    </Stack>
  )
}
