<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { documentSections, navEntries } from '../app/modules'
import { useSession } from '../app/stores/session'
import { useUi } from '../app/stores/ui'
import { tripsApi } from '../features/trips/api'
import { inboxApi } from '../features/document/api'
import type { Trip } from '../shared/api/types'
import { useResource } from '../shared/composables/useResource'
import CommandPalette from '../shared/ui/CommandPalette.vue'
import type { PaletteItem } from '../shared/ui/palette'
import ToastHost from '../shared/ui/ToastHost.vue'
import RailNav from './RailNav.vue'

/**
 * The traveller shell: global rail, the screen itself, the command palette and toasts.
 * The rail and the palette are generated from the module registry.
 */
const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const session = useSession()
const ui = useUi()

const mobileNav = ref(false)
const showRail = computed(() => route.meta.rail !== false)
const tripId = computed(() => (route.name === 'trip' ? Number(route.params.id) : null))

const trips = useResource<Trip[]>(() => tripsApi.list())

let unreadTimer: number | undefined

async function refreshUnread(): Promise<void> {
  if (!session.authenticated) {
    ui.unread = 0
    return
  }
  try {
    ui.unread = (await inboxApi.inbox()).unread
  } catch {
    // Badge polling is best effort.
  }
}

onMounted(() => {
  void refreshUnread()
  unreadTimer = window.setInterval(() => void refreshUnread(), 30000)
})

onBeforeUnmount(() => {
  if (unreadTimer) {
    window.clearInterval(unreadTimer)
  }
})

watch(
  () => session.authenticated,
  () => void refreshUnread()
)
watch(
  () => route.path,
  () => {
    if (session.authenticated) {
      void trips.reload()
      void refreshUnread()
    }
  }
)

interface PaletteEntry {
  item: PaletteItem
  run: () => void
}

async function signOut(): Promise<void> {
  await session.signOut()
  await router.push('/auth')
}

const entries = computed<PaletteEntry[]>(() => {
  const list: PaletteEntry[] = []
  for (const entry of navEntries()) {
    const item = entry.item
    if (item.admin && !session.admin) {
      continue
    }
    if (item.tripOnly && tripId.value === null) {
      continue
    }
    const enabled = entry.enabled && Boolean(item.route)
    list.push({
      item: {
        id: `nav-${item.id}`,
        label: t(item.labelKey),
        hint: enabled ? undefined : t('common.comingSoon'),
        disabled: !enabled
      },
      run: enabled ? () => void router.push({ name: item.route as string }) : () => undefined
    })
  }
  for (const trip of trips.data.value ?? []) {
    list.push({
      item: { id: `trip-${trip.id}`, label: trip.title, hint: t(`state.${trip.state}`) },
      run: () => void router.push(`/trips/${trip.id}`)
    })
  }
  const current = tripId.value
  if (current !== null) {
    for (const section of documentSections()) {
      list.push({
        item: { id: `sec-${section.id}`, label: t(section.labelKey), hint: t('app.document') },
        run: () => void router.push({ path: `/trips/${current}`, hash: `#sec-${section.id}` })
      })
    }
  }
  list.push({
    item: {
      id: 'theme',
      label: t('profile.theme'),
      hint: ui.theme === 'light' ? t('profile.themeLight') : t('profile.themeDark')
    },
    run: () => ui.toggleTheme()
  })
  list.push({
    item: { id: 'locale', label: t('profile.language'), hint: ui.locale },
    run: () => {
      ui.locale = ui.locale === 'zh-CN' ? 'en' : 'zh-CN'
    }
  })
  list.push({ item: { id: 'signout', label: t('nav.signOut') }, run: () => void signOut() })
  return list
})

const paletteItems = computed(() => entries.value.map((entry) => entry.item))

function pick(item: PaletteItem): void {
  const entry = entries.value.find((candidate) => candidate.item.id === item.id)
  ui.palette = false
  entry?.run()
}

function onKey(event: KeyboardEvent): void {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === 'k') {
    event.preventDefault()
    ui.palette = !ui.palette
  }
}

onMounted(() => document.addEventListener('keydown', onKey))
onBeforeUnmount(() => document.removeEventListener('keydown', onKey))
</script>

<template>
  <div class="ts-app" :class="{ norail: !showRail }">
    <nav v-if="showRail" class="ts-rail" :class="{ open: mobileNav }" :aria-label="t('nav.menu')">
      <RailNav :trips="trips.data.value ?? []" @navigate="mobileNav = false" />
    </nav>
    <div v-if="showRail && mobileNav" class="ts-veil" @click="mobileNav = false" />

    <div class="ts-topbar">
      <button
        v-if="showRail"
        type="button"
        class="ts-btn ghost sm"
        :aria-label="t('nav.menu')"
        @click="mobileNav = !mobileNav"
      >
        ☰
      </button>
      <span class="brand">Trip<i>Sync</i></span>
      <span class="ts-push"></span>
      <button type="button" class="ts-btn ghost sm" @click="ui.palette = true">⌘K</button>
    </div>

    <RouterView />

    <CommandPalette :open="ui.palette" :items="paletteItems" @close="ui.palette = false" @pick="pick" />
    <ToastHost />
  </div>
</template>
