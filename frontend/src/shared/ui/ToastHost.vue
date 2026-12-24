<script setup lang="ts">
import { useUi } from '../../app/stores/ui'

const ui = useUi()
</script>

<template>
  <Teleport to="body">
    <div v-if="ui.toast" class="ts-toast" role="status" aria-live="polite">{{ ui.toast.text }}</div>
  </Teleport>
</template>
