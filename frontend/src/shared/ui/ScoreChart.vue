<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, watch } from 'vue'
import * as echarts from 'echarts/core'
import { BarChart } from 'echarts/charts'
import { GridComponent, TooltipComponent } from 'echarts/components'
import { CanvasRenderer } from 'echarts/renderers'
import { useUi } from '../../app/stores/ui'

echarts.use([BarChart, GridComponent, TooltipComponent, CanvasRenderer])

const props = defineProps<{ labels: string[]; scores: number[]; turnouts?: number[] }>()
const ui = useUi()
const host = ref<HTMLDivElement | null>(null)
let chart: echarts.ECharts | null = null
let observer: ResizeObserver | null = null
let lastSize = ''

function token(name: string, fallback: string): string {
  const value = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
  return value || fallback
}

/** The chart lives inside a collapsible section: only initialise it once it has a real size. */
function ensureChart(): boolean {
  const element = host.value
  if (!element) {
    return false
  }
  const rect = element.getBoundingClientRect()
  if (rect.width === 0 || rect.height === 0) {
    return false
  }
  if (!chart) {
    chart = echarts.init(element)
  }
  return true
}

function draw(): void {
  if (!ensureChart()) {
    return
  }
  chart!.setOption({
    grid: { left: 8, right: 8, top: 18, bottom: 24, containLabel: true },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: props.labels,
      axisLabel: { color: token('--ts-muted', '#5a7083'), fontSize: 11, interval: 0, rotate: props.labels.length > 6 ? 30 : 0 },
      axisLine: { lineStyle: { color: token('--ts-line', '#dde5ea') } }
    },
    yAxis: {
      type: 'value',
      max: 100,
      splitLine: { lineStyle: { color: token('--ts-line-2', '#eef2f5') } },
      axisLabel: { color: token('--ts-muted', '#5a7083'), fontSize: 11 }
    },
    series: [
      {
        name: 'score',
        type: 'bar',
        barMaxWidth: 26,
        data: props.scores.map((score) => (Number.isFinite(score) ? score : 0)),
        itemStyle: { color: token('--ts-teal', '#006c65'), borderRadius: [4, 4, 0, 0] }
      }
    ]
  })
  chart!.resize()
  const element = host.value
  if (element) {
    const rect = element.getBoundingClientRect()
    lastSize = `${Math.round(rect.width)}x${Math.round(rect.height)}`
  }
}

function onResize(): void {
  if (!chart) {
    draw()
    return
  }
  chart.resize()
}

onMounted(() => {
  draw()
  if (host.value && typeof ResizeObserver !== 'undefined') {
    observer = new ResizeObserver(() => {
      // Fires when the section expands or the right panel width changes the available space.
      const element = host.value
      if (!element) {
        return
      }
      const rect = element.getBoundingClientRect()
      if (rect.width === 0 || rect.height === 0) {
        return
      }
      const size = `${Math.round(rect.width)}x${Math.round(rect.height)}`
      if (!chart) {
        draw()
      } else if (size !== lastSize) {
        lastSize = size
        chart.resize()
      }
    })
    observer.observe(host.value)
  }
  window.addEventListener('resize', onResize)
})
watch(() => [props.labels, props.scores], draw, { deep: true })
watch(
  () => ui.theme,
  () => {
    chart?.dispose()
    chart = null
    lastSize = ''
    draw()
  }
)
onBeforeUnmount(() => {
  window.removeEventListener('resize', onResize)
  observer?.disconnect()
  observer = null
  chart?.dispose()
  chart = null
})
</script>

<template>
  <div ref="host" class="ts-chart" role="img" :aria-label="props.labels.join(', ')" />
</template>
