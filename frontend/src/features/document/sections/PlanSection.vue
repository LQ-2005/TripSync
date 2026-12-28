<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useUi } from '../../../app/stores/ui'
import { quoted } from '../../../shared/api/client'
import { useMutation } from '../../../shared/composables/useMutation'
import WarningList from '../../../shared/ui/WarningList.vue'
import ConflictCompare from '../../../shared/ui/ConflictCompare.vue'
import { warningText } from '../../../shared/warnings'
import type { Item, Slot, Warning } from '../../../shared/api/types'
import { documentApi } from '../api'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument; scheduleProposalId: number | null; createInHeader?: boolean }>()
const { t } = useI18n()
const ui = useUi()

const trip = computed(() => props.doc.trip.value)
const editable = computed(() => trip.value?.state === 'SCHEDULING' || trip.value?.state === 'ONGOING')
const proposals = computed(() => props.doc.proposals.value)

const editing = ref<Item | null>(null)
const formOpen = ref(false)
const acknowledged = ref<string[]>([])
const draftWarnings = ref<Warning[]>([])
const slot = ref<Slot>(blankSlot())
const removeErrorId = ref<number | null>(null)

const grouped = computed(() => {
  const items = [...(props.doc.itinerary.value?.items ?? [])]
  items.sort((left, right) => (left.slot.start?.local ?? '').localeCompare(right.slot.start?.local ?? ''))
  const days = new Map<string, Item[]>()
  for (const item of items) {
    const day = item.slot.start?.local?.slice(0, 10) ?? '—'
    days.set(day, [...(days.get(day) ?? []), item])
  }
  return [...days.entries()]
})

function blankSlot(): Slot {
  return {
    proposalId: undefined,
    start: { cityId: trip.value?.cities[0]?.id, place: '', local: '', zone: trip.value?.zone, offset: '' },
    end: { cityId: trip.value?.cities[0]?.id, place: '', local: '', zone: trip.value?.zone, offset: '' },
    notes: '',
    acknowledge: []
  }
}

function openForm(item?: Item, proposalId?: number): void {
  save.reset()
  editing.value = item ?? null
  slot.value = item
    ? {
        proposalId: item.slot.proposalId,
        start: { ...item.slot.start },
        end: { ...item.slot.end },
        notes: item.slot.notes ?? ''
      }
    : { ...blankSlot(), proposalId: proposalId }
  draftWarnings.value = []
  acknowledged.value = []
  formOpen.value = true
}

function openNew(): void {
  openForm()
}

defineExpose({ openNew })

function closeForm(): void {
  save.reset()
  formOpen.value = false
  editing.value = null
  slot.value = blankSlot()
  draftWarnings.value = []
  acknowledged.value = []
}

watch(
  () => props.scheduleProposalId,
  (proposalId) => {
    if (proposalId !== null) {
      openForm(undefined, proposalId)
    }
  }
)

function payload(): Slot {
  return {
    proposalId: slot.value.proposalId,
    start: { ...slot.value.start, offset: slot.value.start?.offset || undefined },
    end: { ...slot.value.end, offset: slot.value.end?.offset || undefined },
    notes: slot.value.notes || undefined,
    acknowledge: acknowledged.value
  }
}

const save = useMutation(
  (context, value: Slot) =>
    editing.value
      ? documentApi.updateItem(trip.value!.id, context, editing.value.id, value)
      : documentApi.createItem(trip.value!.id, context, value),
  { ifMatch: () => editing.value?.version, idempotent: true }
)

const remove = useMutation((context, item: Item) =>
  documentApi.deleteItem(trip.value!.id, { headers: { ...context.headers, 'If-Match': quoted(item.version) } }, item.id)
)

// A late validation response must never label another item or a revised draft.
let validationId = 0
watch(slot, () => {
  validationId++
  acknowledged.value = []
  draftWarnings.value = []
  if (save.failure.value?.code === 'SCHEDULE_CONFLICT') save.reset()
}, { deep: true, flush: 'sync' })

const overlappingItems = computed(() => {
  const ids = new Set(draftWarnings.value
    .filter(warning => warning.id.startsWith('OVERLAP-'))
    .flatMap(warning => warning.itemIds))
  return (props.doc.itinerary.value?.items ?? [])
    .filter(item => ids.has(item.id) && item.id !== editing.value?.id)
})

// The named overlap alert replaces its generic code row, leaving room for the save controls.
const visibleWarnings = computed(() => draftWarnings.value.filter(warning =>
  !warning.id.startsWith('OVERLAP-') || !overlappingItems.value.some(item => warning.itemIds.includes(item.id))
))

async function check(manual = true): Promise<void> {
  const id = ++validationId
  draftWarnings.value = []
  try {
    const result = await documentApi.validateSlot(trip.value!.id, payload(), editing.value?.id)
    if (id !== validationId) return
    draftWarnings.value = result.warnings
    acknowledged.value = []
    if (manual) ui.showToast(t('plan.checked', { version: result.planVersion }))
  } catch (failure) {
    if (id === validationId) ui.showToast((failure as Error).message)
  }
}

async function submit(): Promise<void> {
  const id = ++validationId
  const result = await save.run(payload())
  if (id !== validationId && !result) return
  if (result) {
    ui.showToast(editing.value ? t('plan.updated') : t('plan.added'))
    closeForm()
    await props.doc.refresh(['plan', 'trip'])
    return
  }
  if (save.failure.value?.code === 'SCHEDULE_CONFLICT') {
    await check(false)
    return
  }
  if (save.failure.value?.code === 'ACK_REQUIRED') {
    const ids = save.failure.value.warnings
    let resolved: Warning[] = []
    try {
      const check = await documentApi.validateSlot(trip.value!.id, payload(), editing.value?.id)
      resolved = check.warnings
    } catch {
      resolved = []
    }
    if (id !== validationId) return
    draftWarnings.value = ids.map((id) => {
      const known = resolved.find((warning) => warning.id === id)
      return known ?? { id, level: 'WARNING' as const, message: t('plan.acknowledge'), itemIds: [] }
    })
    acknowledged.value = []
  }
}

async function destroy(item: Item): Promise<void> {
  removeErrorId.value = null
  await remove.run(item)
  if (!remove.failure.value) {
    ui.showToast(t('plan.removed'))
    await props.doc.refresh(['plan', 'trip'])
  } else {
    removeErrorId.value = item.id
  }
}

function proposalName(id?: number): string {
  return proposals.value.find((proposal) => proposal.id === id)?.activity.name ?? `#${id ?? '—'}`
}

function cityName(id?: number): string {
  return trip.value?.cities.find((city) => city.id === id)?.name ?? '—'
}

function warningsFor(item: Item): Warning[] {
  return props.doc.warnings.value.filter((warning) => warning.itemIds.includes(item.id))
}

function toneFor(item: Item): string {
  const levels = warningsFor(item).map((warning) => warning.level)
  if (levels.includes('ERROR')) {
    return 'err'
  }
  if (levels.includes('WARNING')) {
    return 'warn'
  }
  return ''
}
</script>

<template>
  <div class="ts-stack">
    <div id="plan-form">
      <div v-if="!createInHeader" class="ts-row" style="margin-bottom: 8px">
        <button v-if="editable" type="button" class="ts-btn go" @click="formOpen ? closeForm() : openForm()">
          {{ formOpen ? t('common.cancel') : t('plan.addItem') }}
        </button>
        <span class="ts-sub">
          {{ t('doc.revPlan') }} v{{ props.doc.itinerary.value?.planVersion ?? 0 }} ·
          {{ t('plan.items', { n: props.doc.itinerary.value?.items.length ?? 0 }) }}
        </span>
      </div>

      <div
        v-if="formOpen"
        :class="{ 'ts-veil': !!editing }"
        @click.self="editing ? closeForm() : undefined"
      >
      <form class="ts-card ts-stack" :class="{ 'ts-modal-card': !!editing }" @submit.prevent="submit">
      <div class="ts-row">
        <h3 style="margin: 0">{{ editing ? t('plan.editItem') : t('plan.addItem') }}</h3>
        <span class="ts-push"></span>
        <button type="button" class="ts-btn ghost sm" :aria-label="t('common.cancel')" @click="closeForm">✕</button>
      </div>
      <div class="ts-row">
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('plan.proposal') }}</span>
          <select v-model.number="slot.proposalId" required>
            <option :value="undefined">—</option>
            <option v-for="proposal in proposals" :key="proposal.id" :value="proposal.id">
              {{ proposal.activity.name }} ({{ proposal.activity.durationMinutes }} min)
            </option>
          </select>
        </label>
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('plan.notes') }}</span>
          <input v-model="slot.notes" />
        </label>
      </div>
      <div class="ts-row">
        <label class="ts-field">
          <span class="ts-label">{{ t('plan.startCity') }}</span>
          <select v-model.number="slot.start!.cityId">
            <option v-for="city in trip?.cities" :key="city.id" :value="city.id">{{ city.name }}</option>
          </select>
        </label>
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('plan.startPlace') }}</span>
          <input v-model="slot.start!.place" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('plan.startLocal') }}</span>
          <input v-model="slot.start!.local" type="datetime-local" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('plan.zone') }}</span>
          <input v-model="slot.start!.zone" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('plan.offset') }}</span>
          <input v-model="slot.start!.offset" placeholder="+09:00" />
        </label>
      </div>
      <div class="ts-row">
        <label class="ts-field">
          <span class="ts-label">{{ t('plan.endCity') }}</span>
          <select v-model.number="slot.end!.cityId">
            <option v-for="city in trip?.cities" :key="city.id" :value="city.id">{{ city.name }}</option>
          </select>
        </label>
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('plan.endPlace') }}</span>
          <input v-model="slot.end!.place" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('plan.endLocal') }}</span>
          <input v-model="slot.end!.local" type="datetime-local" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('plan.zone') }}</span>
          <input v-model="slot.end!.zone" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('plan.offset') }}</span>
          <input v-model="slot.end!.offset" placeholder="+09:00" />
        </label>
      </div>
      <div class="ts-sub">{{ t('plan.offsetHint') }}</div>

      <ConflictCompare
        v-if="save.conflict.value"
        :mine="`${slot.proposalId ?? '—'} · ${slot.start?.local ?? ''} → ${slot.end?.local ?? ''}`"
        :theirs="`${trip?.title ?? ''}`"
        :current="save.conflict.value.current"
        :mine-revision="save.conflict.value.mine"
        @keep="save.reset()"
        @take="closeForm(); props.doc.reload()"
      />
      <div v-if="overlappingItems.length" class="ts-err-text" role="alert">
        <strong>{{ t('plan.overlapWith') }}</strong>
        <div v-for="item in overlappingItems" :key="item.id">
          {{ proposalName(item.slot.proposalId) }} · #{{ item.id }} ·
          {{ item.slot.start?.local?.replace('T', ' ') }} ({{ item.slot.start?.zone }}) →
          {{ item.slot.end?.local?.replace('T', ' ') }} ({{ item.slot.end?.zone }})
        </div>
      </div>
      <WarningList v-if="visibleWarnings.length > 0" v-model="acknowledged" :warnings="visibleWarnings" acknowledge />

      <span v-if="save.error.value && !overlappingItems.length" class="ts-err-text">{{ save.error.value }}</span>
      <div class="ts-row">
        <button type="button" class="ts-btn" @click="check()">{{ t('plan.check') }}</button>
        <button type="submit" class="ts-btn go" :disabled="save.busy.value">
          {{ editing ? t('common.save') : t('common.add') }}
        </button>
        <button type="button" class="ts-btn" @click="closeForm">{{ t('common.cancel') }}</button>
      </div>
    </form>
      </div>
    </div>

    <div id="plan-conflicts" class="ts-stack">
      <WarningList :warnings="props.doc.warnings.value" />
    </div>

    <p v-if="grouped.length === 0" class="ts-sub">{{ t('plan.empty') }}</p>

    <div v-for="[day, items] in grouped" :key="day" class="ts-day">
      <div class="ts-day-h">
        <b>{{ day }}</b>
        <span class="ts-sub">{{ t('plan.items', { n: items.length }) }}</span>
      </div>
      <div v-for="item in items" :id="`item-${item.id}`" :key="item.id" class="ts-item" :class="toneFor(item)">
        <div class="tm">
          {{ item.slot.start?.local?.slice(11) }} → {{ item.slot.end?.local?.slice(11) }}
          <div class="ts-sub">{{ item.slot.start?.zone }}</div>
        </div>
        <div>
          <div class="tt">{{ proposalName(item.slot.proposalId) }}</div>
          <div class="ts-sub">
            {{ cityName(item.slot.start?.cityId) }} · {{ item.slot.start?.place }} →
            {{ cityName(item.slot.end?.cityId) }} · {{ item.slot.end?.place }}
          </div>
          <div v-if="item.slot.notes" class="ts-sub">{{ item.slot.notes }}</div>
          <div v-for="warning in warningsFor(item)" :key="warning.id" class="ts-issue" :class="warning.level">
            <span class="ts-lv" :class="warning.level">{{ t(`level.${warning.level}`) }}</span>
            <span class="ts-issue-body">{{ warningText(warning, t) }}</span>
          </div>
          <div v-if="editable" class="tr">
            <button type="button" class="ts-btn sm" @click="openForm(item)">{{ t('common.edit') }}</button>
            <button type="button" class="ts-btn danger sm" @click="destroy(item)">{{ t('common.remove') }}</button>
            <span class="ts-sub">v{{ item.version }}</span>
            <span v-if="removeErrorId === item.id && remove.error.value" class="ts-err-text">
              {{ remove.error.value }}
            </span>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>
