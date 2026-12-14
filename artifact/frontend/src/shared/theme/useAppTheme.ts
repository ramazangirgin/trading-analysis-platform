import { computed, watchEffect } from 'vue'
import { darkTheme } from 'naive-ui'
import { darkOverrides, lightOverrides } from './naiveOverrides'
import { fontFamily, fontSizeBase } from './tokens'
import { useAppPalette } from './useAppPalette'

export function useAppTheme() {
  const { isDark, palette } = useAppPalette()
  const theme = computed(() => (isDark.value ? darkTheme : null))
  const overrides = computed(() => (isDark.value ? darkOverrides : lightOverrides))

  watchEffect(() => {
    const root = document.documentElement
    for (const [token, value] of Object.entries(palette.value)) {
      root.style.setProperty(`--app-${token}`, value)
    }
    root.style.setProperty('--app-font-family', fontFamily)
    root.style.setProperty('--app-font-size', fontSizeBase)
    root.style.colorScheme = isDark.value ? 'dark' : 'light'
  })

  return { theme, overrides, palette }
}
