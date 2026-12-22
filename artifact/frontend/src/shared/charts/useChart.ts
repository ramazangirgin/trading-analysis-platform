import { computed, onBeforeUnmount, watch, type Ref } from 'vue'
import { useResizeObserver } from '@vueuse/core'
import { chartPalette } from '@/shared/theme/chartPalette'
import { fontFamily } from '@/shared/theme/tokens'
import { useAppPalette } from '@/shared/theme/useAppPalette'
import { type ChartOption, createChart, type ECharts } from './echarts'

/** Colours and recessive chrome for a chart, from the app palette and the OS dark mode. */
export function useChartTheme() {
  const { isDark, palette } = useAppPalette()
  return computed(() => {
    const p = palette.value
    return {
      series: isDark.value ? chartPalette.dark : chartPalette.light,
      up: p.up,
      down: p.down,
      panel: p.panel,
      border: p.border,
      textMuted: p.textMuted,
      font: fontFamily,
      text: p.text,
      muted: p.textMuted,
      disabled: p.textMuted,
      divider: p.border,
      surface: p.panel,
      popover: p.panel,
      strong: p.text,
      splitLine: { type: 'dashed' as const, width: 1, color: p.border },
    }
  })
}

/**
 * Keeps an ECharts instance on `el` at the latest option and the element's size. The instance is
 * created once the element exists, so a chart can sit behind a `v-if` until its data arrives
 * (created on a hidden element, ECharts would lay out at zero size).
 */
export function useChart(el: Ref<HTMLElement | null>, option: Ref<ChartOption>) {
  let chart: ECharts | null = null
  watch(
    [el, option],
    ([element, next]) => {
      if (!element) return
      if (!chart) {
        chart = createChart(element)
        chart.setOption(next)
      } else {
        chart.setOption(next, { notMerge: true })
      }
    },
    { immediate: true, flush: 'post' },
  )
  useResizeObserver(el, () => chart?.resize())
  onBeforeUnmount(() => chart?.dispose())
}
