<script setup lang="ts">
import { computed, watch } from 'vue'
import { useRoute } from 'vue-router'
import { setLocale } from './app/i18n'
import { useUi } from './app/stores/ui'
import AdminLayout from './layouts/AdminLayout.vue'
import AppLayout from './layouts/AppLayout.vue'
import AuthLayout from './layouts/AuthLayout.vue'

/**
 * The shell is chosen per route (`meta.layout`); the module registry decides which routes
 * exist. Interface state that must follow the whole application — theme and language —
 * is applied here so every layout sees it.
 */
const route = useRoute()
const ui = useUi()

const layout = computed(() => {
  if (route.meta.layout === 'auth') {
    return AuthLayout
  }
  return route.meta.layout === 'admin' ? AdminLayout : AppLayout
})

watch(
  () => ui.locale,
  (value) => setLocale(value),
  { immediate: true }
)
</script>

<template>
  <component :is="layout">
    <RouterView />
  </component>
</template>
