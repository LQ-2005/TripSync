<script setup lang="ts">
import { onBeforeUnmount, onMounted, ref, toRef, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useFocusReturn } from '../composables/useFocusReturn'

const props = defineProps<{
  open: boolean
  title: string
  tabs?: { id: string; label: string }[]
  tab?: string
}>()

const emit = defineEmits<{ (event: 'close'): void; (event: 'tab', id: string): void }>()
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
    <div v-if="props.open">
      <div class="ts-veil" @click="emit('close')" />
      <aside ref="panel" class="ts-drawer" role="dialog" aria-modal="true" :aria-label="props.title" tabindex="-1">
        <div class="h">
          <b>{{ props.title }}</b>
          <button type="button" class="ts-btn ghost sm ts-push" :aria-label="t('common.close')" @click="emit('close')">
            ✕
          </button>
        </div>
        <div v-if="props.tabs && props.tabs.length > 0" class="tabs">
          <button
            v-for="item in props.tabs"
            :key="item.id"
            type="button"
            :class="{ on: props.tab === item.id }"
            @click="emit('tab', item.id)"
          >
            {{ item.label }}
          </button>
        </div>
        <div class="b">
          <slot />
        </div>
      </aside>
    </div>
  </Teleport>
</template>
