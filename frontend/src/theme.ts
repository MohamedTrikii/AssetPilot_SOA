import { createTheme } from '@mui/material/styles'
import { frFR as coreFr } from '@mui/material/locale'
import { frFR as gridFr } from '@mui/x-data-grid/locales'

export const theme = createTheme(
  {
    palette: {
      mode: 'light',
      primary: { main: '#1f4e79' },
      secondary: { main: '#2e7d6b' },
      background: { default: '#f5f7fa', paper: '#ffffff' },
    },
    shape: { borderRadius: 10 },
    typography: {
      fontFamily: '"Inter", "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif',
      h4: { fontWeight: 700 },
      h5: { fontWeight: 700 },
      h6: { fontWeight: 600 },
    },
    components: {
      MuiButton: { defaultProps: { disableElevation: true }, styleOverrides: { root: { textTransform: 'none' } } },
      MuiPaper: { defaultProps: { elevation: 0 }, styleOverrides: { root: { border: '1px solid #e3e8ef' } } },
      MuiAppBar: { styleOverrides: { root: { border: 'none' } } },
      MuiTextField: { defaultProps: { size: 'small', fullWidth: true } },
      MuiChip: { styleOverrides: { root: { fontWeight: 600 } } },
    },
  },
  coreFr,
  gridFr,
)
