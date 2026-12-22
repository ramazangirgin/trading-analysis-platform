<script setup lang="ts">
import { computed } from 'vue'
import { NTag } from 'naive-ui'
import { useI18n } from 'vue-i18n'
import type { Rating } from '@/shared/api/types'
import { useAppPalette } from '@/shared/theme/useAppPalette'

/** Accepts the enum ("OVERWEIGHT") or upstream's spelling ("Overweight"). */
const props = defineProps<{ rating: string | null; size?: 'small' | 'medium' | 'large' }>()
const { t } = useI18n()
const { palette } = useAppPalette()

const tones: Record<Rating, 'up' | 'down' | 'warn' | 'accent'> = {
  BUY: 'up',
  OVERWEIGHT: 'up',
  HOLD: 'warn',
  UNDERWEIGHT: 'down',
  SELL: 'down',
  REVIEW: 'accent',
}

const key = computed<Rating | null>(() => {
  const normalized = props.rating?.toUpperCase().replace(/[^A-Z]/g, '')
  return normalized && normalized in tones ? (normalized as Rating) : null
})

const color = computed(() => {
  if (!key.value) return undefined
  const tone = tones[key.value]
  return {
    color: palette.value[`${tone}Soft`],
    textColor: palette.value[`${tone}Text`],
    borderColor: palette.value[tone],
  }
})
</script>

<template>
  <NTag v-if="key" :color="color" :size="size ?? 'small'" :bordered="false">
    {{ t(`rating.${key}`) }}
  </NTag>
  <span v-else>—</span>
</template>
