<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { Grade, WarningLevel, WindowGrade } from '../api/types'

const props = defineProps<{ value: Grade | WindowGrade | WarningLevel }>()
const { t } = useI18n()

const tone: Record<string, string> = {
  HIGH: 'ok',
  RECOMMENDED: 'ok',
  DISCUSS: 'warn',
  LOW: 'mute',
  WAITING: 'mute',
  PERFECT: 'ok',
  FLEXIBLE: 'amber',
  PARTIAL: 'warn',
  UNAVAILABLE: 'err',
  ERROR: 'err',
  WARNING: 'warn',
  SUGGESTION: 'info'
}

const key = (value: string): string =>
  value === 'ERROR' || value === 'WARNING' || value === 'SUGGESTION' ? `level.${value}` : `grade.${value}`
</script>

<template>
  <span class="ts-badge" :class="tone[props.value] ?? 'mute'">{{ t(key(props.value)) }}</span>
</template>
