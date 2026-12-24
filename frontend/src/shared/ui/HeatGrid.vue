<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { AnswerStatus } from '../api/types'

export interface HeatRow {
  id: number
  name: string
  answers: Record<string, AnswerStatus | undefined>
}

/**
 * Members × days grid. Every cell carries a letter as well as a colour, so the state is
 * readable without colour vision; cells inside the recommended window get an underline.
 */
const props = defineProps<{ days: string[]; rows: HeatRow[]; windowDays?: string[] }>()
const { t } = useI18n()

const windowSet = computed(() => new Set(props.windowDays ?? []))

function cellClass(status: AnswerStatus | undefined, day: string): string[] {
  const classes = [status === 'AVAILABLE' ? 'G' : status === 'MAYBE' ? 'Y' : status === 'UNAVAILABLE' ? 'R' : 'N']
  if (windowSet.value.has(day)) {
    classes.push('win')
  }
  return classes
}

function letter(status: AnswerStatus | undefined): string {
  return status === 'AVAILABLE' ? '✓' : status === 'MAYBE' ? '?' : status === 'UNAVAILABLE' ? '✕' : '·'
}

function label(status: AnswerStatus | undefined): string {
  return status ? t(`answer.${status}`) : t('answer.none')
}

function shortDay(day: string): string {
  return day.slice(5).replace('-', '/')
}
</script>

<template>
  <div style="overflow-x: auto">
    <table class="ts-heat">
      <thead>
        <tr>
          <th class="rowh"></th>
          <th v-for="day in props.days" :key="day" scope="col">{{ shortDay(day) }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="row in props.rows" :key="row.id">
          <th class="rowh" scope="row">{{ row.name }}</th>
          <td
            v-for="day in props.days"
            :key="day"
            :class="cellClass(row.answers[day], day)"
            :title="`${row.name} · ${day} · ${label(row.answers[day])}`"
          >
            {{ letter(row.answers[day]) }}
          </td>
        </tr>
      </tbody>
    </table>
    <div class="ts-heat lg" style="margin-top: 6px">
      ✓ {{ t('answer.AVAILABLE') }} · ? {{ t('answer.MAYBE') }} · ✕ {{ t('answer.UNAVAILABLE') }} · ·
      {{ t('answer.none') }}
    </div>
  </div>
</template>
