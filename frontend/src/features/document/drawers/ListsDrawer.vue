<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import ToneBadge from '../../../shared/ui/ToneBadge.vue'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument }>()
const { t } = useI18n()

function proposalName(id?: number): string {
  return props.doc.proposals.value.find((proposal) => proposal.id === id)?.activity.name ?? `#${id ?? '—'}`
}
</script>

<template>
  <div class="ts-stack">
    <h3>{{ t('drawer.allProposals') }}</h3>
    <table class="ts-dt">
      <thead>
        <tr>
          <th>{{ t('common.name') }}</th>
          <th>{{ t('ideas.score') }}</th>
          <th>{{ t('ideas.turnout') }}</th>
          <th>{{ t('common.version') }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="proposal in props.doc.proposals.value" :key="proposal.id">
          <td>
            {{ proposal.activity.name }}
            <div class="ts-sub">{{ t(`category.${proposal.activity.category}`) }} · {{ proposal.activity.location }}</div>
          </td>
          <td>{{ props.doc.votes.value[proposal.id]?.score?.toFixed(1) ?? '—' }}</td>
          <td>{{ Math.round((props.doc.votes.value[proposal.id]?.turnout ?? 0) * 100) }}%</td>
          <td>
            v{{ proposal.version }}
            <ToneBadge v-if="props.doc.votes.value[proposal.id]" :value="props.doc.votes.value[proposal.id].grade" />
          </td>
        </tr>
      </tbody>
    </table>

    <h3>{{ t('drawer.allItems') }}</h3>
    <table class="ts-dt">
      <thead>
        <tr>
          <th>{{ t('common.when') }}</th>
          <th>{{ t('common.name') }}</th>
          <th>{{ t('common.version') }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="item in props.doc.itinerary.value?.items ?? []" :key="item.id">
          <td>{{ item.slot.start?.local }} → {{ item.slot.end?.local?.slice(11) }}</td>
          <td>
            {{ proposalName(item.slot.proposalId) }}
            <div class="ts-sub">{{ item.slot.start?.place }} → {{ item.slot.end?.place }}</div>
          </td>
          <td>v{{ item.version }}</td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
