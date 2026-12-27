<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { ElAvatar } from 'element-plus/es/components/avatar/index'
import 'element-plus/theme-chalk/el-avatar.css'
import { navEntries, type NavEntry } from '../app/modules'
import { useSession } from '../app/stores/session'
import { useUi } from '../app/stores/ui'
import type { Trip } from '../shared/api/types'
import RailIcon from '../shared/ui/RailIcon.vue'

/**
 * Content of the global rail. Everything except the trip list comes from the module
 * registry; a disabled module is rendered as a disabled entry so the plan stays visible.
 */
const props = defineProps<{ trips: Trip[] }>()
const emit = defineEmits<{ (event: 'navigate'): void }>()

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const session = useSession()
const ui = useUi()

const tripId = computed(() => (route.name === 'trip' ? Number(route.params.id) : null))
const tripItems = computed(() => props.trips.slice(0, 8))
const avatarSrc = computed(() => session.account?.avatarId ? `/api/v1/media/${session.account.avatarId}` : '')
const initial = computed(() => Array.from(session.account?.name || '?')[0].toUpperCase())

/** The trip list itself is shell navigation, not a module entry. */
const allTrips: NavEntry = {
  item: { id: 'all-trips', group: 'trips', labelKey: 'trips.title', icon: 'trips', route: 'trips' },
  enabled: true
}

function visible(entry: NavEntry): boolean {
  if (entry.item.admin && !session.admin) {
    return false
  }
  return !(entry.item.tripOnly && tripId.value === null)
}

function label(entry: NavEntry): string {
  if (entry.item.id === 'panel') {
    return ui.rightPanel ? t('nav.hidePanel') : t('nav.showPanel')
  }
  return t(entry.item.labelKey)
}

function count(entry: NavEntry): number {
  if (entry.item.badge === 'openItems') {
    return ui.openItems
  }
  if (entry.item.badge === 'inbox') {
    return ui.unread
  }
  return 0
}

function go(entry: NavEntry): void {
  if (!entry.enabled) {
    return
  }
  const item = entry.item
  if (item.route) {
    void router.push({ name: item.route })
  } else if (item.action === 'drawer' && item.drawer) {
    ui.openDrawer(item.drawer)
  } else if (item.action === 'panel') {
    ui.rightPanel = !ui.rightPanel
  }
  emit('navigate')
}

function openTrip(id: number): void {
  void router.push(`/trips/${id}`)
  emit('navigate')
}

async function signOut(): Promise<void> {
  await session.signOut()
  emit('navigate')
  await router.push('/auth')
}
</script>

<template>
  <div class="brand">Trip<i>Sync</i></div>

  <div class="grp">{{ t('nav.trips') }}</div>
  <button type="button" :class="{ on: route.name === 'trips' }" @click="go(allTrips)">
    <RailIcon name="trips" />
    <span class="tripname">{{ t('trips.title') }}</span>
  </button>
  <button
    v-for="trip in tripItems"
    :key="trip.id"
    type="button"
    :class="{ on: trip.id === tripId }"
    @click="openTrip(trip.id)"
  >
    <RailIcon name="trip" />
    <span class="tripname">{{ trip.title }}</span>
  </button>
  <button
    v-for="entry in navEntries('trips').filter(visible)"
    :key="entry.item.id"
    type="button"
    :class="{ on: route.name === entry.item.route }"
    :disabled="!entry.enabled"
    :title="entry.enabled ? undefined : t('common.comingSoon')"
    @click="go(entry)"
  >
    <RailIcon :name="entry.item.icon" />
    <span class="tripname">{{ label(entry) }}</span>
    <span v-if="count(entry) > 0" class="cnt">{{ count(entry) }}</span>
  </button>

  <div class="grp">{{ t('nav.personal') }}</div>
  <button
    v-for="entry in navEntries('personal').filter(visible)"
    :key="entry.item.id"
    type="button"
    :class="{ on: route.name === entry.item.route }"
    :disabled="!entry.enabled"
    :title="entry.enabled ? undefined : t('common.comingSoon')"
    @click="go(entry)"
  >
    <RailIcon :name="entry.item.icon" />
    <span class="tripname">{{ label(entry) }}</span>
    <span v-if="count(entry) > 0" class="cnt">{{ count(entry) }}</span>
  </button>

  <template v-if="tripId !== null">
    <div class="grp">{{ t('nav.thisTrip') }}</div>
    <button
      v-for="entry in navEntries('trip').filter(visible)"
      :key="entry.item.id"
      type="button"
      :disabled="!entry.enabled"
      :title="entry.enabled ? undefined : t('common.comingSoon')"
      @click="go(entry)"
    >
      <RailIcon :name="entry.item.icon" />
      <span class="tripname">{{ label(entry) }}</span>
      <span v-if="!entry.enabled" class="pending">{{ t('common.comingSoon') }}</span>
    </button>
  </template>

  <div class="foot">
    <div class="me">
      <ElAvatar class="av" :src="avatarSrc" alt="" aria-hidden="true">{{ initial }}</ElAvatar>
      <span class="tripname">{{ session.account?.name }}</span>
    </div>
    <button type="button" @click="ui.palette = true">
      <RailIcon name="search" />
      <span class="tripname">{{ t('palette.title') }}</span>
      <span class="pending">⌘K</span>
    </button>
    <button type="button" @click="ui.toggleTheme()">
      <RailIcon :name="ui.theme === 'light' ? 'dark' : 'light'" />
      <span class="tripname">{{ ui.theme === 'light' ? t('profile.themeDark') : t('profile.themeLight') }}</span>
    </button>
    <button type="button" @click="signOut">
      <RailIcon name="out" />
      <span class="tripname">{{ t('nav.signOut') }}</span>
    </button>
  </div>
</template>
