<script setup lang="ts">
import { useI18n } from 'vue-i18n'

const props = defineProps<{ text?: string; action?: string }>()
const emit = defineEmits<{ (event: 'action'): void }>()
const { t } = useI18n()
</script>

<template>
  <div class="ts-empty">
    <div>{{ props.text ?? t('common.empty') }}</div>
    <button v-if="props.action" type="button" class="ts-btn sm" style="margin-top: 8px" @click="emit('action')">
      {{ props.action }}
    </button>
  </div>
</template>
