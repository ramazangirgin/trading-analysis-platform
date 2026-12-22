import { computed } from 'vue'
import { createSharedComposable, usePreferredDark } from '@vueuse/core'
import { dark, light, type Palette } from './tokens'

export const useAppPalette = createSharedComposable(() => {
  const preferredDark = usePreferredDark()
  const isDark = computed(() => preferredDark.value)
  const palette = computed<Palette>(() => (isDark.value ? dark : light))
  return { isDark, palette }
})
