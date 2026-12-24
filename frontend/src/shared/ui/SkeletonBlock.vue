<script setup lang="ts">
const props = defineProps<{ rows?: number }>()
</script>

<template>
  <div aria-hidden="true">
    <div v-for="row in props.rows ?? 3" :key="row" class="ts-skel" :style="{ width: `${100 - row * 12}%` }" />
  </div>
</template>
