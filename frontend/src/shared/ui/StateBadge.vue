<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { TripState } from '../api/types'

const props = defineProps<{ state: TripState; expired?: boolean; suspended?: boolean }>()
const { t } = useI18n()

const tone: Record<TripState, string> = {
  COLLECTING: 'info',
  SCHEDULING: 'amber',
  PUBLISHED: 'ok',
  ONGOING: 'ok',
  COMPLETED: 'mute',
  CANCELLED: 'err'
}
</script>

<template>
  <span class="ts-badge" :class="tone[props.state]">{{ t(`state.${props.state}`) }}</span>
  <span v-if="props.expired" class="ts-badge err">{{ t('state.expired') }}</span>
  <span v-if="props.suspended" class="ts-badge err">{{ t('state.suspended') }}</span>
</template>
