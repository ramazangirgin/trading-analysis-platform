<script setup lang="ts">
import { computed } from 'vue'
import { usePreferredDark } from '@vueuse/core'
import { NTag } from 'naive-ui'
import { useI18n } from 'vue-i18n'
import type { AnalysisStatus } from '@/shared/api/types'
import { dark, light } from '@/shared/theme/tokens'

const props = defineProps<{ status: AnalysisStatus }>()
const { t } = useI18n()
const preferredDark = usePreferredDark()

const tones = {
  QUEUED: 'muted',
  RUNNING: 'accent',
  COMPLETED: 'up',
  STOPPED: 'warn',
  FAILED: 'down',
} as const

const color = computed(() => {
  const palette = preferredDark.value ? dark : light
  const tone = tones[props.status]
  if (tone === 'muted') {
    return { color: palette.hover, textColor: palette.textMuted, borderColor: palette.border }
  }
  return {
    color: palette[`${tone}Soft`],
    textColor: palette[`${tone}Text`],
    borderColor: palette[tone],
  }
})
</script>

<template>
  <NTag :color="color" size="small" :bordered="false">{{ t(`status.${status}`) }}</NTag>
</template>
