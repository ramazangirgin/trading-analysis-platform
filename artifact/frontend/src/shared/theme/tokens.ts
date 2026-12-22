export interface Palette {
  bg: string
  panel: string
  border: string
  text: string
  textMuted: string
  accent: string
  up: string
  down: string
  warn: string
  accentText: string
  upText: string
  downText: string
  warnText: string
  accentSoft: string
  upSoft: string
  downSoft: string
  warnSoft: string
  hover: string
}

export type PaletteToken = keyof Palette

export const light: Palette = {
  bg: '#F0F3FA',
  panel: '#FFFFFF',
  border: '#E0E3EB',
  text: '#131722',
  textMuted: '#5B6472',
  accent: '#2962FF',
  up: '#089981',
  down: '#F23645',
  warn: '#FF9800',
  accentText: '#1D4FD8',
  upText: '#047857',
  downText: '#C62828',
  warnText: '#8F5200',
  accentSoft: '#E3EBFF',
  upSoft: '#DDF3EE',
  downSoft: '#FDE6E8',
  warnSoft: '#FFF0D6',
  hover: '#F0F3FA',
}

export const dark: Palette = {
  bg: '#131722',
  panel: '#1E222D',
  border: '#2A2E39',
  text: '#D1D4DC',
  textMuted: '#9AA1AF',
  accent: '#2962FF',
  up: '#26A69A',
  down: '#EF5350',
  warn: '#FFB74D',
  accentText: '#7FA2FF',
  upText: '#26A69A',
  downText: '#F2706E',
  warnText: '#FFB74D',
  accentSoft: '#1D2B55',
  upSoft: '#17332F',
  downSoft: '#3A2024',
  warnSoft: '#3B2E18',
  hover: '#2A2E39',
}

export const fontFamily =
  '-apple-system, BlinkMacSystemFont, "Trebuchet MS", Roboto, Ubuntu, sans-serif'

export const fontSizeBase = '13px'
