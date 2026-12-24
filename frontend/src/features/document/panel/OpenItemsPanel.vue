<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { OpenItemView } from '../derive'

const props = defineProps<{ items: OpenItemView[] }>()
const emit = defineEmits<{ (event: 'go', item: OpenItemView): void }>()
const { t } = useI18n()
</script>

<template>
  <div>
    <p v-if="props.items.length === 0" class="ts-why">✓ {{ t('panel.nothingOpen') }}</p>
    <button
      v-for="item in props.items"
      :key="item.id"
      type="button"
      class="ts-oi"
      :class="item.level"
      @click="emit('go', item)"
    >
      <span class="dot" aria-hidden="true" />
      <span class="tx">{{ item.text }}</span>
      <span class="go">{{ t('panel.go') }} →</span>
    </button>
  </div>
</template>
