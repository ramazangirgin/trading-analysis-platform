<script setup lang="ts">
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import {
  NAlert,
  NButton,
  NCard,
  NCheckbox,
  NCheckboxGroup,
  NDatePicker,
  NForm,
  NFormItem,
  NInput,
  NInputNumber,
  NRadioButton,
  NRadioGroup,
  NSelect,
  NSpace,
  NSwitch,
  NPopover,
  useMessage,
  type FormInst,
  type FormRules,
} from 'naive-ui'
import type { AnalysisQuota, Analyst, ModelOption, Preset } from '@/shared/api/types'
import { outputLanguageFor } from '@/shared/i18n'
import { useCatalogStore } from '@/features/catalog'
import { useLabels } from '@/shared/composables/useLabels'
import { HealthAlerts } from '@/features/health'
import {
  analysisApi,
  blockingWindow,
  QuotaNotice,
  overriddenFields,
  presetFieldsToApply,
  presetFieldsToSave,
  type ModelValues,
} from '@/features/analysis'
import { settingsApi } from '@/features/settings'
import { PERMISSIONS, useSessionStore } from '@/features/auth'

const router = useRouter()
const session = useSessionStore()
const { locale } = useI18n()
const { t, language, error: errorLabel } = useLabels()
const catalogStore = useCatalogStore()

const ANALYSTS: Analyst[] = ['MARKET', 'SOCIAL', 'NEWS', 'FUNDAMENTALS']
const LANGUAGES = ['English', 'Turkish', 'German', 'French', 'Spanish', 'Chinese', 'Japanese']

/** The latest weekday up to today: upstream rejects future dates, markets are closed at weekends. */
function lastWeekday(): number {
  const date = new Date()
  date.setHours(12, 0, 0, 0)
  while (date.getDay() === 0 || date.getDay() === 6) date.setDate(date.getDate() - 1)
  return date.getTime()
}

const form = reactive({
  ticker: '',
  tradeDate: lastWeekday() as number | null,
  assetType: 'STOCK' as 'STOCK' | 'CRYPTO',
  analysts: [...ANALYSTS] as Analyst[],
  llmProvider: null as string | null,
  deepThinkLlm: null as string | null,
  quickThinkLlm: null as string | null,
  maxDebateRounds: 1,
  maxRiskDiscussRounds: 1,
  outputLanguage: outputLanguageFor(locale.value),
  checkpointEnabled: false,
})

// Presets keep the model and analyst choices; ticker and date are picked per run.
const PRESET_FIELDS = [
  'assetType',
  'analysts',
  'llmProvider',
  'deepThinkLlm',
  'quickThinkLlm',
  'maxDebateRounds',
  'maxRiskDiscussRounds',
  'outputLanguage',
  'checkpointEnabled',
] as const
const message = useMessage()
const presets = ref<Preset[]>([])
const presetName = ref('')
const languageOptions = computed(() =>
  LANGUAGES.map((value) => ({ value, label: language(value) })),
)
const presetOptions = computed(() => presets.value.map((p) => ({ label: p.name, value: p.id })))

async function loadPresets() {
  presets.value = await settingsApi.listPresets().catch(() => [])
}

function applyPreset(id: string | null) {
  const preset = presets.value.find((p) => p.id === id)
  if (!preset) return
  Object.assign(form, presetFieldsToApply(preset.values, PRESET_FIELDS, mayOverride.value))
}

async function savePreset() {
  const name = presetName.value.trim()
  if (!name) return
  const values = presetFieldsToSave(form, PRESET_FIELDS, mayOverride.value)
  try {
    await settingsApi.createPreset(name, values)
    message.success(t('presets.saved', { name }))
    presetName.value = ''
    await loadPresets()
  } catch (e) {
    message.error(errorLabel(e))
  }
}

const formRef = ref<FormInst | null>(null)
const submitting = ref(false)
const failure = ref<unknown>(null)

const catalog = computed(() => catalogStore.catalog)
const provider = computed(
  () => catalog.value?.providers.find((p) => p.id === form.llmProvider) ?? null,
)
const providerOptions = computed(
  () => catalog.value?.providers.map((p) => ({ label: p.id, value: p.id })) ?? [],
)
const toOptions = (models: ModelOption[]) =>
  models.map((m) => ({ label: `${m.id} — ${m.label}`, value: m.id }))
const deepOptions = computed(() => toOptions(provider.value?.deepModels ?? []))
const quickOptions = computed(() => toOptions(provider.value?.quickModels ?? []))

const mayOverride = computed(() => session.can(PERMISSIONS.analysisOverrideModels))
const customModelAllowed = computed(() => mayOverride.value && !!provider.value?.customModelAllowed)
const platformDefaults = ref<ModelValues | null>(null)

function resetToDefaults() {
  if (platformDefaults.value) Object.assign(form, platformDefaults.value)
}

const quota = ref<AnalysisQuota | null>(null)
const quotaFull = computed(() => !!quota.value && blockingWindow(quota.value) !== null)

async function loadQuota() {
  quota.value = await analysisApi.getQuota().catch(() => null)
}

onMounted(async () => {
  void loadQuota()
  if (session.can(PERMISSIONS.presetRead)) void loadPresets()
  const [defaults] = await Promise.all([
    settingsApi.getAnalysisDefaults().catch((e) => {
      failure.value = e
      return null
    }),
    catalogStore.load(),
  ])
  if (defaults) {
    platformDefaults.value = {
      llmProvider: defaults.llmProvider,
      deepThinkLlm: defaults.deepThinkLlm,
      quickThinkLlm: defaults.quickThinkLlm,
      maxDebateRounds: defaults.maxDebateRounds,
      maxRiskDiscussRounds: defaults.maxRiskDiscussRounds,
    }
    resetToDefaults()
  }
})

// A different provider means different models; keep a model only if the new provider lists it.
watch(
  () => form.llmProvider,
  (next, previous) => {
    if (!previous || !provider.value) return
    const keep = (id: string | null, models: ModelOption[]) =>
      id && models.some((m) => m.id === id) ? id : (models[0]?.id ?? null)
    form.deepThinkLlm = keep(form.deepThinkLlm, provider.value.deepModels)
    form.quickThinkLlm = keep(form.quickThinkLlm, provider.value.quickModels)
  },
)

// The report language follows the UI language until the viewer picks another one (or a preset does).
watch(locale, (next, previous) => {
  if (form.outputLanguage === outputLanguageFor(previous))
    form.outputLanguage = outputLanguageFor(next)
})

// Crypto pairs are detected as they are typed, like the upstream CLI does.
watch(
  () => form.ticker,
  (ticker) => {
    if (/-(USD|USDT|EUR|TRY)$/i.test(ticker.trim())) form.assetType = 'CRYPTO'
  },
)

const rules = computed<FormRules>(() => ({
  ticker: { required: true, trigger: ['blur', 'input'], message: t('form.ticker') },
  tradeDate: { required: true, type: 'number', trigger: 'change', message: t('form.tradeDate') },
  analysts: {
    required: true,
    type: 'array',
    min: 1,
    trigger: 'change',
    message: t('form.analysts'),
  },
  llmProvider: { required: true, trigger: 'change', message: t('form.provider') },
  deepThinkLlm: { required: true, trigger: ['blur', 'change'], message: t('form.deepModel') },
  quickThinkLlm: { required: true, trigger: ['blur', 'change'], message: t('form.quickModel') },
}))

const isoDate = (millis: number) => {
  const date = new Date(millis)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

async function submit() {
  try {
    await formRef.value?.validate()
  } catch {
    return
  }
  if (form.tradeDate === null) return
  submitting.value = true
  failure.value = null
  try {
    const analysis = await analysisApi.startAnalysis({
      ticker: form.ticker.trim().toUpperCase(),
      tradeDate: isoDate(form.tradeDate),
      assetType: form.assetType,
      analysts: form.analysts,
      ...(platformDefaults.value
        ? overriddenFields(form, platformDefaults.value, mayOverride.value)
        : {}),
      outputLanguage: form.outputLanguage,
      checkpointEnabled: form.checkpointEnabled,
    })
    await router.push({ name: 'analysis', params: { id: analysis.id } })
  } catch (e) {
    failure.value = e
    void loadQuota()
  } finally {
    submitting.value = false
  }
}

// Any time today is allowed: the picker hands over the start of the day, the default is noon.
const futureDate = (millis: number) => {
  const endOfToday = new Date()
  endOfToday.setHours(23, 59, 59, 999)
  return millis > endOfToday.getTime()
}
</script>

<template>
  <NCard :title="t('form.title')" class="new-analysis">
    <NSpace vertical :size="12">
      <HealthAlerts />
      <NAlert v-if="catalogStore.error" type="warning" :title="t('form.catalogUnavailable')" />
      <div
        v-if="session.can(PERMISSIONS.presetRead) || session.can(PERMISSIONS.presetManage)"
        class="presets"
      >
        <NSelect
          v-if="session.can(PERMISSIONS.presetRead)"
          :options="presetOptions"
          :placeholder="presets.length ? t('presets.load') : t('presets.none')"
          :disabled="!presets.length"
          clearable
          @update:value="applyPreset"
        />
        <NPopover
          v-if="session.can(PERMISSIONS.presetManage)"
          trigger="click"
          placement="bottom-end"
        >
          <template #trigger>
            <NButton secondary>{{ t('presets.save') }}</NButton>
          </template>
          <NSpace>
            <NInput
              v-model:value="presetName"
              :placeholder="t('presets.name')"
              @keyup.enter="savePreset"
            />
            <NButton type="primary" :disabled="!presetName.trim()" @click="savePreset">
              {{ t('settings.save') }}
            </NButton>
          </NSpace>
        </NPopover>
      </div>
      <NForm ref="formRef" :model="form" :rules="rules" label-placement="top">
        <div class="grid">
          <NFormItem :label="t('form.ticker')" path="ticker">
            <NInput v-model:value="form.ticker" :placeholder="t('form.tickerPlaceholder')" />
          </NFormItem>
          <NFormItem :label="t('form.tradeDate')" path="tradeDate">
            <NDatePicker
              v-model:value="form.tradeDate"
              type="date"
              :is-date-disabled="futureDate"
              style="width: 100%"
            />
          </NFormItem>
          <NFormItem :label="t('form.assetType')">
            <NRadioGroup v-model:value="form.assetType">
              <NRadioButton value="STOCK">{{ t('form.stock') }}</NRadioButton>
              <NRadioButton value="CRYPTO">{{ t('form.crypto') }}</NRadioButton>
            </NRadioGroup>
          </NFormItem>
        </div>

        <NFormItem :label="t('form.analysts')" path="analysts">
          <NCheckboxGroup v-model:value="form.analysts">
            <NSpace>
              <NCheckbox v-for="analyst in ANALYSTS" :key="analyst" :value="analyst">
                {{ t(`analysts.${analyst}`) }}
              </NCheckbox>
            </NSpace>
          </NCheckboxGroup>
        </NFormItem>

        <div class="grid">
          <NFormItem :label="t('form.provider')" path="llmProvider">
            <NSelect
              v-model:value="form.llmProvider"
              :options="providerOptions"
              :loading="!catalog && !catalogStore.error"
              :disabled="!mayOverride"
              filterable
            />
          </NFormItem>
          <NFormItem :label="t('form.deepModel')" path="deepThinkLlm">
            <NSelect
              v-model:value="form.deepThinkLlm"
              :options="deepOptions"
              :disabled="!mayOverride"
              filterable
              :tag="customModelAllowed"
              :placeholder="customModelAllowed ? t('form.customModelHint') : undefined"
            />
          </NFormItem>
          <NFormItem :label="t('form.quickModel')" path="quickThinkLlm">
            <NSelect
              v-model:value="form.quickThinkLlm"
              :options="quickOptions"
              :disabled="!mayOverride"
              filterable
              :tag="customModelAllowed"
              :placeholder="customModelAllowed ? t('form.customModelHint') : undefined"
            />
          </NFormItem>
        </div>
        <p v-if="provider?.apiKeyEnv" class="hint">
          {{ t('form.noKeyHint', { env: provider.apiKeyEnv }) }}
        </p>

        <div class="grid">
          <NFormItem :label="t('form.debateRounds')">
            <NInputNumber
              v-model:value="form.maxDebateRounds"
              :min="1"
              :max="10"
              :disabled="!mayOverride"
            />
          </NFormItem>
          <NFormItem :label="t('form.riskRounds')">
            <NInputNumber
              v-model:value="form.maxRiskDiscussRounds"
              :min="1"
              :max="10"
              :disabled="!mayOverride"
            />
          </NFormItem>
          <NFormItem :label="t('form.outputLanguage')">
            <NSelect
              v-model:value="form.outputLanguage"
              :options="languageOptions"
              filterable
              tag
            />
          </NFormItem>
        </div>
        <p v-if="!mayOverride" class="hint">{{ t('form.defaultsHint') }}</p>
        <NButton v-else text type="primary" class="reset" @click="resetToDefaults">
          {{ t('form.resetToDefaults') }}
        </NButton>
        <p class="hint">{{ t('form.outputLanguageNote') }}</p>

        <NFormItem :label="t('form.checkpoint')">
          <NSwitch v-model:value="form.checkpointEnabled" />
        </NFormItem>
      </NForm>

      <NAlert v-if="failure" type="error" :title="errorLabel(failure)" />
      <QuotaNotice v-if="quota" :quota="quota" />
      <NButton
        type="primary"
        size="large"
        :loading="submitting"
        :disabled="quotaFull"
        @click="submit"
      >
        {{ t('form.submit') }}
      </NButton>
    </NSpace>
  </NCard>
</template>

<style scoped>
.new-analysis {
  max-width: 900px;
}

.grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  column-gap: 12px;
}

.presets {
  display: grid;
  grid-template-columns: minmax(0, 320px) auto;
  gap: 8px;
}

.reset {
  margin: -8px 0 16px;
  font-size: 12px;
}

.hint {
  margin: -8px 0 16px;
  font-size: 12px;
  color: var(--app-textMuted);
}
</style>
