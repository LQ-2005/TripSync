<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { Warning } from '../api/types'
import { warningText } from '../warnings'

/**
 * The three validation levels, always shown as text plus colour plus a level tag.
 * When `acknowledge` is true the WARNING rows become checkboxes bound to the model.
 */
const props = defineProps<{
  warnings: Warning[]
  acknowledge?: boolean
  modelValue?: string[]
}>()

const emit = defineEmits<{ (event: 'update:modelValue', value: string[]): void }>()
const { t } = useI18n()

function toggle(id: string, checked: boolean): void {
  const next = new Set(props.modelValue ?? [])
  if (checked) {
    next.add(id)
  } else {
    next.delete(id)
  }
  emit('update:modelValue', [...next])
}
</script>

<template>
  <div v-if="props.warnings.length === 0" class="ts-sub">{{ t('plan.noConflict') }}</div>
  <div v-else class="ts-stack">
    <div v-for="warning in props.warnings" :key="warning.id" class="ts-issue" :class="warning.level">
      <span class="ts-lv" :class="warning.level">{{ t(`level.${warning.level}`) }}</span>
      <span class="ts-issue-body">
        <span>{{ warningText(warning, t) }}</span>
        <span class="ts-issue-code">{{ warning.id }}</span>
        <label v-if="props.acknowledge && warning.level === 'WARNING'" class="ts-check" style="margin-top: 4px">
          <input
            type="checkbox"
            :checked="(props.modelValue ?? []).includes(warning.id)"
            @change="toggle(warning.id, ($event.target as HTMLInputElement).checked)"
          />
          <span>{{ t('plan.acknowledge') }}</span>
        </label>
      </span>
    </div>
  </div>
</template>
