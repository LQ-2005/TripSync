<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'

export interface MapPoint {
  id: string
  label: string
  day: number
  level?: 'ERROR' | 'WARNING' | 'SUGGESTION'
}

/**
 * Schematic stand-in for the map lens. Real places, routes and travel times belong to M11;
 * until then the pins only show the order of the itinerary, never a real geography.
 */
const props = defineProps<{ points: MapPoint[] }>()
const { t } = useI18n()

function position(index: number): { x: number; y: number } {
  const columns = 4
  const column = index % columns
  const row = Math.floor(index / columns)
  return {
    x: 14 + column * 24 + ((index * 7) % 9),
    y: 20 + ((row * 34 + (index * 13) % 20) % 70)
  }
}

const placed = computed(() =>
  props.points.map((point, index) => ({
    ...point,
    ...position(index),
    tone: point.day % 3 === 1 ? '' : point.day % 3 === 2 ? 'd2' : 'd3'
  }))
)

const lines = computed(() => {
  const segments: { x1: number; y1: number; x2: number; y2: number }[] = []
  for (let index = 1; index < placed.value.length; index += 1) {
    const from = placed.value[index - 1]
    const to = placed.value[index]
    segments.push({ x1: from.x, y1: from.y, x2: to.x, y2: to.y })
  }
  return segments
})
</script>

<template>
  <div class="ts-mapwrap">
    <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true">
      <line
        v-for="(line, index) in lines"
        :key="index"
        :x1="line.x1"
        :y1="line.y1"
        :x2="line.x2"
        :y2="line.y2"
        stroke="var(--ts-teal)"
        stroke-width="0.6"
        stroke-dasharray="1.5 1.5"
      />
    </svg>
    <div
      v-for="point in placed"
      :key="point.id"
      class="ts-pin"
      :class="[point.tone, point.level === 'ERROR' ? 'err' : '']"
      :style="{ left: `${point.x}%`, top: `${point.y}%` }"
    >
      <b>{{ point.day }}</b>
      <span>{{ point.label }}</span>
    </div>
    <div class="ts-maplegend">{{ t('plan.mapPlaceholder') }}</div>
  </div>
</template>
