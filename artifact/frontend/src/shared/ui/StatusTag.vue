<script setup lang="ts">
import { computed } from 'vue'
import { NTag } from 'naive-ui'
import { useI18n } from 'vue-i18n'
import type { AnalysisStatus } from '@/shared/api/types'
import { useAppPalette } from '@/shared/theme/useAppPalette'

const props = defineProps<{ status: AnalysisStatus }>()
const { t } = useI18n()
const { palette } = useAppPalette()

const tones = {
  QUEUED: 'muted',
  RUNNING: 'accent',
  COMPLETED: 'up',
  STOPPED: 'warn',
  FAILED: 'down',
} as const

const color = computed(() => {
  const p = palette.value
  const tone = tones[props.status]
  if (tone === 'muted') {
    return { color: p.hover, textColor: p.textMuted, borderColor: p.border }
  }
  return {
    color: p[`${tone}Soft`],
    textColor: p[`${tone}Text`],
    borderColor: p[tone],
  }
})
</script>

<template>
  <NTag :color="color" size="small" :bordered="false">{{ t(`status.${status}`) }}</NTag>
</template>
