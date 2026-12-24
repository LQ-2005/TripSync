<script setup lang="ts">
import { useI18n } from 'vue-i18n'

/**
 * Shown when the server answered 412: the member's unsaved edit is kept and compared with the
 * latest server value instead of being thrown away.
 */
const props = defineProps<{
  mine: string
  theirs: string
  current?: number
  mineRevision?: number
}>()

const emit = defineEmits<{ (event: 'keep'): void; (event: 'take'): void }>()
const { t } = useI18n()
</script>

<template>
  <div class="ts-card" role="alert">
    <h3>{{ t('profile.conflictTitle') }}</h3>
    <p class="ts-sub">
      {{ t('errors.conflict') }}
      <span v-if="props.current !== undefined"> · {{ t('common.version') }} {{ props.current }}</span>
    </p>
    <div class="ts-conflict">
      <div class="mine">
        <div class="ts-label">{{ t('profile.conflictMine') }}</div>
        <div>{{ props.mine }}</div>
      </div>
      <div>
        <div class="ts-label">{{ t('profile.conflictTheirs') }}</div>
        <div>{{ props.theirs }}</div>
      </div>
    </div>
    <div class="ts-row">
      <button type="button" class="ts-btn go" @click="emit('keep')">{{ t('profile.keepMine') }}</button>
      <button type="button" class="ts-btn" @click="emit('take')">{{ t('profile.takeTheirs') }}</button>
    </div>
  </div>
</template>
