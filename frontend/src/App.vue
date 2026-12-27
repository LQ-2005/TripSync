<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { setLocale } from './app/i18n'
import { useSession } from './app/stores/session'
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
const router = useRouter()
const session = useSession()
const ui = useUi()
const { t } = useI18n()
const switching = ref(false)

watch(() => session.account?.id, () => {
  ui.closeOverlays()
  ui.unread = 0
  ui.openItems = 0
  ui.toast = null
})

watch(() => session.externalChange, async (change) => {
  switching.value = true
  try {
    // Preserve a public invitation when another tab signs in.
    if (route.name !== 'invite') {
      await router.replace(session.authenticated ? '/trips' : '/auth')
    }
  } finally {
    if (change === session.externalChange) {
      switching.value = false
      ui.showToast(t(session.authenticated ? 'auth.accountChanged' : 'auth.signedOut'))
    }
  }
})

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
  <component
    v-if="!switching && (route.meta.public || session.authenticated)"
    :is="layout"
    :key="session.account?.id"
  >
    <RouterView />
  </component>
</template>
