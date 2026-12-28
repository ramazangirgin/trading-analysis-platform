<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { NAlert, NButton, NCard, NInputNumber, NModal, NSpace, NSwitch } from 'naive-ui'
import { ApiError } from '@/shared/api/error'
import type { AnalysisLimits, User } from '@/shared/api/types'
import { useLabels } from '@/shared/composables/useLabels'
import { usersApi } from '../api'

const props = defineProps<{ show: boolean; user: User | null }>()
const emit = defineEmits<{ close: []; saved: []; stale: [error: unknown] }>()

const { t, error: errorText } = useLabels()

const periods = ['day', 'week', 'month'] as const

const values = ref<Record<(typeof periods)[number], number | null>>({
  day: null,
  week: null,
  month: null,
})
const useDefault = ref<Record<(typeof periods)[number], boolean>>({
  day: true,
  week: true,
  month: true,
})
const submitting = ref(false)
const error = ref<string | null>(null)

watch(
  () => props.show,
  (show) => {
    if (!show || !props.user) return
    const stored = props.user.analysisLimits
    for (const period of periods) {
      useDefault.value[period] = stored[period] === null
      values.value[period] = stored[period] ?? props.user.effectiveAnalysisLimits[period]
    }
    error.value = null
  },
)

const incomplete = computed(() =>
  periods.some((period) => !useDefault.value[period] && values.value[period] === null),
)

function setDefault(period: (typeof periods)[number], on: boolean) {
  useDefault.value[period] = on
}

async function submit() {
  if (!props.user || submitting.value || incomplete.value) return
  submitting.value = true
  error.value = null
  const analysisLimits: AnalysisLimits = {
    day: useDefault.value.day ? null : values.value.day,
    week: useDefault.value.week ? null : values.value.week,
    month: useDefault.value.month ? null : values.value.month,
  }
  try {
    await usersApi.update(props.user.id, { analysisLimits, version: props.user.version })
    emit('saved')
  } catch (e) {
    if (e instanceof ApiError && e.errorCode === 'concurrent_update') emit('stale', e)
    else error.value = errorText(e)
  } finally {
    submitting.value = false
  }
}
</script>

<template>
  <NModal :show="show" @update:show="emit('close')">
    <NCard
      :title="t('users.limits.title', { username: user?.username ?? '' })"
      closable
      style="max-width: 480px"
      @close="emit('close')"
    >
      <NSpace vertical :size="12">
        <NAlert v-if="error" type="error">{{ error }}</NAlert>
        <p class="note">{{ t('users.limits.hint') }}</p>
        <div v-for="period in periods" :key="period" class="row">
          <span class="label">{{ t(`users.limits.${period}`) }}</span>
          <NInputNumber
            v-model:value="values[period]"
            :min="0"
            :precision="0"
            :disabled="useDefault[period]"
            :aria-label="t(`users.limits.${period}`)"
          />
          <label class="default">
            <NSwitch
              :value="useDefault[period]"
              :aria-label="
                t('users.limits.useDefaultFor', { period: t(`users.limits.periodName.${period}`) })
              "
              @update:value="(on: boolean) => setDefault(period, on)"
            />
            {{ t('users.limits.useDefault') }}
          </label>
        </div>
        <NButton type="primary" :loading="submitting" :disabled="incomplete" @click="submit">
          {{ t('users.limits.submit') }}
        </NButton>
      </NSpace>
    </NCard>
  </NModal>
</template>

<style scoped>
.note {
  margin: 0;
  opacity: 0.75;
}
.row {
  display: flex;
  align-items: center;
  gap: 12px;
}
.label {
  width: 80px;
}
.default {
  display: flex;
  align-items: center;
  gap: 8px;
  white-space: nowrap;
}
</style>
