<script setup lang="ts">
import ToastHost from '../shared/ui/ToastHost.vue'

/** The admin console brings its own sidebar; the shell only adds toasts. */
</script>

<template>
  <slot />
  <ToastHost />
</template>
