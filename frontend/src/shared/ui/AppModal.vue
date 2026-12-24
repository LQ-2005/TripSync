<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, toRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useFocusReturn } from '../composables/useFocusReturn'

const props = defineProps<{ open: boolean; title: string }>()
const emit = defineEmits<{ (event: 'close'): void }>()
const { t } = useI18n()
const panel = ref<HTMLElement | null>(null)
useFocusReturn(toRef(props, 'open'))

function onKey(event: KeyboardEvent): void {
  if (event.key === 'Escape' && props.open) {
    emit('close')
  }
}

onMounted(() => document.addEventListener('keydown', onKey))
onBeforeUnmount(() => document.removeEventListener('keydown', onKey))

watch(
  () => props.open,
  (open) => {
    if (open) {
      window.setTimeout(() => panel.value?.focus(), 0)
    }
  }
)
</script>

<template>
  <Teleport to="body">
    <div v-if="props.open" class="ts-veil" @click.self="emit('close')">
      <div ref="panel" class="ts-modal" role="dialog" aria-modal="true" :aria-label="props.title" tabindex="-1">
        <div class="ts-row" style="margin-bottom: 8px">
          <b>{{ props.title }}</b>
          <button type="button" class="ts-btn ghost sm ts-push" :aria-label="t('common.close')" @click="emit('close')">
            ✕
          </button>
        </div>
        <slot />
      </div>
    </div>
  </Teleport>
</template>
