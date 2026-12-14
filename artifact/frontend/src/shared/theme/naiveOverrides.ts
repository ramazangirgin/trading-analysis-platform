import type { GlobalThemeOverrides } from 'naive-ui'
import { dark, fontFamily, fontSizeBase, light, type Palette } from './tokens'

function mix(from: string, to: string, share: number): string {
  const a = parseInt(from.slice(1, 7), 16)
  const b = parseInt(to.slice(1, 7), 16)
  const channel = (shift: number) => {
    const x = (a >> shift) & 255
    const y = (b >> shift) & 255
    return Math.round(x + (y - x) * share)
      .toString(16)
      .padStart(2, '0')
  }
  return `#${channel(16)}${channel(8)}${channel(0)}`.toUpperCase()
}

function overridesFor(p: Palette, isDark: boolean): GlobalThemeOverrides {
  const lighten = (color: string) =>
    mix(color, isDark ? '#FFFFFF' : '#000000', isDark ? 0.15 : 0.12)
  const darken = (color: string) => mix(color, '#000000', isDark ? 0.15 : 0.22)
  const family = (color: string) => ({
    Hover: lighten(color),
    Pressed: darken(color),
    Suppl: lighten(color),
  })
  const primary = family(p.accent)
  const success = family(p.up)
  const error = family(p.down)
  const warning = family(p.warn)

  return {
    common: {
      primaryColor: p.accent,
      primaryColorHover: primary.Hover,
      primaryColorPressed: primary.Pressed,
      primaryColorSuppl: primary.Suppl,
      infoColor: p.accent,
      infoColorHover: primary.Hover,
      infoColorPressed: primary.Pressed,
      infoColorSuppl: primary.Suppl,
      successColor: p.up,
      successColorHover: success.Hover,
      successColorPressed: success.Pressed,
      successColorSuppl: success.Suppl,
      errorColor: p.down,
      errorColorHover: error.Hover,
      errorColorPressed: error.Pressed,
      errorColorSuppl: error.Suppl,
      warningColor: p.warn,
      warningColorHover: warning.Hover,
      warningColorPressed: warning.Pressed,
      warningColorSuppl: warning.Suppl,
      bodyColor: p.bg,
      cardColor: p.panel,
      modalColor: p.panel,
      popoverColor: p.panel,
      tableColor: p.panel,
      tableHeaderColor: p.panel,
      tableColorHover: p.hover,
      tableColorStriped: p.hover,
      inputColor: p.panel,
      borderColor: p.border,
      dividerColor: p.border,
      textColorBase: p.text,
      textColor1: p.text,
      textColor2: p.text,
      textColor3: p.textMuted,
      textColorDisabled: p.textMuted,
      placeholderColor: p.textMuted,
      iconColor: p.textMuted,
      fontFamily,
      fontSize: fontSizeBase,
      fontSizeMedium: fontSizeBase,
      borderRadius: '4px',
      borderRadiusSmall: '2px',
    },
    Card: {
      borderRadius: '4px',
      borderColor: p.border,
      paddingMedium: '12px 16px',
      paddingSmall: '8px 12px',
      titleFontSizeMedium: '12px',
      titleFontWeight: '600',
      titleTextColor: p.textMuted,
    },
    DataTable: {
      thPaddingMedium: '6px 10px',
      tdPaddingMedium: '6px 10px',
      thPaddingSmall: '4px 8px',
      tdPaddingSmall: '4px 8px',
      thColor: p.panel,
      thTextColor: p.textMuted,
      thFontWeight: '500',
      tdColorHover: p.hover,
      borderColor: p.border,
      fontSizeMedium: fontSizeBase,
      fontSizeSmall: '12px',
    },
    Tag: {
      borderRadius: '2px',
    },
    Layout: {
      color: p.bg,
      headerColor: p.panel,
      headerBorderColor: p.border,
      footerColor: p.bg,
      footerBorderColor: p.border,
      textColor: p.text,
    },
    Button: {
      borderRadiusMedium: '4px',
      borderRadiusSmall: '4px',
      fontWeight: '500',
    },
    Input: {
      borderRadius: '4px',
      color: p.panel,
    },
    Dropdown: {
      color: p.panel,
      borderRadius: '4px',
      optionColorHover: p.hover,
      optionColorActive: p.accentSoft,
    },
  }
}

export const lightOverrides = overridesFor(light, false)
export const darkOverrides = overridesFor(dark, true)
