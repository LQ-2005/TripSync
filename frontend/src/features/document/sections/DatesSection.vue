<script setup lang="ts">
import { computed, nextTick, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useUi } from '../../../app/stores/ui'
import { useMutation } from '../../../shared/composables/useMutation'
import AnswerRow from '../../../shared/ui/AnswerRow.vue'
import ScoreBar from '../../../shared/ui/ScoreBar.vue'
import ToneBadge from '../../../shared/ui/ToneBadge.vue'
import type { AnswerStatus, Impact, Window } from '../../../shared/api/types'
import { documentApi } from '../api'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument }>()
const { t } = useI18n()
const ui = useUi()

const draft = ref<Record<string, AnswerStatus | undefined>>({})
const confirmEarly = ref(false)
const shift = ref({ start: '', end: '' })
const impact = ref<Impact | null>(null)
const pickStart = ref('')
const pickEnd = ref('')
const shortenConfirm = ref(false)

const trip = computed(() => props.doc.trip.value)
const organiser = computed(() => trip.value?.role === 'ORGANISER')
const collecting = computed(() => trip.value?.state === 'COLLECTING')
const windows = computed(() => props.doc.matches.value?.windows ?? [])
const pending = computed(() => props.doc.matches.value?.pending ?? [])
const shorterWindow = computed(() => props.doc.matches.value?.shorterWindow ?? null)
const shorterDays = computed(() => props.doc.matches.value?.shorterDays ?? null)
const hasGoodWindow = computed(() =>
  windows.value.some((window) => window.grade === 'PERFECT' || window.grade === 'FLEXIBLE')
)
const windowHeading = computed(() =>
  windows.value.length > 0 && !hasGoodWindow.value ? t('dates.noGoodTitle') : t('dates.windows')
)

watch(
  () => props.doc.ownAnswers.value,
  (answers) => {
    draft.value = { ...answers }
  },
  { immediate: true, deep: true }
)

watch(pickStart, (start) => {
  if (!start || !trip.value) {
    return
  }
  pickEnd.value = shiftDay(start, trip.value.days - 1)
})

watch(
  () => props.doc.matches.value?.revision,
  () => {
    shortenConfirm.value = false
  }
)

const submit = useMutation((_context, days: { day: string; status: AnswerStatus }[]) =>
  documentApi.submitReply(props.doc.trip.value!.id, days)
)

const choose = useMutation(
  (context, window: Window) =>
    documentApi.chooseDates(
      props.doc.trip.value!.id,
      context,
      window,
      confirmEarly.value,
      props.doc.matches.value?.revision ?? 0
    ),
  {
    ifMatch: () => props.doc.matches.value?.revision,
    idempotent: true
  }
)

const shorten = useMutation(
  (context, days: number) => documentApi.editTrip(props.doc.trip.value!.id, context, { days }),
  { ifMatch: () => trip.value?.version }
)

const shiftDates = useMutation(
  (context, start: string, end: string) => documentApi.shiftDates(props.doc.trip.value!.id, context, start, end),
  { ifMatch: () => trip.value?.version, idempotent: true }
)

function shiftDay(day: string, delta: number): string {
  const date = new Date(`${day}T00:00:00Z`)
  date.setUTCDate(date.getUTCDate() + delta)
  return date.toISOString().slice(0, 10)
}

function inclusiveDays(start: string, end: string): number {
  const from = Date.parse(`${start}T00:00:00Z`)
  const to = Date.parse(`${end}T00:00:00Z`)
  return Math.round((to - from) / 86400000) + 1
}

const pickWindow = computed<Window | null>(() => {
  if (!pickStart.value || !pickEnd.value) {
    return null
  }
  return windows.value.find((window) => window.start === pickStart.value && window.end === pickEnd.value) ?? null
})

const pickMessage = computed(() => {
  const current = trip.value
  if (!current || !pickStart.value || !pickEnd.value) {
    return ''
  }
  if (pickEnd.value < pickStart.value) {
    return t('dates.pickOrder')
  }
  const length = inclusiveDays(pickStart.value, pickEnd.value)
  if (length !== current.days) {
    return t('dates.pickLength', { actual: length, days: current.days })
  }
  if ((current.start && pickStart.value < current.start) || (current.end && pickEnd.value > current.end)) {
    return t('dates.pickOut', { from: current.start, to: current.end })
  }
  if (!pickWindow.value) {
    return t('dates.pickNoMatch')
  }
  return ''
})


async function sendReplies(): Promise<void> {
  const days = props.doc.candidateDays.value
    .filter((day) => draft.value[day])
    .map((day) => ({ day, status: draft.value[day] as AnswerStatus }))
  const result = await submit.run(days)
  if (result) {
    ui.showToast(t('dates.submitted'))
    await props.doc.refresh(['availability', 'trip'])
  }
}

const chooseError = computed(() => {
  const failure = choose.failure.value
  if (!failure) {
    return ''
  }
  if (failure.code === 'CONFIRM_REQUIRED') {
    return t('dates.confirmRequired')
  }
  return failure.message
})

async function chooseWindow(window: Window): Promise<void> {
  const result = await choose.run(window)
  if (result) {
    ui.showToast(t('dates.chosen'))
    await props.doc.reload()
    return
  }
  if (choose.failure.value?.code === 'CONFIRM_REQUIRED') {
    await nextTick()
    document.getElementById('dates-confirm')?.scrollIntoView({ block: 'center', behavior: 'smooth' })
  }
}

function choosePicked(): void {
  const picked = pickWindow.value
  if (picked) {
    void chooseWindow(picked)
  }
}

async function applyShorten(): Promise<void> {
  const days = shorterDays.value
  if (!days) {
    return
  }
  const result = await shorten.run(days)
  if (result) {
    shortenConfirm.value = false
    pickStart.value = ''
    pickEnd.value = ''
    ui.showToast(t('dates.shortenDone', { days }))
    await props.doc.reload()
  }
}

async function previewShift(): Promise<void> {
  impact.value = null
  if (!trip.value) {
    return
  }
  try {
    impact.value = await documentApi.previewShift(trip.value.id, shift.value.start, shift.value.end)
  } catch (failure) {
    ui.showToast((failure as Error).message)
  }
}

async function applyShift(): Promise<void> {
  const result = await shiftDates.run(shift.value.start, shift.value.end)
  if (result) {
    impact.value = null
    ui.showToast(t('dates.shifted'))
    await props.doc.reload()
  }
}
</script>

<template>
  <div class="ts-stack">
    <p class="ts-sub">
      {{ t('doc.tripClock') }} {{ trip?.zone }} · {{ trip?.days }} {{ t('doc.daysUnit') }} ·
      {{ trip?.start }} → {{ trip?.end }}
    </p>

    <template v-if="collecting">
      <div id="dates-grid" class="ts-stack">
        <h3>{{ t('dates.myReplies') }}</h3>
        <AnswerRow v-model="draft" :days="props.doc.candidateDays.value" />
        <div class="ts-row">
          <button type="button" class="ts-btn go" :disabled="submit.busy.value" @click="sendReplies">
            {{ t('dates.submit') }}
          </button>
          <span v-if="submit.error.value" class="ts-err-text">{{ submit.error.value }}</span>
        </div>
      </div>

      <div v-if="pending.length > 0" class="ts-why">
        {{ t('dates.pending') }}: {{ pending.map((member) => member.name).join('、') }}
      </div>
      <div v-if="props.doc.matches.value?.provisional" class="ts-why">{{ t('dates.provisional') }}</div>
      <div v-if="props.doc.matches.value?.expand" class="ts-why">{{ t('dates.expand') }}</div>

      <div id="dates-windows" class="ts-stack">
        <h3>{{ windowHeading }}</h3>
        <p v-if="windows.length === 0" class="ts-sub">{{ t('dates.noWindow') }}</p>
        <template v-else>
          <p v-if="!hasGoodWindow" class="ts-sub">{{ t('dates.noGoodHint') }}</p>
          <p v-else-if="organiser" class="ts-sub">{{ t('dates.windowsHint') }}</p>
        </template>
        <div v-for="(window, index) in windows" :key="window.start" class="ts-win" :class="{ top: index === 0 }">
          <div class="dates">{{ window.start }} → {{ window.end }}</div>
          <ToneBadge :value="window.grade" />
          <div class="sc">
            <ScoreBar :label="t('ideas.score')" :value="window.score" />
          </div>
          <button
            v-if="organiser"
            type="button"
            class="ts-btn go sm"
            :disabled="choose.busy.value || window.grade === 'UNAVAILABLE'"
            @click="chooseWindow(window)"
          >
            {{ t('dates.choose', { range: `${window.start.slice(5)}–${window.end.slice(5)}` }) }}
          </button>
          <div v-if="window.grade === 'PARTIAL'" class="ts-sub" style="flex-basis: 100%">
            {{ t('dates.partialHint') }}
          </div>
        </div>
      </div>

      <div v-if="shorterWindow && shorterDays && collecting" id="dates-shorter" class="ts-stack">
        <h3>{{ t('dates.shortenTitle') }}</h3>
        <div class="ts-win">
          <div class="dates">{{ shorterWindow.start }} → {{ shorterWindow.end }}</div>
          <ToneBadge :value="shorterWindow.grade" />
          <div class="sc">
            <ScoreBar :label="t('ideas.score')" :value="shorterWindow.score" />
            <div class="ts-sub">
              {{ t('dates.shortenLine', {
                days: shorterDays,
                grade: t(`grade.${shorterWindow.grade}`),
                score: shorterWindow.score.toFixed(1)
              }) }}
            </div>
          </div>
          <template v-if="organiser">
            <button
              v-if="!shortenConfirm"
              type="button"
              class="ts-btn go sm"
              :disabled="shorten.busy.value"
              @click="shortenConfirm = true"
            >
              {{ t('dates.shortenAction', { days: shorterDays }) }}
            </button>
            <template v-else>
              <div class="ts-sub" style="flex-basis: 100%">
                {{ t('dates.shortenConfirm', { from: trip?.days, to: shorterDays }) }}
              </div>
              <button type="button" class="ts-btn go sm" :disabled="shorten.busy.value" @click="applyShorten">
                {{ t('common.confirm') }}
              </button>
              <button type="button" class="ts-btn ghost sm" @click="shortenConfirm = false">
                {{ t('common.cancel') }}
              </button>
            </template>
            <span v-if="shorten.error.value" class="ts-err-text">{{ shorten.error.value }}</span>
          </template>
        </div>
      </div>

      <div v-if="organiser && windows.length > 0" id="dates-picker" class="ts-stack">
        <h3>{{ t('dates.pickTitle') }}</h3>
        <p class="ts-sub">{{ t('dates.pickHint', { days: trip?.days }) }}</p>
        <div class="ts-row">
          <label class="ts-field" style="margin: 0">
            <span class="ts-label">{{ t('dates.pickStart') }}</span>
            <input v-model="pickStart" type="date" :min="trip?.start" :max="trip?.end" />
          </label>
          <label class="ts-field" style="margin: 0">
            <span class="ts-label">{{ t('dates.pickEnd') }}</span>
            <input v-model="pickEnd" type="date" :min="trip?.start" :max="trip?.end" />
          </label>
        </div>
        <div v-if="pickWindow" class="ts-win">
          <div class="dates">{{ pickWindow.start }} → {{ pickWindow.end }}</div>
          <ToneBadge :value="pickWindow.grade" />
          <div class="sc">
            <ScoreBar :label="t('ideas.score')" :value="pickWindow.score" />
          </div>
          <button
            type="button"
            class="ts-btn go sm"
            :disabled="choose.busy.value || pickWindow.grade === 'UNAVAILABLE'"
            @click="choosePicked"
          >
            {{ t('dates.pickAction') }}
          </button>
          <div v-if="pickWindow.grade === 'PARTIAL'" class="ts-sub" style="flex-basis: 100%">
            {{ t('dates.partialHint') }}
          </div>
        </div>
        <span v-if="pickMessage" class="ts-err-text">{{ pickMessage }}</span>
      </div>

      <div v-if="organiser && (windows.length > 0 || shorterWindow)" class="ts-stack">
        <label id="dates-confirm" class="ts-check">
          <input v-model="confirmEarly" type="checkbox" />
          <span>{{ t('dates.confirmEarly') }}</span>
        </label>
        <span v-if="chooseError" class="ts-err-text">{{ chooseError }}</span>
        <span v-if="choose.conflict.value" class="ts-err-text">{{ t('errors.conflict') }}</span>
      </div>
    </template>

    <template v-else>
      <div class="ts-why">{{ trip?.start }} → {{ trip?.end }}</div>
    </template>

    <div v-if="organiser && trip?.state === 'SCHEDULING'" class="ts-stack">
      <h3>{{ t('dates.shiftTitle') }}</h3>
      <p class="ts-sub">{{ t('dates.shiftHint') }}</p>
      <div class="ts-row">
        <label class="ts-field" style="margin: 0">
          <span class="ts-label">{{ t('dates.newStart') }}</span>
          <input v-model="shift.start" type="date" />
        </label>
        <label class="ts-field" style="margin: 0">
          <span class="ts-label">{{ t('dates.newEnd') }}</span>
          <input v-model="shift.end" type="date" />
        </label>
        <button type="button" class="ts-btn" :disabled="!shift.start || !shift.end" @click="previewShift">
          {{ t('dates.preview') }}
        </button>
        <button type="button" class="ts-btn go" :disabled="!impact || shiftDates.busy.value" @click="applyShift">
          {{ t('dates.applyShift') }}
        </button>
      </div>
      <div v-if="impact" class="ts-why">
        <div>{{ t('dates.moved', { n: impact.moved.length }) }}</div>
        <div>{{ t('dates.unscheduled', { n: impact.unscheduled.length }) }}</div>
        <div v-for="warning in impact.warnings" :key="warning">{{ warning }}</div>
      </div>
      <span v-if="shiftDates.error.value" class="ts-err-text">{{ shiftDates.error.value }}</span>
    </div>
  </div>
</template>
