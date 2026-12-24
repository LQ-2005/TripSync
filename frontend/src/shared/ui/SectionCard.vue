<script setup lang="ts">
import { computed } from 'vue'

/**
 * Collapsible block of the living document. The header always carries: state icon, title,
 * one-line summary ("what is still missing"), the revision domain it watches and at most one
 * primary action. Everything else belongs in the `more` slot.
 */
const props = defineProps<{
  id: string
  title: string
  summary: string
  status: 'done' | 'current' | 'blocked' | 'todo'
  statusLabel: string
  rev?: string
  open: boolean
  primary?: { label: string; disabled?: boolean; danger?: boolean } | null
}>()

const emit = defineEmits<{
  (event: 'toggle'): void
  (event: 'primary'): void
}>()

const icon = computed(() => (props.status === 'done' ? '✓' : props.status === 'blocked' ? '!' : ''))
const tone = computed(() =>
  props.status === 'done' ? 'ok' : props.status === 'blocked' ? 'err' : props.status === 'current' ? '' : 'mute'
)
</script>

<template>
  <section :id="`sec-${id}`" class="ts-sec" :class="[status, { closed: !open }]">
    <div
      class="ts-sec-h"
      role="button"
      tabindex="0"
      :aria-expanded="open"
      @click="emit('toggle')"
      @keydown.enter.prevent="emit('toggle')"
      @keydown.space.prevent="emit('toggle')"
    >
      <span class="ts-sec-ic" aria-hidden="true">{{ icon }}</span>
      <span class="ts-sec-tt">
        <b>{{ title }}</b>
        <span class="ts-badge" :class="tone">{{ icon }} {{ statusLabel }}</span>
        <span class="ts-sec-sum">{{ summary }}</span>
      </span>
      <span v-if="rev" class="ts-sec-rev" :title="`rev ${rev}`">rev {{ rev }}</span>
      <button
        v-if="primary"
        type="button"
        class="ts-btn sm"
        :class="primary.danger ? 'err' : 'go'"
        :disabled="primary.disabled"
        @click.stop="emit('primary')"
      >
        {{ primary.label }}
      </button>
      <span class="ts-sec-chev" aria-hidden="true">▾</span>
    </div>
    <div v-show="open" class="ts-sec-b">
      <slot />
      <div v-if="$slots.more" class="ts-more">
        <slot name="more" />
      </div>
    </div>
  </section>
</template>
