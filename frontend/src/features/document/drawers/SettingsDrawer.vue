<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useUi } from '../../../app/stores/ui'
import { useMutation } from '../../../shared/composables/useMutation'
import { describeError } from '../../../shared/api/client'
import ConflictCompare from '../../../shared/ui/ConflictCompare.vue'
import type { City } from '../../../shared/api/types'
import { documentApi, uploadMedia } from '../api'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument }>()
const emit = defineEmits<{ (event: 'deleted'): void }>()
const { t } = useI18n()
const ui = useUi()

const title = ref('')
const description = ref('')
const zone = ref('')
const windowStart = ref('')
const windowEnd = ref('')
const days = ref(1)
const cities = ref<City[]>([])
const cancelConfirm = ref(false)
const deleteConfirm = ref(false)
const coverId = ref<number | undefined>(undefined)
const coverError = ref('')

const trip = computed(() => props.doc.trip.value)
const organiser = computed(() => trip.value?.role === 'ORGANISER')

function offsetMinutes(zone: string, date: string): number | null {
  try {
    const formatter = new Intl.DateTimeFormat('en-US', {
      timeZone: zone,
      timeZoneName: 'shortOffset',
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
      hour12: false
    })
    const parts = formatter.formatToParts(new Date(`${date}T12:00:00Z`))
    const name = parts.find((part) => part.type === 'timeZoneName')?.value ?? ''
    const match = /GMT([+-])(\d{1,2})(?::(\d{2}))?/.exec(name)
    if (!match) {
      return name === 'GMT' ? 0 : null
    }
    const sign = match[1] === '-' ? -1 : 1
    return sign * (Number(match[2]) * 60 + Number(match[3] ?? 0))
  } catch {
    return null
  }
}

const zonePreview = computed(() => {
  const current = trip.value
  if (!current || !zone.value || zone.value === current.zone) {
    return ''
  }
  const date = current.start
  if (!date) {
    return t('drawer.zonePreviewNoDates', { zone: zone.value })
  }
  const before = offsetMinutes(current.zone, date)
  const after = offsetMinutes(zone.value, date)
  if (before === null || after === null) {
    return t('drawer.zonePreviewNoDates', { zone: zone.value })
  }
  const delta = (after - before) / 60
  const label = delta > 0 ? `+${delta}` : `${delta}`
  return t('drawer.zonePreview', { zone: zone.value, date, delta: label })
})

function referenceText(reference: string): string {
  let match = /^proposal (\d+) \((.*)\)$/.exec(reference)
  if (match) {
    return t('drawer.refProposal', { id: match[1], name: match[2] })
  }
  match = /^item (\d+)$/.exec(reference)
  if (match) {
    return t('drawer.refItem', { id: match[1] })
  }
  return reference
}
const collecting = computed(() => trip.value?.state === 'COLLECTING')
const editable = computed(() => trip.value?.state === 'COLLECTING' || trip.value?.state === 'SCHEDULING')

watch(
  () => props.doc.trip.value,
  (current) => {
    if (!current) {
      return
    }
    title.value = current.title
    description.value = current.description ?? ''
    zone.value = current.zone
    windowStart.value = current.start ?? ''
    windowEnd.value = current.end ?? ''
    days.value = current.days
    cities.value = current.cities.map((city) => ({ ...city }))
    coverId.value = current.coverId
  },
  { immediate: true }
)

const save = useMutation(
  (context) =>
    documentApi.editTrip(trip.value!.id, context, {
      title: title.value,
      description: description.value || undefined,
      zone: zone.value,
      windowStart: collecting.value ? windowStart.value : undefined,
      windowEnd: collecting.value ? windowEnd.value : undefined,
      days: collecting.value ? Number(days.value) : undefined,
      cities: cities.value.map((city) => ({ id: city.id, name: city.name, zone: city.zone })),
      coverId: coverId.value
    }),
  { ifMatch: () => trip.value?.version }
)

const cancel = useMutation((context) => documentApi.cancelTrip(trip.value!.id, context), {
  ifMatch: () => trip.value?.version,
  idempotent: true
})

const destroy = useMutation((context) => documentApi.deleteTrip(trip.value!.id, context), {
  ifMatch: () => trip.value?.version
})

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
  cities.value = [...cities.value, { name: '', zone: zone.value }]
}

function removeCity(index: number): void {
  cities.value = cities.value.filter((_city, position) => position !== index)
}

async function submit(): Promise<void> {
  const result = await save.run()
  if (result) {
    ui.showToast(t('drawer.saved'))
    await props.doc.reload()
  }
}

function takeServer(): void {
  save.reset()
  void props.doc.reload()
}

async function doCancel(): Promise<void> {
  const result = await cancel.run()
  if (result) {
    ui.showToast(t('drawer.cancelled'))
    await props.doc.reload()
  }
}

async function doDelete(): Promise<void> {
  const result = await destroy.run()
  if (result) {
    ui.showToast(t('drawer.deleted'))
    emit('deleted')
  }
}
</script>

<template>
  <div class="ts-stack">
    <template v-if="organiser && editable">
      <h3>{{ t('drawer.editTrip') }}</h3>
      <label class="ts-field">
        <span class="ts-label">{{ t('newTrip.tripTitle') }}</span>
        <input v-model="title" />
      </label>
      <label class="ts-field">
        <span class="ts-label">{{ t('newTrip.description') }}</span>
        <textarea v-model="description" rows="2" />
      </label>
      <label class="ts-field">
        <span class="ts-label">{{ t('newTrip.cityZone') }}</span>
        <input v-model="zone" />
      </label>
      <div v-if="zonePreview" class="ts-why">{{ zonePreview }}</div>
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
        <span v-if="coverError" class="ts-err-text">{{ coverError }}</span>
      </div>

      <template v-if="collecting">
        <div class="ts-row">
          <label class="ts-field" style="flex: 1">
            <span class="ts-label">{{ t('newTrip.windowStart') }}</span>
            <input v-model="windowStart" type="date" />
          </label>
          <label class="ts-field" style="flex: 1">
            <span class="ts-label">{{ t('newTrip.windowEnd') }}</span>
            <input v-model="windowEnd" type="date" />
          </label>
          <label class="ts-field">
            <span class="ts-label">{{ t('newTrip.days') }}</span>
            <input v-model.number="days" type="number" min="1" />
          </label>
        </div>
      </template>

      <h3>{{ t('trips.cities') }}</h3>
      <div v-for="(city, index) in cities" :key="index" class="ts-row">
        <input v-model="city.name" :aria-label="t('newTrip.cityName')" style="flex: 1" />
        <input v-model="city.zone" :aria-label="t('newTrip.cityZone')" style="flex: 1" />
        <button type="button" class="ts-btn ghost sm" @click="removeCity(index)">{{ t('newTrip.removeCity') }}</button>
      </div>
      <button type="button" class="ts-btn sm" @click="addCity">{{ t('newTrip.addCity') }}</button>

      <div class="ts-row">
        <button type="button" class="ts-btn go" :disabled="save.busy.value" @click="submit">
          {{ t('drawer.saveTrip') }}
        </button>
        <span v-if="save.error.value" class="ts-err-text">{{ save.error.value }}</span>
      </div>
      <div v-if="save.failure.value && save.failure.value.warnings.length > 0" class="ts-why">
        <b>{{ t('drawer.blockingRefs') }}</b>
        <div v-for="reference in save.failure.value.warnings" :key="reference" class="ts-sub">
          {{ referenceText(reference) }}
        </div>
      </div>
      <ConflictCompare
        v-if="save.conflict.value"
        :mine="`${title} · ${zone}`"
        :theirs="`${trip?.title ?? ''} · ${trip?.zone ?? ''}`"
        :current="save.conflict.value.current"
        :mine-revision="save.conflict.value.mine"
        @keep="save.reset()"
        @take="takeServer"
      />
    </template>

    <p v-else class="ts-sub">{{ t('doc.readOnly') }}</p>

    <template v-if="organiser">
      <h3>{{ t('drawer.cancelTrip') }}</h3>
      <label class="ts-check">
        <input v-model="cancelConfirm" type="checkbox" />
        <span>{{ t('drawer.cancelConfirm') }}</span>
      </label>
      <button type="button" class="ts-btn danger" :disabled="!cancelConfirm || cancel.busy.value" @click="doCancel">
        {{ t('drawer.cancelTrip') }}
      </button>
      <span v-if="cancel.error.value" class="ts-err-text">{{ cancel.error.value }}</span>

      <h3>{{ t('drawer.deleteTrip') }}</h3>
      <label class="ts-check">
        <input v-model="deleteConfirm" type="checkbox" />
        <span>{{ t('drawer.deleteConfirm') }}</span>
      </label>
      <button type="button" class="ts-btn danger" :disabled="!deleteConfirm || destroy.busy.value" @click="doDelete">
        {{ t('drawer.deleteTrip') }}
      </button>
      <span v-if="destroy.error.value" class="ts-err-text">{{ destroy.error.value }}</span>
    </template>
  </div>
</template>
