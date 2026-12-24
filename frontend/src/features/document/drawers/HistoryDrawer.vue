<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument }>()
const { t } = useI18n()

function actionLabel(action: string): string {
  const key = `drawer.action.${action}`
  const label = t(key)
  return label === key ? action : label
}

function fieldLabel(field: string): string {
  const key = `drawer.field.${field}`
  const label = t(key)
  return label === key ? field : label
}

interface ParsedChange {
  label: string
  pairs: { key: string; value: string }[]
}

function parseChange(change: string): ParsedChange | null {
  const match = /^(before|after)\s+(\{.*\})$/s.exec(change)
  if (!match) {
    return null
  }
  try {
    const object = JSON.parse(match[2]) as Record<string, unknown>
    return {
      label: match[1] === 'before' ? t('drawer.before') : t('drawer.after'),
      pairs: Object.entries(object).map(([key, value]) => ({
        key: fieldLabel(key),
        value: value === null || value === undefined ? '—' : String(value)
      }))
    }
  } catch {
    return null
  }
}

const rows = computed(() =>
  props.doc.history.value.map((entry) => ({
    entry,
    action: actionLabel(entry.action),
    changes: entry.changes.map((change) => ({ raw: change, parsed: parseChange(change) }))
  }))
)
</script>

<template>
  <div class="ts-stack">
    <p v-if="props.doc.history.value.length === 0" class="ts-sub">{{ t('drawer.noHistory') }}</p>
    <table v-else class="ts-dt">
      <thead>
        <tr>
          <th>{{ t('common.when') }}</th>
          <th>{{ t('common.who') }}</th>
          <th>{{ t('common.what') }}</th>
          <th>{{ t('common.changes') }}</th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="(row, index) in rows" :key="index">
          <td>{{ row.entry.at.slice(0, 16).replace('T', ' ') }}</td>
          <td>{{ row.entry.actor }}</td>
          <td>
            {{ row.action }}
            <div class="ts-sub">{{ row.entry.source }}</div>
          </td>
          <td>
            <template v-for="(change, position) in row.changes" :key="position">
              <div v-if="change.parsed" class="ts-sub">
                <b>{{ change.parsed.label }}</b>
                <span v-for="pair in change.parsed.pairs" :key="pair.key" class="ts-diff">
                  {{ pair.key }}: {{ pair.value }}
                </span>
              </div>
              <div v-else class="ts-sub">{{ change.raw }}</div>
            </template>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</template>
