<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import TripCalendar, { type CalendarEvent } from '../../../shared/ui/TripCalendar.vue'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument }>()
const { t } = useI18n()

const events = computed<CalendarEvent[]>(() =>
  (props.doc.itinerary.value?.items ?? []).map((item) => {
    const warnings = props.doc.warnings.value.filter((warning) => warning.itemIds.includes(item.id))
    const level = warnings.some((warning) => warning.level === 'ERROR')
      ? 'ERROR'
      : warnings.some((warning) => warning.level === 'WARNING')
        ? 'WARNING'
        : warnings.length > 0
          ? 'SUGGESTION'
          : undefined
    return {
      id: String(item.id),
      title:
        props.doc.proposals.value.find((proposal) => proposal.id === item.slot.proposalId)?.activity.name ??
        `#${item.slot.proposalId ?? '—'}`,
      start: item.slot.start?.local ?? '',
      end: item.slot.end?.local ?? '',
      level
    }
  })
)

const initialDate = computed(() => props.doc.itinerary.value?.days[0] ?? props.doc.trip.value?.start)
</script>

<template>
  <div class="ts-stack">
    <div class="ts-cal-legend">
      <span><i />{{ t('calendar.normal') }}</span>
      <span><i class="warn" />{{ t('level.WARNING') }}</span>
      <span><i class="err" />{{ t('level.ERROR') }}</span>
      <span class="ts-push">{{ t('plan.calendarNote') }}</span>
    </div>
    <TripCalendar :events="events" :initial-date="initialDate" :today-label="t('doc.today')" />
  </div>
</template>
