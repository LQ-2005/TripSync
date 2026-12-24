<script setup lang="ts">
/** A labelled meter. The number is always printed next to the bar, never colour alone. */
const props = defineProps<{
  label: string
  value: number
  max?: number
  suffix?: string
  tone?: 'ok' | 'warn' | 'err'
}>()

const ratio = () => {
  const max = props.max ?? 100
  if (max <= 0) {
    return 0
  }
  return Math.max(0, Math.min(100, (props.value / max) * 100))
}
</script>

<template>
  <div class="ts-stack" style="gap: 3px">
    <div class="ts-row" style="justify-content: space-between">
      <span class="ts-sub">{{ props.label }}</span>
      <span class="ts-sub">{{ props.value.toFixed(1) }}{{ props.suffix ?? '' }}</span>
    </div>
    <div class="ts-bar" :class="props.tone ?? ''" role="progressbar" :aria-valuenow="props.value" :aria-valuemin="0" :aria-valuemax="props.max ?? 100">
      <i :style="{ width: `${ratio()}%` }" />
    </div>
  </div>
</template>
