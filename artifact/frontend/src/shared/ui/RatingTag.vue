<script setup lang="ts">
import { computed } from 'vue'
import { usePreferredDark } from '@vueuse/core'
import { NTag } from 'naive-ui'
import { useI18n } from 'vue-i18n'
import type { Rating } from '@/shared/api/types'
import { dark, light } from '@/shared/theme/tokens'

/** Accepts the enum ("OVERWEIGHT") or upstream's spelling ("Overweight"). */
const props = defineProps<{ rating: string | null; size?: 'small' | 'medium' | 'large' }>()
const { t } = useI18n()
const preferredDark = usePreferredDark()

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
  const palette = preferredDark.value ? dark : light
  const tone = tones[key.value]
  return {
    color: palette[`${tone}Soft`],
    textColor: palette[`${tone}Text`],
    borderColor: palette[tone],
  }
})
</script>

<template>
  <NTag v-if="key" :color="color" :size="size ?? 'small'" :bordered="false">
    {{ t(`rating.${key}`) }}
  </NTag>
  <span v-else>—</span>
</template>
