<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import type { AnswerStatus } from '../api/types'

const props = defineProps<{ days: string[]; modelValue: Record<string, AnswerStatus | undefined> }>()
const emit = defineEmits<{ (event: 'update:modelValue', value: Record<string, AnswerStatus | undefined>): void }>()
const { t } = useI18n()

const order: (AnswerStatus | undefined)[] = ['AVAILABLE', 'MAYBE', 'UNAVAILABLE', undefined]
const lastDay = ref<string | null>(null)

const summary = computed(() => {
  const counts = { a: 0, m: 0, u: 0, n: 0 }
  for (const day of props.days) {
    const status = props.modelValue[day]
    if (status === 'AVAILABLE') counts.a++
    else if (status === 'MAYBE') counts.m++
    else if (status === 'UNAVAILABLE') counts.u++
    else counts.n++
  }
  return counts
})

function pick(day: string, event: MouseEvent): void {
  const current = props.modelValue[day]
  const next = order[(order.indexOf(current) + 1) % order.length]
  if (event.shiftKey && lastDay.value && lastDay.value !== day) {
    const from = props.days.indexOf(lastDay.value)
    const to = props.days.indexOf(day)
    if (from >= 0 && to >= 0) {
      const updated: Record<string, AnswerStatus | undefined> = { ...props.modelValue }
      for (let index = Math.min(from, to); index <= Math.max(from, to); index++) {
        updated[props.days[index]] = next
      }
      emit('update:modelValue', updated)
      lastDay.value = day
      return
    }
  }
  emit('update:modelValue', { ...props.modelValue, [day]: next })
  lastDay.value = day
}

function setAll(status: AnswerStatus | undefined): void {
  const next: Record<string, AnswerStatus | undefined> = {}
  for (const day of props.days) {
    next[day] = status
  }
  emit('update:modelValue', next)
}

function shortDay(day: string): string {
  return day.slice(5).replace('-', '/')
}
</script>

<template>
  <div class="ts-stack">
    <div class="ts-row">
      <button type="button" class="ts-btn sm" @click="setAll('AVAILABLE')">{{ t('dates.markAllAvailable') }}</button>
      <button type="button" class="ts-btn sm" @click="setAll('UNAVAILABLE')">{{ t('dates.markAllUnavailable') }}</button>
      <button type="button" class="ts-btn ghost sm" @click="setAll(undefined)">{{ t('common.none') }}</button>
    </div>
    <div style="overflow-x: auto">
      <table class="ts-heat">
        <thead>
          <tr>
            <th class="rowh"></th>
            <th v-for="day in props.days" :key="day" scope="col">{{ shortDay(day) }}</th>
          </tr>
        </thead>
        <tbody>
          <tr>
            <th class="rowh" scope="row">{{ t('dates.myReplies') }}</th>
            <td v-for="day in props.days" :key="day" :class="[props.modelValue[day] === 'AVAILABLE' ? 'G' : props.modelValue[day] === 'MAYBE' ? 'Y' : props.modelValue[day] === 'UNAVAILABLE' ? 'R' : 'N', 'pick']">
              <button
                type="button"
                style="all: unset; cursor: pointer; display: block; width: 100%; height: 100%"
                :aria-label="`${day} ${props.modelValue[day] ? t(`answer.${props.modelValue[day]}`) : t('answer.none')}`"
                @click="pick(day, $event)"
              >
                {{ props.modelValue[day] === 'AVAILABLE' ? '✓' : props.modelValue[day] === 'MAYBE' ? '?' : props.modelValue[day] === 'UNAVAILABLE' ? '✕' : '·' }}
              </button>
            </td>
          </tr>
        </tbody>
      </table>
    </div>
    <div class="ts-sub">{{ t('dates.summary', summary) }} · {{ t('dates.gridHint') }}</div>
  </div>
</template>
