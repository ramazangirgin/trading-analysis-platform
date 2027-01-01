<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import {
  NAlert,
  NButton,
  NCard,
  NCollapse,
  NCollapseItem,
  NDescriptions,
  NDescriptionsItem,
  NEmpty,
  NModal,
  NPopconfirm,
  NSelect,
  NSpace,
  NStatistic,
  NTabPane,
  NTabs,
  NTag,
  NTooltip,
  useMessage,
} from 'naive-ui'
import {
  ACTIVE_STATUSES,
  AgentPipeline,
  analysisApi,
  RunLog,
  useRunStream,
  visibilityControl,
} from '@/features/analysis'
import { PERMISSIONS, useSessionStore } from '@/features/auth'
import { ApiError } from '@/shared/api/error'
import type { Analysis, AnalysisReport, Visibility } from '@/shared/api/types'
import { MarkdownView, PriceChart, reportLanguage, reportsApi, SECTIONS } from '@/features/reports'
import { localeForLanguage, outputLanguageFor } from '@/shared/i18n'
import { useLabels } from '@/shared/composables/useLabels'
import { usePolling } from '@/shared/composables/usePolling'
import DisclaimerNotice from '@/shared/ui/DisclaimerNotice.vue'
import RatingTag from '@/shared/ui/RatingTag.vue'
import StatusTag from '@/shared/ui/StatusTag.vue'

// ECharts is loaded only when the reports tab shows a chart.

const route = useRoute()
const router = useRouter()
const session = useSessionStore()
const {
  t,
  language,
  error: errorLabel,
  errorCode,
  dateTime,
  startTime,
  duration,
  integer,
  usd,
} = useLabels()
const { locale } = useI18n()
const message = useMessage()

const id = computed(() => String(route.params.id))
const analysis = ref<Analysis | null>(null)
const failure = ref<unknown>(null)
const acting = ref(false)
const report = ref<AnalysisReport | null>(null)
const { view, connected, ended } = useRunStream(id)

// Runs without events (imported, or older than their event log) are shown from their report files.
const DEBATE_ORDER = {
  investment: ['bull', 'bear', 'research_judge'],
  risk: ['aggressive', 'conservative', 'neutral', 'risk_judge'],
} as const
const sectionText = (key: string): string | undefined =>
  view.sections[key] ?? report.value?.sections[key]
const reportDebates = computed(() => {
  const debates = report.value?.debates ?? {}
  const turns = (speakers: readonly string[]) =>
    speakers.flatMap((speaker) => {
      const content = debates[speaker]
      return content ? [{ speaker, content }] : []
    })
  return { investment: turns(DEBATE_ORDER.investment), risk: turns(DEBATE_ORDER.risk) }
})

async function loadReportIfNeeded() {
  if (!analysis.value || active.value || report.value || Object.keys(view.sections).length) return
  report.value = await reportsApi.getReport(id.value).catch(() => null)
}

const active = computed(() => !!analysis.value && ACTIVE_STATUSES.includes(analysis.value.status))
const rating = computed(() => analysis.value?.rating ?? view.decision?.rating ?? null)
const sections = computed(() => SECTIONS.filter((key) => sectionText(key)))
// Reports stay in the run's language whatever the UI shows (KI-1); the header says which one.
const outputLanguage = computed(() =>
  analysis.value
    ? reportLanguage(
        analysis.value.spec.outputLanguage,
        analysis.value.source,
        sectionText('final_trade_decision') ?? analysis.value.decision ?? undefined,
      )
    : null,
)
const reportLocale = computed(() => localeForLanguage(outputLanguage.value ?? ''))
const languageDiffers = computed(
  () => !!outputLanguage.value && outputLanguage.value !== outputLanguageFor(locale.value),
)
const feed = computed(() => [...view.feed].reverse())
const debates = computed(() => ({
  investment: view.debates.filter((turn) => turn.debate === 'investment'),
  risk: view.debates.filter((turn) => turn.debate === 'risk'),
}))
const stats = computed(() => {
  const s = analysis.value?.stats
  const live = view.stats
  return {
    llmCalls: live?.llmCalls ?? s?.llmCalls ?? null,
    toolCalls: live?.toolCalls ?? s?.toolCalls ?? null,
    tokensIn: live?.tokensIn ?? s?.tokensIn ?? null,
    tokensOut: live?.tokensOut ?? s?.tokensOut ?? null,
    costUsd: live?.costUsd ?? s?.costUsd ?? null,
    elapsedMs: live?.elapsedS != null ? live.elapsedS * 1000 : (s?.elapsedMs ?? null),
  }
})

async function refresh() {
  try {
    analysis.value = await analysisApi.getAnalysis(id.value)
    failure.value = null
    await loadReportIfNeeded()
  } catch (e) {
    failure.value = e
  }
}

usePolling(refresh, () => active.value)
watch(ended, (isEnded) => isEnded && refresh())
watch(id, () => {
  report.value = null
  void refresh()
})

async function stop() {
  acting.value = true
  try {
    analysis.value = await analysisApi.stopAnalysis(id.value)
  } catch (e) {
    failure.value = e
  } finally {
    acting.value = false
  }
}

const control = computed(() =>
  analysis.value ? visibilityControl(analysis.value) : ({ kind: 'none' } as const),
)
const visibilityOptions = computed(() =>
  control.value.kind === 'select'
    ? control.value.options.map((option) => ({
        value: option.value,
        label: t(`detail.visibility.${option.value}`),
        disabled: option.disabled && option.value !== analysis.value?.visibility,
      }))
    : [],
)
const visibilityBlockedUntilCompleted = computed(
  () =>
    control.value.kind === 'select' &&
    control.value.options.some((option) => option.disabledReason === 'notCompleted'),
)
const sharedBy = computed(() => {
  const owner = analysis.value?.owner
  return analysis.value?.visibility !== 'PRIVATE' && owner && owner.id !== session.user?.id
    ? owner.username
    : null
})

const CONFIRMED: Partial<Record<Visibility, string>> = {
  PUBLIC: 'detail.publicConfirm',
  PARTIAL: 'detail.partialConfirm',
}
const pendingVisibility = ref<Visibility | null>(null)

function chooseVisibility(visibility: Visibility) {
  if (visibility === analysis.value?.visibility) return
  if (CONFIRMED[visibility]) pendingVisibility.value = visibility
  else void changeVisibility(visibility)
}

async function confirmVisibility() {
  const visibility = pendingVisibility.value
  pendingVisibility.value = null
  if (visibility) await changeVisibility(visibility)
}

async function changeVisibility(visibility: Visibility) {
  if (!analysis.value) return
  acting.value = true
  try {
    analysis.value = await analysisApi.changeVisibility(id.value, {
      visibility,
      version: analysis.value.version,
    })
    failure.value = null
  } catch (e) {
    if (e instanceof ApiError && e.errorCode === 'concurrent_update') {
      await refresh()
      message.warning(t('detail.visibilityConflict'))
    } else {
      failure.value = e
    }
  } finally {
    acting.value = false
  }
}

async function rerun() {
  acting.value = true
  try {
    const next = await analysisApi.rerunAnalysis(id.value)
    await router.push({ name: 'analysis', params: { id: next.id } })
  } catch (e) {
    failure.value = e
  } finally {
    acting.value = false
  }
}
</script>

<template>
  <NSpace vertical :size="12" :wrap-item="false">
    <NAlert v-if="failure" type="error" :title="errorLabel(failure)" />

    <NCard v-if="analysis">
      <template #header>
        <NSpace align="center" :wrap="true">
          <span class="title">{{ analysis.spec.ticker }}</span>
          <span class="subtitle">{{ analysis.spec.tradeDate }}</span>
          <span class="subtitle subtitle--small">{{
            t('runs.startedAt', { time: startTime(analysis) })
          }}</span>
          <StatusTag :status="analysis.status" />
          <RatingTag :rating="rating" size="medium" />
          <NTag v-if="analysis.visibility !== 'PRIVATE'" size="small" type="info" :bordered="false">
            {{ analysis.visibility === 'PARTIAL' ? t('runs.partial') : t('runs.public') }}
          </NTag>
          <span v-if="sharedBy" class="subtitle subtitle--small">{{
            t('detail.sharedBy', { username: sharedBy })
          }}</span>
          <NTooltip v-if="outputLanguage">
            <template #trigger>
              <NTag size="small" :bordered="false" :type="languageDiffers ? 'info' : 'default'">
                {{ t('detail.reportLanguage', { language: language(outputLanguage) }) }}
              </NTag>
            </template>
            {{ t('detail.reportLanguageNote') }}
          </NTooltip>
        </NSpace>
      </template>
      <template #header-extra>
        <NSpace align="center">
          <NTooltip v-if="control.kind === 'select'" :disabled="!visibilityBlockedUntilCompleted">
            <template #trigger>
              <NSelect
                :value="analysis.visibility"
                :options="visibilityOptions"
                :disabled="acting"
                :loading="acting"
                style="width: 260px"
                @update:value="chooseVisibility"
              />
            </template>
            {{ t('detail.notCompletedNote') }}
          </NTooltip>
        </NSpace>
        <NModal
          :show="pendingVisibility !== null"
          preset="dialog"
          :title="pendingVisibility ? t(`detail.visibility.${pendingVisibility}`) : ''"
          :content="pendingVisibility ? t(CONFIRMED[pendingVisibility] ?? '') : ''"
          :positive-text="t('common.confirm')"
          :negative-text="t('common.cancel')"
          @positive-click="confirmVisibility"
          @negative-click="pendingVisibility = null"
          @close="pendingVisibility = null"
          @mask-click="pendingVisibility = null"
        />
        <NSpace v-if="analysis.canManage && session.can(PERMISSIONS.analysisRun)">
          <NPopconfirm v-if="active" @positive-click="stop">
            <template #trigger>
              <NButton type="error" secondary :loading="acting">{{ t('detail.stop') }}</NButton>
            </template>
            {{ t('detail.stopConfirm') }}
          </NPopconfirm>
          <NButton
            v-else-if="analysis.source === 'PLATFORM'"
            secondary
            :loading="acting"
            @click="rerun"
            >{{ t('detail.rerun') }}</NButton
          >
        </NSpace>
      </template>

      <NSpace vertical :size="12" :wrap-item="false">
        <NAlert
          v-if="analysis.status === 'FAILED'"
          type="error"
          :title="`${t('detail.failed')}: ${errorCode(analysis.errorCode, null)}`"
        >
          {{ analysis.errorMessage }}
        </NAlert>
        <NAlert
          v-if="active && !connected && !ended"
          type="warning"
          :title="t('detail.reconnecting')"
        />
        <NAlert v-if="analysis.source === 'EXTERNAL'" type="info" :show-icon="false">
          {{ t('detail.importedNote') }}
        </NAlert>
        <AgentPipeline v-if="Object.keys(view.agents).length" :agents="view.agents" />
      </NSpace>
    </NCard>

    <NCard
      v-if="sectionText('final_trade_decision') || analysis?.decision"
      :title="t('detail.decision')"
    >
      <MarkdownView
        :language="outputLanguage"
        :source="sectionText('final_trade_decision') ?? analysis?.decision ?? ''"
      />
    </NCard>

    <NCard>
      <NTabs type="line" animated>
        <NTabPane name="feed" :tab="t('detail.feed')">
          <NEmpty
            v-if="!feed.length"
            :description="active ? t('detail.waiting') : t('detail.noFeed')"
          />
          <ol v-else class="feed">
            <li v-for="item in feed" :key="item.seq" class="feed__item">
              <div class="feed__meta">
                <NTag
                  size="tiny"
                  :bordered="false"
                  :type="item.level === 'ERROR' || item.level === 'WARNING' ? 'warning' : 'default'"
                >
                  {{ item.kind }}
                </NTag>
                <strong>{{ item.title }}</strong>
                <span class="feed__time">{{ dateTime(item.timestamp) }}</span>
              </div>
              <pre class="feed__text">{{ item.text }}</pre>
            </li>
          </ol>
        </NTabPane>

        <NTabPane name="reports" :tab="t('detail.reports')">
          <NEmpty v-if="!sections.length" :description="t('detail.noReports')" />
          <NCollapse v-else :default-expanded-names="sections.slice(0, 1)">
            <NCollapseItem
              v-for="key in sections"
              :key="key"
              :name="key"
              :title="t(`sections.${key}`)"
            >
              <PriceChart v-if="key === 'market_report'" :analysis-id="id" />
              <MarkdownView :language="outputLanguage" :source="sectionText(key) ?? ''" charts />
            </NCollapseItem>
          </NCollapse>
          <DisclaimerNotice v-if="sections.length && outputLanguage" :locale="reportLocale" />
        </NTabPane>

        <NTabPane name="debates" :tab="t('detail.debates')">
          <NEmpty
            v-if="
              !view.debates.length && !reportDebates.investment.length && !reportDebates.risk.length
            "
            :description="t('detail.noDebates')"
          />
          <template v-if="!view.debates.length">
            <template v-for="kind in ['investment', 'risk'] as const" :key="`report-${kind}`">
              <section v-if="reportDebates[kind].length" class="debate">
                <h3>
                  {{ t(kind === 'investment' ? 'detail.investmentDebate' : 'detail.riskDebate') }}
                </h3>
                <article
                  v-for="turn in reportDebates[kind]"
                  :key="turn.speaker"
                  :class="['debate__turn', `debate__turn--${turn.speaker}`]"
                >
                  <header class="debate__speaker">{{ t(`speakers.${turn.speaker}`) }}</header>
                  <MarkdownView :language="outputLanguage" :source="turn.content" />
                </article>
              </section>
            </template>
          </template>
          <template v-for="kind in ['investment', 'risk'] as const" :key="kind">
            <section v-if="debates[kind].length" class="debate">
              <h3>
                {{ t(kind === 'investment' ? 'detail.investmentDebate' : 'detail.riskDebate') }}
              </h3>
              <article
                v-for="turn in debates[kind]"
                :key="turn.seq"
                :class="['debate__turn', `debate__turn--${turn.speaker}`]"
              >
                <header class="debate__speaker">
                  {{ t(`speakers.${turn.speaker}`) }}
                  <span v-if="turn.round" class="feed__time">{{
                    t('detail.round', { round: turn.round })
                  }}</span>
                </header>
                <MarkdownView :language="outputLanguage" :source="turn.content" />
              </article>
            </section>
          </template>
          <DisclaimerNotice
            v-if="
              outputLanguage &&
              (view.debates.length || reportDebates.investment.length || reportDebates.risk.length)
            "
            :locale="reportLocale"
          />
        </NTabPane>

        <NTabPane
          v-if="analysis?.canManage"
          name="logs"
          :tab="t('detail.logs')"
          display-directive="show:lazy"
        >
          <RunLog :analysis-id="id" :live="active" />
        </NTabPane>

        <NTabPane name="stats" :tab="t('detail.stats')">
          <div class="stats">
            <NStatistic :label="t('detail.llmCalls')" :value="integer(stats.llmCalls)" />
            <NStatistic :label="t('detail.toolCalls')" :value="integer(stats.toolCalls)" />
            <NStatistic :label="t('detail.tokensIn')" :value="integer(stats.tokensIn)" />
            <NStatistic :label="t('detail.tokensOut')" :value="integer(stats.tokensOut)" />
            <NStatistic :label="t('detail.cost')" :value="usd(stats.costUsd)" />
            <NStatistic :label="t('detail.elapsed')" :value="duration(stats.elapsedMs)" />
          </div>
          <NDescriptions
            v-if="analysis"
            :title="t('detail.spec')"
            :column="2"
            label-placement="left"
            bordered
            size="small"
            class="spec"
          >
            <NDescriptionsItem :label="t('form.provider')">{{
              analysis.spec.llmProvider
            }}</NDescriptionsItem>
            <NDescriptionsItem :label="t('form.deepModel')">{{
              analysis.spec.deepThinkLlm
            }}</NDescriptionsItem>
            <NDescriptionsItem :label="t('form.quickModel')">{{
              analysis.spec.quickThinkLlm
            }}</NDescriptionsItem>
            <NDescriptionsItem :label="t('form.analysts')">
              {{ analysis.spec.analysts.map((a) => t(`analysts.${a}`)).join(', ') }}
            </NDescriptionsItem>
            <NDescriptionsItem :label="t('form.debateRounds')">{{
              analysis.spec.maxDebateRounds
            }}</NDescriptionsItem>
            <NDescriptionsItem :label="t('form.riskRounds')">{{
              analysis.spec.maxRiskDiscussRounds
            }}</NDescriptionsItem>
            <NDescriptionsItem :label="t('form.outputLanguage')">{{
              language(outputLanguage ?? analysis.spec.outputLanguage)
            }}</NDescriptionsItem>
            <NDescriptionsItem :label="t('runs.created')">{{
              startTime(analysis)
            }}</NDescriptionsItem>
          </NDescriptions>
        </NTabPane>
      </NTabs>
    </NCard>
  </NSpace>
</template>

<style scoped>
.title {
  font-size: 22px;
  font-weight: 700;
}

.subtitle {
  color: var(--app-textMuted);
}

.subtitle--small {
  font-size: 13px;
}

.feed {
  list-style: none;
  margin: 0;
  padding: 0;
  max-height: 560px;
  overflow-y: auto;
}

.feed__item {
  padding: 8px 0;
  border-bottom: 1px solid var(--app-border);
}

.feed__meta {
  display: flex;
  gap: 8px;
  align-items: center;
  flex-wrap: wrap;
}

.feed__time {
  font-size: 12px;
  color: var(--app-textMuted);
  margin-left: 8px;
}

.feed__text {
  margin: 4px 0 0;
  white-space: pre-wrap;
  overflow-wrap: anywhere;
  font-size: 13px;
  max-height: 240px;
  overflow-y: auto;
}

.debate h3 {
  margin: 16px 0 8px;
}

.debate__turn {
  border-left: 3px solid var(--app-border);
  padding: 4px 12px;
  margin-bottom: 8px;
}

.debate__turn--bull,
.debate__turn--aggressive {
  border-left-color: var(--app-up);
}

.debate__turn--bear,
.debate__turn--conservative {
  border-left-color: var(--app-down);
}

.debate__turn--judge,
.debate__turn--research_judge,
.debate__turn--risk_judge {
  border-left-color: var(--app-accent);
}

.debate__speaker {
  font-weight: 600;
}

.stats {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(140px, 1fr));
  gap: 12px;
  margin-bottom: 16px;
  font-variant-numeric: tabular-nums;
}

.spec {
  overflow-x: auto;
}
</style>
