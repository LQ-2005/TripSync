<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument }>()
const { t } = useI18n()

function proposalName(id?: number): string {
  return props.doc.proposals.value.find((proposal) => proposal.id === id)?.activity.name ?? `#${id ?? '—'}`
}

function tone(id: number): string {
  const levels = props.doc.warnings.value
    .filter((warning) => warning.itemIds.includes(id))
    .map((warning) => warning.level)
  if (levels.includes('ERROR')) {
    return 'err'
  }
  if (levels.includes('WARNING')) {
    return 'warn'
  }
  return ''
}
</script>

<template>
  <div class="ts-stack">
    <h3>{{ t('plan.tableTitle') }}</h3>
    <table class="ts-dt">
      <thead>
        <tr>
          <th>{{ t('common.when') }}</th>
          <th>{{ t('common.name') }}</th>
          <th>{{ t('plan.startPlace') }}</th>
          <th>{{ t('plan.endPlace') }}</th>
          <th>{{ t('plan.conflicts') }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="item in props.doc.itinerary.value?.items ?? []" :key="item.id" :class="tone(item.id)">
          <td>{{ item.slot.start?.local }} → {{ item.slot.end?.local?.slice(11) }}</td>
          <td>{{ proposalName(item.slot.proposalId) }}</td>
          <td>{{ item.slot.start?.place }}</td>
          <td>{{ item.slot.end?.place }}</td>
          <td>
            <div v-for="warning in props.doc.warnings.value.filter((entry) => entry.itemIds.includes(item.id))" :key="warning.id">
              <span class="ts-lv" :class="warning.level">{{ t(`level.${warning.level}`) }}</span>
              {{ warning.message }}
            </div>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
