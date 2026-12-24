<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { describeError } from '../../shared/api/client'
import type { Inbox, Notice, Trip } from '../../shared/api/types'
import { tripsApi } from '../trips/api'
import { useUi } from '../../app/stores/ui'
import { inboxApi } from '../document/api'

const { t } = useI18n()
const router = useRouter()
const ui = useUi()
const inbox = ref<Inbox | null>(null)
const trips = ref<Trip[]>([])
const error = ref('')
const busy = ref(false)

const entries = computed(() => inbox.value?.entries ?? [])
const unread = computed(() => inbox.value?.unread ?? 0)

async function load(): Promise<void> {
  error.value = ''
  try {
    inbox.value = await inboxApi.inbox()
  } catch (failure) {
    error.value = describeError(failure)
  }
}

async function loadTrips(): Promise<void> {
  try {
    trips.value = await tripsApi.list()
  } catch {
    trips.value = []
  }
}

function tripTitle(notice: Notice): string {
  return trips.value.find((trip) => trip.id === notice.tripId)?.title ?? `#${notice.tripId}`
}

function kindLabel(kind: string): string {
  const key = `inbox.kind.${kind}`
  const label = t(key)
  return label === key ? kind : label
}

async function open(notice: Notice): Promise<void> {
  if (!notice.read) {
    try {
      await inboxApi.readOne(notice.id)
      if (inbox.value) {
        inbox.value = {
          unread: Math.max(0, inbox.value.unread - 1),
          entries: inbox.value.entries.map((entry) =>
            entry.id === notice.id ? { ...entry, read: true } : entry
          )
        }
        ui.unread = inbox.value.unread
      }
    } catch {
      // Reading is best effort; access to the target is checked on arrival anyway.
    }
  }
  await router.push(notice.target || `/trips/${notice.tripId}`)
}

async function readAll(): Promise<void> {
  busy.value = true
  try {
    await inboxApi.readAll()
    await load()
    ui.unread = inbox.value?.unread ?? 0
  } catch (failure) {
    error.value = describeError(failure)
  } finally {
    busy.value = false
  }
}

onMounted(() => {
  void load()
  void loadTrips()
})
</script>

<template>
  <div class="ts-main">
    <div class="ts-docwrap" style="max-width: 720px">
      <div class="ts-row">
        <h1>{{ t('inbox.title') }}</h1>
        <span class="ts-badge mute">{{ t('inbox.unreadCount', { n: unread }) }}</span>
        <span class="ts-push"></span>
        <button type="button" class="ts-btn sm" :disabled="busy || unread === 0" @click="readAll">
          {{ t('inbox.readAll') }}
        </button>
        <button type="button" class="ts-btn ghost sm" @click="load">{{ t('common.reload') }}</button>
      </div>
      <span v-if="error" class="ts-err-text">{{ error }}</span>
      <div class="ts-card ts-stack">
        <div v-if="entries.length === 0" class="ts-empty">{{ t('inbox.empty') }}</div>
        <button
          v-for="notice in entries"
          :key="notice.id"
          type="button"
          class="ts-notice"
          :class="{ unread: !notice.read }"
          @click="open(notice)"
        >
          <span class="ts-badge" :class="notice.read ? 'mute' : 'go'">{{ kindLabel(notice.kind) }}</span>
          <span class="ts-sub">{{ tripTitle(notice) }}</span>
          <span class="ts-push">{{ notice.createdAt.slice(0, 16).replace('T', ' ') }}</span>
        </button>
      </div>
    </div>
  </div>
</template>
