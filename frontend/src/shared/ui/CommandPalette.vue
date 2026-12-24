<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import type { PaletteItem } from './palette'

const props = defineProps<{ open: boolean; items: PaletteItem[] }>()
const emit = defineEmits<{ (event: 'close'): void; (event: 'pick', item: PaletteItem): void }>()
const { t } = useI18n()

const query = ref('')
const selected = ref(0)
const input = ref<HTMLInputElement | null>(null)

const filtered = computed(() => {
  const needle = query.value.trim().toLowerCase()
  if (!needle) {
    return props.items
  }
  return props.items.filter((item) => item.label.toLowerCase().includes(needle))
})

watch(
  () => props.open,
  async (open) => {
    if (open) {
      query.value = ''
      selected.value = 0
      await nextTick()
      input.value?.focus()
    }
  }
)

function move(step: number): void {
  const total = filtered.value.length
  if (total === 0) {
    return
  }
  selected.value = (selected.value + step + total) % total
}

function pick(index: number): void {
  const item = filtered.value[index]
  if (!item || item.disabled) {
    return
  }
  emit('pick', item)
}
</script>

<template>
  <Teleport to="body">
    <div v-if="props.open" class="ts-veil" @click.self="emit('close')">
      <div class="ts-pal" role="dialog" aria-modal="true" :aria-label="t('palette.title')">
        <input
          ref="input"
          v-model="query"
          type="text"
          :placeholder="t('palette.placeholder')"
          :aria-label="t('palette.placeholder')"
          @keydown.down.prevent="move(1)"
          @keydown.up.prevent="move(-1)"
          @keydown.enter.prevent="pick(selected)"
          @keydown.esc.prevent="emit('close')"
        />
        <div class="list" role="listbox">
          <button
            v-for="(item, index) in filtered"
            :key="item.id"
            type="button"
            class="it"
            :class="{ on: index === selected }"
            :disabled="item.disabled"
            role="option"
            :aria-selected="index === selected"
            @click="pick(index)"
          >
            <span>{{ item.label }}</span>
            <span v-if="item.hint" class="k">{{ item.hint }}</span>
          </button>
          <div v-if="filtered.length === 0" class="ts-sub" style="padding: 10px">{{ t('common.empty') }}</div>
        </div>
        <div class="ts-sub" style="padding: 8px 14px; border-top: 1px solid var(--ts-line)">
          {{ t('palette.hint') }}
        </div>
      </div>
    </div>
  </Teleport>
</template>
