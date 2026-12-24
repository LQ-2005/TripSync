<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useUi } from '../../../app/stores/ui'
import { useMutation } from '../../../shared/composables/useMutation'
import { describeError, errorCode, quoted } from '../../../shared/api/client'
import ConflictCompare from '../../../shared/ui/ConflictCompare.vue'
import ScoreBar from '../../../shared/ui/ScoreBar.vue'
import ScoreChart from '../../../shared/ui/ScoreChart.vue'
import ToneBadge from '../../../shared/ui/ToneBadge.vue'
import type { Place, Proposal, ProposalInput, VoteChoice } from '../../../shared/api/types'
import ProposalComments from './ProposalComments.vue'
import { documentApi, uploadMedia } from '../api'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument; createInHeader?: boolean }>()
const emit = defineEmits<{ (event: 'schedule', proposalId: number): void }>()
const { t } = useI18n()
const ui = useUi()

const categories = ['SIGHTSEEING', 'FOOD', 'SHOPPING', 'ENTERTAINMENT', 'ACCOMMODATION', 'TRANSPORTATION', 'OTHER']
const periods = ['ANY', 'MORNING', 'NOON', 'AFTERNOON', 'EVENING', 'NIGHT']

const trip = computed(() => props.doc.trip.value)
const organiser = computed(() => trip.value?.role === 'ORGANISER')
const votingOpen = computed(() => trip.value?.state === 'COLLECTING' || trip.value?.state === 'SCHEDULING')
const proposals = computed(() => props.doc.proposals.value)

const editing = ref<Proposal | null>(null)
const duplicates = ref<string[]>([])
const formOpen = ref(false)
const form = ref<ProposalInput>(blank())
const placeQuery = ref('')
const places = ref<Place[]>([])
const placeError = ref('')
const coverError = ref('')
const confirmDelete = ref<number | null>(null)
const removeErrorId = ref<number | null>(null)

const chartLabels = computed(() => proposals.value.map((proposal) => proposal.activity.name ?? '—'))
const chartScores = computed(() =>
  proposals.value.map((proposal) => props.doc.votes.value[proposal.id]?.score ?? 0)
)

function blank(): ProposalInput {
  return {
    name: '',
    category: 'SIGHTSEEING',
    cityId: trip.value?.cities[0]?.id,
    location: '',
    durationMinutes: 60,
    period: 'ANY',
    description: '',
    link: '',
    confirmReset: false,
    allowDuplicate: false
  }
}

function openForm(proposal?: Proposal): void {
  editing.value = proposal ?? null
  form.value = proposal ? { ...proposal.activity, confirmReset: false, allowDuplicate: false } : blank()
  duplicates.value = []
  placeQuery.value = ''
  places.value = []
  placeError.value = ''
  coverError.value = ''
  formOpen.value = true
}

function openNew(): void {
  openForm()
}

defineExpose({ openNew })

async function searchPlaces(): Promise<void> {
  placeError.value = ''
  if (!placeQuery.value.trim()) {
    return
  }
  try {
    places.value = await documentApi.places(trip.value!.id, placeQuery.value)
    if (places.value.length === 0) {
      placeError.value = t('ideas.placeNone')
    }
  } catch (failure) {
    places.value = []
    placeError.value = errorCode(failure) === 'PLACES_UNAVAILABLE'
      ? t('ideas.placeUnavailable')
      : describeError(failure)
  }
}

function pickPlace(place: Place): void {
  form.value.name = place.name
  form.value.location = place.address || place.name
  form.value.placeId = place.placeId
  form.value.latitude = place.latitude
  form.value.longitude = place.longitude
  form.value.hours = place.hours
  places.value = []
}

async function pickCover(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) {
    return
  }
  placeError.value = ''
  coverError.value = ''
  try {
    form.value.coverId = await uploadMedia(file)
    ui.showToast(t('ideas.coverUploaded'))
  } catch (failure) {
    coverError.value = describeError(failure)
  } finally {
    input.value = ''
  }
}

function clearCover(): void {
  form.value.coverId = undefined
  coverError.value = ''
}

function closeForm(): void {
  formOpen.value = false
  editing.value = null
  form.value = blank()
}

const save = useMutation(
  (context, input: ProposalInput) =>
    editing.value
      ? documentApi.updateProposal(trip.value!.id, context, editing.value.id, input)
      : documentApi.createProposal(trip.value!.id, context, input),
  {
    ifMatch: () => editing.value?.version,
    idempotent: true
  }
)

const remove = useMutation((context, proposal: Proposal) =>
  documentApi.deleteProposal(
    trip.value!.id,
    { headers: { ...context.headers, 'If-Match': quoted(proposal.version) } },
    proposal.id
  )
)

async function autoLocate(): Promise<void> {
  if (form.value.latitude !== undefined && form.value.longitude !== undefined) {
    return
  }
  const city = form.value.cityId ? cityName(form.value.cityId) : ''
  const text = (form.value.name || form.value.location || '').trim()
  const query = [city === '—' ? '' : city, text].filter(Boolean).join(' ').trim()
  if (!query) {
    return
  }
  try {
    const found = await documentApi.places(trip.value!.id, query)
    const hit = found.find((place) => place.latitude !== undefined && place.longitude !== undefined)
    if (hit) {
      form.value.placeId = form.value.placeId || hit.placeId
      form.value.latitude = hit.latitude
      form.value.longitude = hit.longitude
      if (!form.value.hours) {
        form.value.hours = hit.hours
      }
    }
  } catch {
    // Saving without coordinates is still allowed; the map lens explains how to add them.
  }
}

async function submit(): Promise<void> {
  await autoLocate()
  const result = await save.run(form.value)
  if (result) {
    ui.showToast(editing.value ? t('ideas.updated') : t('ideas.created'))
    closeForm()
    await props.doc.refresh(['proposals', 'votes', 'plan'])
    return
  }
  if (save.failure.value?.code === 'DUPLICATE_PROPOSAL') {
    duplicates.value = save.failure.value.warnings
    form.value.allowDuplicate = true
  }
}

async function destroy(proposal: Proposal): Promise<void> {
  if (confirmDelete.value !== proposal.id) {
    confirmDelete.value = proposal.id
    removeErrorId.value = null
    remove.reset()
    return
  }
  confirmDelete.value = null
  removeErrorId.value = proposal.id
  await remove.run(proposal)
  if (!remove.failure.value) {
    removeErrorId.value = null
    ui.showToast(t('ideas.deleted'))
    await props.doc.refresh(['proposals', 'votes', 'plan', 'review'])
  }
}

function removeMessage(proposal: Proposal): string {
  if (removeErrorId.value !== proposal.id || !remove.failure.value) {
    return ''
  }
  return errorCode(remove.failure.value) === 'PROPOSAL_IN_USE'
    ? t('ideas.deleteInUse')
    : (remove.error.value ?? '')
}

function takeServer(): void {
  save.reset()
  const latest = editing.value
    ? props.doc.proposals.value.find((proposal) => proposal.id === editing.value?.id)
    : undefined
  if (latest) {
    editing.value = latest
    form.value = { ...latest.activity, confirmReset: false, allowDuplicate: false }
  } else {
    closeForm()
  }
}

async function vote(proposalId: number, choice: VoteChoice): Promise<void> {
  try {
    props.doc.votes.value = {
      ...props.doc.votes.value,
      [proposalId]: await documentApi.vote(trip.value!.id, proposalId, choice)
    }
    await props.doc.refresh(['votes'])
  } catch (failure) {
    ui.showToast((failure as Error).message)
  }
}

async function withdraw(proposalId: number): Promise<void> {
  try {
    props.doc.votes.value = {
      ...props.doc.votes.value,
      [proposalId]: await documentApi.withdrawVote(trip.value!.id, proposalId)
    }
    await props.doc.refresh(['votes'])
  } catch (failure) {
    ui.showToast((failure as Error).message)
  }
}

function canEdit(proposal: Proposal): boolean {
  return organiser.value || (props.doc.myMemberId.value !== null && proposal.authorId === props.doc.myMemberId.value)
}

function authorName(authorId: number): string {
  return props.doc.members.value.find((member) => member.id === authorId)?.name ?? `#${authorId}`
}

function cityName(cityId?: number): string {
  return trip.value?.cities.find((city) => city.id === cityId)?.name ?? '—'
}
</script>

<template>
  <div class="ts-stack">
    <div id="ideas-form">
      <div v-if="!createInHeader" class="ts-row" style="margin-bottom: 8px">
        <button type="button" class="ts-btn go" @click="formOpen ? closeForm() : openForm()">
          {{ formOpen ? t('common.cancel') : t('ideas.newProposal') }}
        </button>
        <span v-if="save.error.value" class="ts-err-text">{{ save.error.value }}</span>
      </div>

      <div
        v-if="formOpen"
        :class="{ 'ts-veil': !!editing }"
        @click.self="editing ? closeForm() : undefined"
      >
      <form class="ts-card ts-stack" :class="{ 'ts-modal-card': !!editing }" @submit.prevent="submit">
      <ConflictCompare
        v-if="save.conflict.value"
        :mine="`${form.name ?? ''} · ${form.location ?? ''} · ${form.durationMinutes ?? ''} min`"
        :theirs="`${editing?.activity.name ?? ''} · ${editing?.activity.location ?? ''} · ${editing?.activity.durationMinutes ?? ''} min`"
        :current="save.conflict.value.current"
        :mine-revision="save.conflict.value.mine"
        @keep="save.reset()"
        @take="takeServer"
      />
      <div class="ts-row">
        <h3 style="margin: 0">{{ editing ? t('ideas.editProposal') : t('ideas.newProposal') }}</h3>
        <span class="ts-push"></span>
        <button type="button" class="ts-btn ghost sm" :aria-label="t('common.cancel')" @click="closeForm">✕</button>
      </div>
      <div v-if="duplicates.length > 0" class="ts-why">{{ t('ideas.duplicate', { list: duplicates.join('; ') }) }}</div>
      <div class="ts-row">
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('ideas.placeSearch') }}</span>
          <input v-model="placeQuery" :placeholder="t('ideas.placeHint')" @keydown.enter.prevent="searchPlaces" />
        </label>
        <button type="button" class="ts-btn sm" @click="searchPlaces">{{ t('ideas.placeLookup') }}</button>
      </div>
      <span v-if="placeError" class="ts-sub">{{ placeError }}</span>
      <div v-if="places.length > 0" class="ts-card ts-stack">
        <button
          v-for="place in places"
          :key="place.placeId || place.name"
          type="button"
          class="ts-btn ghost sm"
          @click="pickPlace(place)"
        >
          {{ place.name }} <span class="ts-sub">{{ place.address }}</span>
        </button>
      </div>
      <div class="ts-row">
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('ideas.name') }}</span>
          <input v-model="form.name" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('ideas.category') }}</span>
          <select v-model="form.category">
            <option v-for="category in categories" :key="category" :value="category">
              {{ t(`category.${category}`) }}
            </option>
          </select>
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('ideas.city') }}</span>
          <select v-model.number="form.cityId">
            <option v-for="city in trip?.cities" :key="city.id" :value="city.id">{{ city.name }}</option>
          </select>
        </label>
      </div>
      <div class="ts-row">
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('ideas.location') }}</span>
          <input v-model="form.location" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('ideas.duration') }}</span>
          <input v-model.number="form.durationMinutes" type="number" min="1" required />
        </label>
        <label class="ts-field">
          <span class="ts-label">{{ t('ideas.period') }}</span>
          <select v-model="form.period">
            <option v-for="period in periods" :key="period" :value="period">{{ t(`period.${period}`) }}</option>
          </select>
        </label>
      </div>
      <div class="ts-row">
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('ideas.description') }}</span>
          <input v-model="form.description" />
        </label>
        <label class="ts-field" style="flex: 1">
          <span class="ts-label">{{ t('ideas.link') }}</span>
          <input v-model="form.link" placeholder="https://…" />
        </label>
      </div>
      <div class="ts-cover-field">
        <span class="ts-label">{{ t('ideas.cover') }}</span>
        <div class="ts-cover-row">
          <div class="ts-cover-preview" :class="{ empty: !form.coverId }">
            <img v-if="form.coverId" :src="`/api/v1/media/${form.coverId}`" :alt="t('ideas.cover')" />
            <span v-else>{{ t('ideas.coverHint') }}</span>
          </div>
          <div class="ts-cover-actions">
            <div class="ts-row">
              <label class="ts-btn sm" style="cursor: pointer">
                {{ form.coverId ? t('ideas.coverReplace') : t('ideas.coverChoose') }}
                <input
                  type="file"
                  accept="image/png,image/jpeg,image/gif,image/webp"
                  hidden
                  @change="pickCover"
                />
              </label>
              <button v-if="form.coverId" type="button" class="ts-btn ghost sm" @click="clearCover">
                {{ t('ideas.coverRemove') }}
              </button>
            </div>
            <span v-if="coverError" class="ts-err-text">{{ coverError }}</span>
            <span v-else class="ts-sub">{{ t('ideas.coverHint') }}</span>
          </div>
        </div>
      </div>
      <label v-if="editing" class="ts-check">
        <input v-model="form.confirmReset" type="checkbox" />
        <span>{{ t('ideas.resetVotes') }}</span>
      </label>
      <span v-if="createInHeader && save.error.value" class="ts-err-text">{{ save.error.value }}</span>
      <div class="ts-row">
        <button type="submit" class="ts-btn go" :disabled="save.busy.value">
          {{ editing ? t('ideas.saveChanges') : t('ideas.create') }}
        </button>
        <button type="button" class="ts-btn" @click="closeForm">{{ t('common.cancel') }}</button>
      </div>
      </form>
      </div>
    </div>

    <div v-if="proposals.length > 0" class="ts-stack">
      <h3>{{ t('ideas.chart') }}</h3>
      <ScoreChart :labels="chartLabels" :scores="chartScores" :turnouts="[]" />
    </div>

    <div class="ts-plist">
      <p v-if="proposals.length === 0" class="ts-sub">{{ t('ideas.noProposals') }}</p>
      <article v-for="proposal in proposals" :key="proposal.id" :id="`proposal-${proposal.id}`" class="ts-prop">
        <div v-if="proposal.activity.coverId" class="ts-prop-cover">
          <img
            :src="`/api/v1/media/${proposal.activity.coverId}`"
            :alt="proposal.activity.name"
            loading="lazy"
          />
        </div>
        <div class="ts-prop-body">
        <div class="ts-row">
          <span class="nm">{{ proposal.activity.name }}</span>
          <span class="ts-badge mute">{{ t(`category.${proposal.activity.category}`) }}</span>
          <span v-if="proposal.source !== 'MANUAL'" class="ts-ai-tag">{{ t('panel.aiTag') }}</span>
          <span class="ts-push ts-sub">v{{ proposal.version }}</span>
        </div>
        <div class="ts-sub">
          {{ cityName(proposal.activity.cityId) }} · {{ proposal.activity.location }} ·
          {{ proposal.activity.durationMinutes }} min
          <span v-if="proposal.activity.period && proposal.activity.period !== 'ANY'">
            · {{ t(`period.${proposal.activity.period}`) }}
          </span>
          · {{ t('ideas.author') }} {{ authorName(proposal.authorId) }}
        </div>
        <div v-if="proposal.activity.description" class="ts-sub">{{ proposal.activity.description }}</div>
        <a v-if="proposal.activity.link" :href="proposal.activity.link" target="_blank" rel="noreferrer">
          {{ proposal.activity.link }}
        </a>

        <template v-if="props.doc.votes.value[proposal.id]">
          <div class="ts-row" style="margin-top: 8px">
            <ToneBadge :value="props.doc.votes.value[proposal.id].grade" />
            <span class="ts-sub">
              {{ t('ideas.turnout') }} {{ Math.round(props.doc.votes.value[proposal.id].turnout * 100) }}%
            </span>
            <span v-if="props.doc.votes.value[proposal.id].score !== undefined" class="ts-sub">
              {{ t('ideas.score') }} {{ props.doc.votes.value[proposal.id].score?.toFixed(1) }}
            </span>
          </div>
          <ScoreBar
            v-if="props.doc.votes.value[proposal.id].score !== undefined"
            :label="t('ideas.score')"
            :value="props.doc.votes.value[proposal.id].score ?? 0"
          />
          <div class="ts-votes">
            <span
              v-for="ballot in props.doc.votes.value[proposal.id].ballots"
              :key="ballot.member.id"
              class="ts-vote"
              :class="[
                ballot.choice === 'INTERESTED' ? 'int' : ballot.choice === 'NEUTRAL' ? 'neu' : 'ag',
                { mine: ballot.member.id === props.doc.myMemberId.value }
              ]"
            >
              {{ ballot.member.name }} · {{ t(`choice.${ballot.choice}`) }}
            </span>
            <span v-if="props.doc.votes.value[proposal.id].ballots.length === 0" class="ts-sub">
              {{ t('ideas.votes') }}: —
            </span>
          </div>
          <div v-if="props.doc.votes.value[proposal.id].missing.length > 0" class="ts-sub">
            {{ t('ideas.missing') }}:
            {{ props.doc.votes.value[proposal.id].missing.map((member) => member.name).join('、') }}
          </div>
        </template>

        <div class="ts-row" style="margin-top: 8px">
          <template v-if="votingOpen">
            <button
              type="button"
              class="ts-btn sm"
              :class="{ go: props.doc.myVotes.value[proposal.id] === 'INTERESTED' }"
              @click="vote(proposal.id, 'INTERESTED')"
            >
              {{ t('choice.INTERESTED') }}
            </button>
            <button
              type="button"
              class="ts-btn sm"
              :class="{ go: props.doc.myVotes.value[proposal.id] === 'NEUTRAL' }"
              @click="vote(proposal.id, 'NEUTRAL')"
            >
              {{ t('choice.NEUTRAL') }}
            </button>
            <button
              type="button"
              class="ts-btn sm"
              :class="{ go: props.doc.myVotes.value[proposal.id] === 'AGAINST' }"
              @click="vote(proposal.id, 'AGAINST')"
            >
              {{ t('choice.AGAINST') }}
            </button>
            <button
              v-if="props.doc.myVotes.value[proposal.id]"
              type="button"
              class="ts-btn ghost sm"
              @click="withdraw(proposal.id)"
            >
              {{ t('ideas.withdraw') }}
            </button>
          </template>
          <span v-else class="ts-sub">{{ t('ideas.votingClosed') }}</span>
          <span class="ts-push"></span>
          <button
            v-if="trip?.state === 'SCHEDULING' || trip?.state === 'ONGOING'"
            type="button"
            class="ts-btn sm"
            @click="emit('schedule', proposal.id)"
          >
            {{ t('ideas.schedule') }}
          </button>
          <button v-if="canEdit(proposal)" type="button" class="ts-btn sm" @click="openForm(proposal)">
            {{ t('common.edit') }}
          </button>
          <button v-if="canEdit(proposal)" type="button" class="ts-btn danger sm" @click="destroy(proposal)">
            {{ confirmDelete === proposal.id ? t('ideas.deleteConfirm') : t('common.delete') }}
          </button>
          <button
            v-if="confirmDelete === proposal.id"
            type="button"
            class="ts-btn ghost sm"
            @click="confirmDelete = null"
          >
            {{ t('common.cancel') }}
          </button>
          <span v-if="removeMessage(proposal)" class="ts-err-text">{{ removeMessage(proposal) }}</span>
        </div>
        <ProposalComments :doc="props.doc" :proposal-id="proposal.id" />
        </div>
      </article>
    </div>

    <div v-if="props.doc.hotPool.value.length > 0" id="pool" class="ts-poolbox">
      <h3>{{ t('ideas.pool') }}</h3>
      <div class="ts-stack">
        <div v-for="proposal in props.doc.hotPool.value" :key="proposal.id" class="ts-row">
          <span>{{ proposal.activity.name }}</span>
          <ToneBadge :value="props.doc.votes.value[proposal.id]?.grade ?? 'WAITING'" />
          <button type="button" class="ts-btn go sm ts-push" @click="emit('schedule', proposal.id)">
            {{ t('ideas.schedule') }}
          </button>
        </div>
      </div>
    </div>
  </div>
</template>
