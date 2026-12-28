<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useResource } from '../../shared/composables/useResource'
import EmptyState from '../../shared/ui/EmptyState.vue'
import SkeletonBlock from '../../shared/ui/SkeletonBlock.vue'
import StateBadge from '../../shared/ui/StateBadge.vue'
import type { Trip } from '../../shared/api/types'
import { documentApi } from '../document/api'
import { tripsApi } from './api'

const { t } = useI18n()
const router = useRouter()
const trips = useResource<Trip[]>(() => tripsApi.list())
const ownReplies = ref<Record<number, 'replied' | 'pending' | 'unknown'>>({})

async function loadOwnReplies(): Promise<void> {
  const list = (trips.data.value ?? []).filter(
    (trip) => trip.state === 'COLLECTING' && trip.role === 'MEMBER'
  )
  const results = await Promise.allSettled(list.map((trip) => documentApi.ownReply(trip.id)))
  const next: Record<number, 'replied' | 'pending' | 'unknown'> = {}
  results.forEach((result, index) => {
    next[list[index].id] =
      result.status === 'fulfilled' ? (result.value.days.length > 0 ? 'replied' : 'pending') : 'unknown'
  })
  ownReplies.value = next
}

watch(() => trips.data.value, () => void loadOwnReplies(), { immediate: true })

/** A trip needs the member when they still have a reply or a date decision to make. */
function needsMe(trip: Trip): boolean {
  if (trip.state === 'COLLECTING') {
    return trip.role === 'ORGANISER' || ownReplies.value[trip.id] !== 'replied'
  }
  if (trip.state === 'SCHEDULING') {
    return trip.role === 'ORGANISER'
  }
  return false
}

const groups = computed(() => {
  const all = trips.data.value ?? []
  const pending = all.filter((trip) => trip.state === 'COLLECTING' || trip.state === 'SCHEDULING')
  return [
    {
      id: 'needMe',
      label: t('trips.needMe'),
      items: pending.filter(needsMe)
    },
    {
      id: 'active',
      label: t('trips.active'),
      items: pending
        .filter((trip) => !needsMe(trip))
        .concat(all.filter((trip) => trip.state === 'PUBLISHED' || trip.state === 'ONGOING'))
    },
    {
      id: 'finished',
      label: t('trips.finished'),
      items: all.filter((trip) => trip.state === 'COMPLETED' || (trip.expired && trip.state !== 'CANCELLED'))
    },
    {
      id: 'cancelled',
      label: t('trips.cancelled'),
      items: all.filter((trip) => trip.state === 'CANCELLED')
    }
  ].filter((group) => group.items.length > 0)
})
</script>

<template>
  <div class="ts-main">
    <div class="ts-docwrap">
    <div class="ts-row" style="margin-bottom: 6px">
      <h1>{{ t('trips.title') }}</h1>
      <button type="button" class="ts-btn ts-push" @click="router.push('/invite')">
        {{ t('invite.join') }}
      </button>
      <button type="button" class="ts-btn go" @click="router.push('/trips/new')">
        {{ t('nav.newTrip') }}
      </button>
    </div>

    <div v-if="trips.loading.value && !trips.loaded.value" class="ts-card">
      <SkeletonBlock :rows="4" />
    </div>
    <div v-else-if="trips.error.value" class="ts-card">
      <p class="ts-err-text">{{ trips.error.value }}</p>
      <button type="button" class="ts-btn" @click="trips.reload()">{{ t('common.reload') }}</button>
    </div>
    <EmptyState
      v-else-if="groups.length === 0"
      :text="t('trips.noTrips')"
      :action="t('trips.createFirst')"
      @action="router.push('/trips/new')"
    />

    <template v-else>
      <div v-for="group in groups" :key="group.id">
        <div class="ts-grp-h">
          <b>{{ group.label }}</b>
          <span class="ts-badge mute">{{ group.items.length }}</span>
        </div>
        <div class="ts-tl">
          <button
            v-for="trip in group.items"
            :key="trip.id"
            type="button"
            class="row"
            @click="router.push(`/trips/${trip.id}`)"
          >
            <span class="ts-trip-cover" :class="{ empty: !trip.coverId }" aria-hidden="true">
              <img
                v-if="trip.coverId"
                :src="`/api/v1/media/${trip.coverId}`"
                alt=""
                loading="lazy"
              />
              <span v-else>{{ trip.title.slice(0, 1) }}</span>
            </span>
            <div style="min-width: 0">
              <div><b>{{ trip.title }}</b></div>
              <div class="ts-sub">
                {{ trip.cities.map((city) => city.name).join(' → ') }} ·
                {{ trip.start ?? t('trips.undecided') }} → {{ trip.end ?? t('trips.undecided') }}
              </div>
            </div>
            <span class="ts-push"></span>
            <StateBadge :state="trip.state" :expired="trip.expired" :suspended="trip.suspended" />
            <span class="ts-badge mute">{{ t(`role.${trip.role}`) }}</span>
          </button>
        </div>
      </div>
    </template>
    </div>
  </div>
</template>
