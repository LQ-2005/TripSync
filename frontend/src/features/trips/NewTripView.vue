<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useUi } from '../../app/stores/ui'
import { useMutation } from '../../shared/composables/useMutation'
import type { TripMode } from '../../shared/api/types'
import { describeError } from '../../shared/api/client'
import { uploadMedia } from '../document/api'
import { tripsApi } from './api'

const { t } = useI18n()
const router = useRouter()
const ui = useUi()

const step = ref<1 | 2>(1)
const title = ref('')
const description = ref('')
const cities = ref<{ name: string; zone: string }[]>([{ name: '', zone: 'Asia/Shanghai' }])
const mode = ref<TripMode>('FLEXIBLE')
const start = ref('')
const end = ref('')
const days = ref(3)
const coverId = ref<number | undefined>(undefined)
const coverError = ref('')

const zones = [
  'Asia/Shanghai',
  'Asia/Hong_Kong',
  'Asia/Urumqi',
  'Asia/Tokyo',
  'Asia/Seoul',
  'Asia/Bangkok',
  'Asia/Singapore',
  'Asia/Kolkata',
  'Asia/Dubai',
  'Europe/London',
  'Europe/Paris',
  'Europe/Berlin',
  'America/New_York',
  'America/Los_Angeles',
  'Australia/Sydney',
  'Pacific/Auckland',
  'UTC'
]

const create = useMutation(
  (context) =>
    tripsApi.create(context, {
      title: title.value,
      cities: cities.value.filter((city) => city.name.trim().length > 0),
      mode: mode.value,
      start: start.value,
      end: end.value,
      days: mode.value === 'FLEXIBLE' ? Number(days.value) : undefined,
      description: description.value || undefined,
      coverId: coverId.value
    }),
  { idempotent: true }
)

async function pickCover(event: Event): Promise<void> {
  const file = (event.target as HTMLInputElement).files?.[0]
  if (!file) {
    return
  }
  coverError.value = ''
  try {
    coverId.value = await uploadMedia(file)
    ui.showToast(t('ideas.coverUploaded'))
  } catch (failure) {
    coverError.value = describeError(failure)
  }
}

function addCity(): void {
  cities.value = [...cities.value, { name: '', zone: cities.value[0]?.zone ?? 'UTC' }]
}

function removeCity(index: number): void {
  cities.value = cities.value.filter((_city, position) => position !== index)
}

async function submit(): Promise<void> {
  const trip = await create.run()
  if (trip) {
    ui.showToast(t('newTrip.created'))
    await router.push(`/trips/${trip.id}`)
  }
}
</script>

<template>
  <div class="ts-main">
    <div class="ts-docwrap" style="max-width: 720px">
    <h1>{{ t('newTrip.title') }}</h1>
    <div class="ts-wiz" aria-hidden="true">
      <span :class="{ on: step >= 1 }" />
      <span :class="{ on: step >= 2 }" />
    </div>

    <form class="ts-card ts-stack" @submit.prevent="submit">
      <template v-if="step === 1">
        <h2>{{ t('newTrip.step1') }}</h2>
        <label class="ts-field">
          <span class="ts-label">{{ t('newTrip.tripTitle') }}</span>
          <input v-model="title" required />
        </label>
        <div v-for="(city, index) in cities" :key="index" class="ts-row">
          <label class="ts-field" style="flex: 1; margin: 0">
            <span class="ts-label">{{ t('newTrip.cityName') }}</span>
            <input v-model="city.name" required />
          </label>
          <label class="ts-field" style="flex: 1; margin: 0">
            <span class="ts-label">{{ t('newTrip.cityZone') }}</span>
            <select v-model="city.zone" required>
              <option v-for="zone in zones" :key="zone" :value="zone">{{ zone }}</option>
            </select>
          </label>
          <button v-if="cities.length > 1" type="button" class="ts-btn ghost sm" @click="removeCity(index)">
            {{ t('newTrip.removeCity') }}
          </button>
        </div>
        <button type="button" class="ts-btn sm" @click="addCity">{{ t('newTrip.addCity') }}</button>
        <div class="ts-sub">{{ t('newTrip.zoneHint') }}</div>
        <label class="ts-field">
          <span class="ts-label">{{ t('newTrip.description') }}</span>
          <textarea v-model="description" rows="2" />
        </label>
        <div class="ts-row">
          <span class="ts-label">{{ t('ideas.cover') }}</span>
          <img
            v-if="coverId"
            :src="`/api/v1/media/${coverId}`"
            alt="cover"
            style="height: 48px; width: 72px; object-fit: cover; border-radius: 6px"
          />
          <label class="ts-btn sm" style="cursor: pointer">
            {{ t('ideas.cover') }}
            <input type="file" accept="image/png,image/jpeg,image/gif,image/webp" hidden @change="pickCover" />
          </label>
          <span class="ts-sub">{{ t('newTrip.coverHint') }}</span>
          <span v-if="coverError" class="ts-err-text">{{ coverError }}</span>
        </div>
        <div class="ts-row">
          <button type="button" class="ts-btn go" :disabled="!title.trim()" @click="step = 2">
            {{ t('common.next') }}
          </button>
        </div>
      </template>

      <template v-else>
        <h2>{{ t('newTrip.step2') }}</h2>
        <div class="ts-row">
          <label class="ts-check">
            <input v-model="mode" type="radio" value="FLEXIBLE" />
            <span>
              <b>{{ t('newTrip.modeFlexible') }}</b>
              <div class="ts-sub">{{ t('newTrip.modeFlexibleHint') }}</div>
            </span>
          </label>
          <label class="ts-check">
            <input v-model="mode" type="radio" value="FIXED" />
            <span>
              <b>{{ t('newTrip.modeFixed') }}</b>
              <div class="ts-sub">{{ t('newTrip.modeFixedHint') }}</div>
            </span>
          </label>
        </div>
        <div class="ts-row">
          <label class="ts-field" style="flex: 1">
            <span class="ts-label">{{ mode === 'FLEXIBLE' ? t('newTrip.windowStart') : t('newTrip.start') }}</span>
            <input v-model="start" type="date" required />
          </label>
          <label class="ts-field" style="flex: 1">
            <span class="ts-label">{{ mode === 'FLEXIBLE' ? t('newTrip.windowEnd') : t('newTrip.end') }}</span>
            <input v-model="end" type="date" required />
          </label>
          <label v-if="mode === 'FLEXIBLE'" class="ts-field">
            <span class="ts-label">{{ t('newTrip.days') }}</span>
            <input v-model.number="days" type="number" min="1" required />
          </label>
        </div>
        <div class="ts-row">
          <button type="button" class="ts-btn" @click="step = 1">{{ t('common.back') }}</button>
          <button type="submit" class="ts-btn go" :disabled="create.busy.value">{{ t('newTrip.create') }}</button>
          <span v-if="create.error.value" class="ts-err-text">{{ create.error.value }}</span>
        </div>
      </template>
    </form>

    </div>
  </div>
</template>
