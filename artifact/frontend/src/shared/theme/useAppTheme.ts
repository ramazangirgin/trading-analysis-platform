import { computed, watchEffect } from 'vue'
import { usePreferredDark } from '@vueuse/core'
import { darkTheme } from 'naive-ui'
import { darkOverrides, lightOverrides } from './naiveOverrides'
import { dark, light, type Palette } from './tokens'

export function useAppTheme() {
  const preferredDark = usePreferredDark()
  const theme = computed(() => (preferredDark.value ? darkTheme : null))
  const overrides = computed(() => (preferredDark.value ? darkOverrides : lightOverrides))
  const palette = computed<Palette>(() => (preferredDark.value ? dark : light))

  watchEffect(() => {
    const root = document.documentElement
    for (const [token, value] of Object.entries(palette.value)) {
      root.style.setProperty(`--app-${token}`, value)
    }
    root.style.colorScheme = preferredDark.value ? 'dark' : 'light'
  })

  return { theme, overrides, palette }
}
