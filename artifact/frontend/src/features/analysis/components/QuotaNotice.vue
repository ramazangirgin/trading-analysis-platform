<script setup lang="ts">
import { computed } from 'vue'
import { NAlert } from 'naive-ui'
import type { AnalysisQuota } from '@/shared/api/types'
import { useLabels } from '@/shared/composables/useLabels'
import { blockingWindow, quotaLeftPerWindow } from '../model/quota'

const props = defineProps<{ quota: AnalysisQuota }>()
const { t, dateTime } = useLabels()

const blocking = computed(() => blockingWindow(props.quota))

const text = computed(() => {
  if (props.quota.unlimited) return null
  const block = blocking.value
  if (block?.limit === 0) return t('quota.forbidden')
  if (block) {
    return t('quota.resets', {
      window: t(`quota.windows.${block.window}`),
      resetsAt: dateTime(block.resetsAt),
    })
  }
  const windows = quotaLeftPerWindow(props.quota)
    .map((usage) => `${t(`quota.windows.${usage.window}`)} ${usage.left}/${usage.limit}`)
    .join(', ')
  return t('quota.left', { windows })
})
</script>

<template>
  <NAlert v-if="text" :type="blocking ? 'warning' : 'info'" class="quota-notice">
    {{ text }}
  </NAlert>
</template>
