<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useUi } from '../../../app/stores/ui'
import { describeError } from '../../../shared/api/client'
import { warningText } from '../../../shared/warnings'
import { useMutation } from '../../../shared/composables/useMutation'
import type { Candidate, Change, ChatMessage, Job, PlanRequest, Snapshot, Warning } from '../../../shared/api/types'
import { documentApi } from '../api'
import type { TripDocument } from '../useTripDocument'

/**
 * M08 assistant panel: scope line, suggestion chips, background job, candidate cards
 * (preview → confirm → apply), shared snapshots and the private thread. Nothing is applied
 * without an explicit confirmation in the card.
 */
const props = defineProps<{ doc: TripDocument }>()
const { t } = useI18n()
const ui = useUi()
const router = useRouter()

const scope = ref('all')
const instruction = ref('')
const preserveExisting = ref(false)
const allowNew = ref(false)
const pace = ref('BALANCED')
const hours = ref('09:00-18:00')
const maxPerDay = ref<number | undefined>(undefined)

const messages = ref<ChatMessage[]>([])
const chatText = ref('')
const chatBusy = ref(false)
const jobs = ref<Job[]>([])
const activeJob = ref<Job | null>(null)
const jobError = ref('')
const candidates = ref<Candidate[]>([])
const shares = ref<Snapshot[]>([])
const error = ref('')
const loading = ref(false)
const openConfirm = ref<string | null>(null)
const confirmClear = ref(false)
const acked = ref<Record<string, string[]>>({})
let jobTimer: number | undefined

const tripId = computed(() => props.doc.trip.value?.id)
const days = computed(() => props.doc.itinerary.value?.days ?? [])
const items = computed(() => props.doc.itinerary.value?.items ?? [])
const writable = computed(() => {
  const state = props.doc.trip.value?.state
  return state === 'SCHEDULING' || state === 'ONGOING'
})
const closed = computed(() => {
  const state = props.doc.trip.value?.state
  return state === 'COMPLETED' || state === 'CANCELLED'
})

const chips = computed(() => [
  { key: 'fix', label: t('panel.chipsFix'), text: t('panel.chipsFixText') },
  { key: 'pool', label: t('panel.chipsPool'), text: t('panel.chipsPoolText') },
  { key: 'relax', label: t('panel.chipsRelax', { n: dayNumber() }), text: t('panel.chipsRelaxText') },
  { key: 'why', label: t('panel.chipsWhy'), text: t('panel.chipsWhyText') },
  { key: 'check', label: t('panel.chipsCheck'), text: t('panel.chipsCheckText') }
])

function dayNumber(): number {
  if (scope.value === 'all') {
    return 1
  }
  const index = days.value.indexOf(scope.value)
  return index >= 0 ? index + 1 : 1
}

async function loadThread(): Promise<void> {
  if (!tripId.value) {
    return
  }
  try {
    messages.value = await documentApi.thread(tripId.value)
  } catch {
    messages.value = []
  }
}

async function loadJobs(): Promise<void> {
  if (!tripId.value) {
    return
  }
  try {
    jobs.value = await documentApi.jobs(tripId.value)
  } catch {
    jobs.value = []
  }
}

async function loadCandidates(): Promise<void> {
  if (!tripId.value) {
    return
  }
  try {
    candidates.value = await documentApi.candidates(tripId.value)
  } catch {
    candidates.value = []
  }
}

async function loadShares(): Promise<void> {
  if (!tripId.value) {
    return
  }
  try {
    shares.value = await documentApi.shares(tripId.value)
  } catch {
    shares.value = []
  }
}

async function loadAll(): Promise<void> {
  loading.value = true
  await Promise.all([loadThread(), loadJobs(), loadCandidates(), loadShares()])
  loading.value = false
}

function useChip(text: string): void {
  instruction.value = text
}

const ask = useMutation(() => documentApi.ask(tripId.value!, {
  text: chatText.value,
  day: scope.value === 'all' ? undefined : scope.value
}))

async function sendChat(): Promise<void> {
  if (!chatText.value.trim() || chatBusy.value) {
    return
  }
  chatBusy.value = true
  error.value = ''
  const reply = await ask.run()
  chatBusy.value = false
  if (reply) {
    chatText.value = ''
    await loadThread()
  } else if (ask.error.value) {
    error.value = ask.error.value
  }
}

function requestClear(): void {
  if (!confirmClear.value) {
    confirmClear.value = true
    return
  }
  confirmClear.value = false
  void clearThread()
}

function goManual(): void {
  void router.push({ hash: '#plan-form' })
}

async function clearThread(): Promise<void> {
  if (!tripId.value) {
    return
  }
  try {
    await documentApi.clearThread(tripId.value)
    await Promise.all([loadThread(), loadJobs()])
  } catch (failure) {
    error.value = describeError(failure)
  }
}

const createJob = useMutation((context, plan: PlanRequest) => documentApi.createJob(tripId.value!, context, plan), {
  idempotent: true
})

async function generate(): Promise<void> {
  if (!tripId.value || jobError.value === 'busy') {
    return
  }
  if (!instruction.value.trim()) {
    jobError.value = t('agent.instructionRequired')
    return
  }
  jobError.value = ''
  const plan: PlanRequest = {
    mode: scope.value === 'all' ? 'FULL' : 'LOCAL',
    source: 'AGENT',
    instruction: instruction.value,
    day: scope.value === 'all' ? undefined : scope.value,
    preserve: preserveExisting.value ? items.value.map((item) => item.id) : undefined,
    allowNew: allowNew.value,
    pace: pace.value,
    hours: hours.value,
    maxPerDay: maxPerDay.value
  }
  const job = await createJob.run(plan)
  if (!job) {
    jobError.value = createJob.error.value || t('errors.generic')
    return
  }
  activeJob.value = job
  await loadJobs()
  pollJob(job.id)
}

function pollJob(jobId: number): void {
  if (jobTimer) {
    window.clearInterval(jobTimer)
  }
  const tick = async (): Promise<void> => {
    if (!tripId.value) {
      return
    }
    try {
      const list = await documentApi.jobs(tripId.value)
      jobs.value = list
      const job = list.find((entry) => entry.id === jobId)
      if (!job) {
        return
      }
      activeJob.value = job
      if (job.state !== 'PENDING' && job.state !== 'RUNNING') {
        if (jobTimer) {
          window.clearInterval(jobTimer)
          jobTimer = undefined
        }
        if (job.state === 'COMPLETED') {
          await Promise.all([loadCandidates(), loadShares()])
        } else if (job.state === 'FAILED') {
          jobError.value = job.error || 'FAILED'
        }
      }
    } catch {
      // Keep polling; the next tick or manual refresh reports the real error.
    }
  }
  void tick()
  jobTimer = window.setInterval(() => void tick(), 1500)
}

async function cancelJob(job: Job): Promise<void> {
  if (!tripId.value) {
    return
  }
  try {
    activeJob.value = await documentApi.cancelJob(tripId.value, job.id)
    await loadJobs()
  } catch (failure) {
    jobError.value = describeError(failure)
  }
}

const applyCandidate = useMutation((context, candidate: Candidate) =>
  documentApi.applyCandidate(tripId.value!, context, candidate.id, {
    confirm: true,
    acknowledge: ackIds(`c${candidate.id}`, candidate),
    planVersion: candidate.planVersion
  }), { idempotent: true })

const shareCandidate = useMutation((context, candidate: Candidate) =>
  documentApi.shareCandidate(tripId.value!, context, candidate.id), { idempotent: true })

async function doApplyCandidate(candidate: Candidate): Promise<void> {
  const result = await applyCandidate.run(candidate)
  if (result) {
    ui.showToast(t('agent.applied'))
    openConfirm.value = null
    await Promise.all([loadCandidates(), loadShares()])
    await props.doc.refresh(['plan', 'review', 'votes'])
  } else if (applyCandidate.error.value) {
    error.value = applyCandidate.error.value
    await loadCandidates()
  }
}

async function doShare(candidate: Candidate): Promise<void> {
  const result = await shareCandidate.run(candidate)
  if (result) {
    ui.showToast(t('agent.shared'))
    await loadShares()
  } else if (shareCandidate.error.value) {
    error.value = shareCandidate.error.value
  }
}

async function discard(candidate: Candidate): Promise<void> {
  if (!tripId.value) {
    return
  }
  try {
    await documentApi.discardCandidate(tripId.value, candidate.id)
    await loadCandidates()
  } catch (failure) {
    error.value = describeError(failure)
  }
}

const copyShare = useMutation((context, share: Snapshot) => documentApi.copyShare(tripId.value!, context, share.id), {
  idempotent: true
})
const applyShare = useMutation((context, share: Snapshot) =>
  documentApi.applyShare(tripId.value!, context, share.id, {
    confirm: true,
    acknowledge: ackIds(`s${share.id}`, share.candidate),
    planVersion: share.candidate.planVersion
  }), { idempotent: true })

async function doCopyShare(share: Snapshot): Promise<void> {
  const result = await copyShare.run(share)
  if (result) {
    ui.showToast(t('agent.copied'))
    await loadCandidates()
  } else if (copyShare.error.value) {
    error.value = copyShare.error.value
  }
}

async function doApplyShare(share: Snapshot): Promise<void> {
  const result = await applyShare.run(share)
  if (result) {
    ui.showToast(t('agent.applied'))
    openConfirm.value = null
    await Promise.all([loadShares(), loadCandidates()])
    await props.doc.refresh(['plan', 'review', 'votes'])
  } else if (applyShare.error.value) {
    error.value = applyShare.error.value
  }
}

async function revoke(share: Snapshot): Promise<void> {
  if (!tripId.value) {
    return
  }
  try {
    await documentApi.revokeShare(tripId.value, share.id)
    await loadShares()
  } catch (failure) {
    error.value = describeError(failure)
  }
}

function toggleAck(key: string, warningKey: string): void {
  const current = acked.value[key] ?? []
  acked.value = {
    ...acked.value,
    [key]: current.includes(warningKey) ? current.filter((id) => id !== warningKey) : [...current, warningKey]
  }
}

function warningsOf(candidate: Candidate): Warning[] {
  return (candidate.warnings ?? []).filter((warning) => warning.level === 'WARNING')
}

/** Position-based checkbox key, so two warnings that share an id stay independent. */
function warningKey(index: number, warning: Warning): string {
  return `${index}:${warning.id}`
}

function ackIds(key: string, candidate: Candidate): string[] {
  const chosen = acked.value[key] ?? []
  return warningsOf(candidate)
    .filter((warning, index) => chosen.includes(warningKey(index, warning)))
    .map((warning) => warning.id)
}

function allAcked(key: string, candidate: Candidate): boolean {
  const chosen = acked.value[key] ?? []
  return warningsOf(candidate).every((warning, index) => chosen.includes(warningKey(index, warning)))
}

function changeLabel(change: Change): string {
  const proposalId = change.proposalId
  const name =
    props.doc.proposals.value.find((proposal) => proposal.id === proposalId)?.activity.name ??
    change.newActivity?.name ??
    (change.itemId ? t('agent.itemNo', { id: change.itemId }) : '—')
  const time = change.start?.local ? ` · ${change.start.local.replace('T', ' ')}` : ''
  return `${name}${time}`
}

function planNo(index: number): number {
  return candidates.value.length - index
}

function stepLabel(value: string): string {
  const key = `agent.step.${value}`
  const label = t(key)
  return label === key ? '' : label
}

function failText(code: string): string {
  const key = `agent.fail.${code}`
  const label = t(key)
  return label === key ? (code || t('agent.fail.FAILED')) : label
}

function stateLabel(value: string): string {
  return t(`agent.state.${value}`)
}

function impactLabel(value: string): string {
  return t(`agent.impact.${value}`)
}

onMounted(() => void loadAll())
onBeforeUnmount(() => {
  if (jobTimer) {
    window.clearInterval(jobTimer)
  }
})
watch(
  () => props.doc.trip.value?.id,
  () => void loadAll()
)
watch(
  () => props.doc.revisions.value?.plan,
  () => {
    void loadCandidates()
    void loadShares()
  }
)
</script>

<template>
  <div class="ts-stack ts-agent">
    <div class="ts-scope">
      <span>{{ t('panel.scope') }}</span>
      <select v-model="scope" :aria-label="t('panel.scope')">
        <option value="all">{{ t('panel.scopeAll') }}</option>
        <option v-for="(day, index) in days" :key="day" :value="day">{{ t('panel.scopeDay', { n: index + 1 }) }}</option>
      </select>
    </div>

    <div class="ts-chips">
      <button v-for="chip in chips" :key="chip.key" type="button" :disabled="closed" @click="useChip(chip.text)">
        {{ chip.label }}
      </button>
    </div>

    <template v-if="!closed">
      <div class="ts-askbox">
        <textarea v-model="instruction" rows="3" :placeholder="t('agent.instruction')" :aria-label="t('agent.instruction')" />
        <div class="ts-agent-opts">
          <label class="ts-field">
            <span class="ts-label">{{ t('agent.pace') }}</span>
            <select v-model="pace">
              <option value="RELAXED">{{ t('agent.paceRelaxed') }}</option>
              <option value="BALANCED">{{ t('agent.paceBalanced') }}</option>
              <option value="PACKED">{{ t('agent.pacePacked') }}</option>
            </select>
          </label>
          <label class="ts-field">
            <span class="ts-label">{{ t('agent.hours') }}</span>
            <input v-model="hours" />
          </label>
          <label class="ts-field">
            <span class="ts-label">{{ t('agent.maxPerDay') }}</span>
            <input v-model.number="maxPerDay" type="number" min="1" max="12" />
          </label>
        </div>
        <div class="ts-agent-toggles">
          <label class="ts-check">
            <input v-model="preserveExisting" type="checkbox" />
            <span>{{ t('agent.preserve') }}</span>
          </label>
          <label class="ts-check">
            <input v-model="allowNew" type="checkbox" />
            <span>{{ t('agent.allowNew') }}</span>
          </label>
        </div>
        <div class="ts-row" style="margin-top: 8px">
          <button type="button" class="ts-btn go" :disabled="createJob.busy.value || !writable" @click="generate()">
            {{ t('agent.generate') }}
          </button>
          <span v-if="!writable" class="ts-sub">{{ t('agent.readOnly') }}</span>
        </div>
        <span v-if="jobError" class="ts-err-text">{{ jobError }}</span>
      </div>

      <div v-if="activeJob" class="ts-jobcard">
        <div class="ts-row">
          <b>{{ t('agent.job') }}</b>
          <span
            class="ts-badge"
            :class="activeJob.state === 'FAILED' ? 'err' : activeJob.state === 'COMPLETED' ? 'go' : 'mute'"
          >
            {{ stateLabel(activeJob.state) }}
          </span>
          <span v-if="stepLabel(activeJob.step)" class="ts-sub">{{ stepLabel(activeJob.step) }}</span>
          <span class="ts-push"></span>
          <button
            v-if="activeJob.state === 'PENDING' || activeJob.state === 'RUNNING'"
            type="button"
            class="ts-btn ghost sm"
            @click="cancelJob(activeJob)"
          >
            {{ t('common.cancel') }}
          </button>
        </div>
        <div v-if="activeJob.state === 'FAILED'" class="ts-row">
          <span class="ts-err-text">{{ failText(activeJob.error ?? '') }}</span>
        </div>
        <div v-if="activeJob.state === 'FAILED'" class="ts-row">
          <button type="button" class="ts-btn sm" :disabled="createJob.busy.value" @click="generate()">
            {{ t('agent.retry') }}
          </button>
          <button type="button" class="ts-btn ghost sm" @click="goManual">{{ t('agent.manual') }}</button>
        </div>
      </div>

      <h3 class="ts-agent-h">{{ t('agent.candidates') }}</h3>
      <p v-if="candidates.length === 0 && !loading" class="ts-sub">{{ t('agent.noCandidates') }}</p>
      <div
        v-for="(candidate, cIndex) in candidates"
        :key="candidate.id"
        class="ts-cand"
        :class="candidate.state.toLowerCase()"
      >
        <div class="ts-row">
          <b>{{ t('agent.planNo', { n: planNo(cIndex) }) }}</b>
          <span
            class="ts-badge"
            :class="
              candidate.state === 'APPLIED'
                ? 'go'
                : candidate.state === 'OUTDATED' || candidate.state === 'DISCARDED'
                  ? 'mute'
                  : 'warn'
            "
          >
            {{ stateLabel(candidate.state) }}
          </span>
          <span v-if="candidate.state === 'READY' && candidate.impact === 'OUTDATED'" class="ts-badge err">
            {{ impactLabel(candidate.impact) }}
          </span>
          <span class="ts-push ts-sub">v{{ candidate.planVersion }}</span>
        </div>

        <div v-if="candidate.changes.length > 0" class="ts-changes">
          <div v-for="(change, index) in candidate.changes" :key="index" class="ts-change">
            <span class="ts-kind" :class="change.kind.toLowerCase()">{{ t(`agent.kind.${change.kind}`) }}</span>
            <div class="ts-change-body">
              <div>{{ changeLabel(change) }}</div>
              <div v-if="change.newActivity?.description" class="ts-sub">
                {{ change.newActivity.description }}
              </div>
              <a
                v-if="change.newActivity?.link"
                class="ts-change-link"
                :href="change.newActivity.link"
                target="_blank"
                rel="noreferrer"
              >
                {{ change.newActivity.link }}
              </a>
              <div v-if="change.newActivity?.coverId" class="ts-change-cover">
                <img :src="`/api/v1/media/${change.newActivity.coverId}`" alt="" loading="lazy" />
              </div>
              <div v-if="change.reason" class="ts-sub">{{ change.reason }}</div>
            </div>
          </div>
        </div>

        <div v-for="warning in candidate.warnings" :key="warning.id" class="ts-issue" :class="warning.level">
          <span class="ts-lv" :class="warning.level">{{ t(`level.${warning.level}`) }}</span>
          <span class="ts-issue-body">{{ warningText(warning, t) }}</span>
        </div>

        <div v-if="candidate.omitted.length > 0" class="ts-sub">
          {{ t('agent.omitted') }}: {{ candidate.omitted.join('; ') }}
        </div>

        <div v-if="candidate.state === 'READY' && writable" class="ts-row">
          <button
            type="button"
            class="ts-btn go sm"
            :disabled="candidate.impact === 'OUTDATED'"
            @click="openConfirm = openConfirm === `c${candidate.id}` ? null : `c${candidate.id}`"
          >
            {{ t('agent.apply') }}
          </button>
          <button type="button" class="ts-btn sm" :disabled="shareCandidate.busy.value" @click="doShare(candidate)">
            {{ t('agent.share') }}
          </button>
          <button type="button" class="ts-btn ghost sm" @click="discard(candidate)">{{ t('agent.discard') }}</button>
        </div>

        <div v-if="openConfirm === `c${candidate.id}`" class="ts-confirm">
          <div class="ts-sub">{{ t('agent.applyHint') }}</div>
          <label v-for="(warning, index) in warningsOf(candidate)" :key="warningKey(index, warning)" class="ts-check">
            <input
              type="checkbox"
              :checked="(acked[`c${candidate.id}`] ?? []).includes(warningKey(index, warning))"
              @change="toggleAck(`c${candidate.id}`, warningKey(index, warning))"
            />
            <span>{{ t('review.acknowledgeRisk') }} — {{ warningText(warning, t) }}</span>
          </label>
          <div class="ts-row">
            <button
              type="button"
              class="ts-btn go sm"
              :disabled="applyCandidate.busy.value || !allAcked(`c${candidate.id}`, candidate)"
              @click="doApplyCandidate(candidate)"
            >
              {{ t('agent.confirmApply') }}
            </button>
            <button type="button" class="ts-btn sm" @click="openConfirm = null">{{ t('common.cancel') }}</button>
          </div>
        </div>
      </div>

      <template v-if="shares.length > 0">
        <h3 class="ts-agent-h">{{ t('agent.shares') }}</h3>
        <div v-for="share in shares" :key="share.id" class="ts-cand">
          <div class="ts-row">
            <b>{{ share.author.name }}</b>
            <span v-if="share.candidate.impact === 'OUTDATED'" class="ts-badge err">
              {{ impactLabel(share.candidate.impact) }}
            </span>
          </div>
          <div v-if="share.candidate.changes.length > 0" class="ts-changes">
            <div v-for="(change, index) in share.candidate.changes" :key="index" class="ts-change">
              <span class="ts-kind" :class="change.kind.toLowerCase()">{{ t(`agent.kind.${change.kind}`) }}</span>
              <div class="ts-change-body">{{ changeLabel(change) }}</div>
            </div>
          </div>
          <div class="ts-row">
            <button type="button" class="ts-btn sm" :disabled="copyShare.busy.value" @click="doCopyShare(share)">
              {{ t('agent.copy') }}
            </button>
            <button
              v-if="writable"
              type="button"
              class="ts-btn go sm"
              :disabled="share.candidate.impact === 'OUTDATED'"
              @click="openConfirm = openConfirm === `s${share.id}` ? null : `s${share.id}`"
            >
              {{ t('agent.apply') }}
            </button>
            <button
              v-if="props.doc.myMemberId.value !== null && share.author.id === props.doc.myMemberId.value"
              type="button"
              class="ts-btn ghost sm"
              @click="revoke(share)"
            >
              {{ t('agent.revoke') }}
            </button>
          </div>
          <div v-if="openConfirm === `s${share.id}`" class="ts-confirm">
            <label v-for="(warning, index) in warningsOf(share.candidate)" :key="warningKey(index, warning)" class="ts-check">
              <input
                type="checkbox"
                :checked="(acked[`s${share.id}`] ?? []).includes(warningKey(index, warning))"
                @change="toggleAck(`s${share.id}`, warningKey(index, warning))"
              />
              <span>{{ t('review.acknowledgeRisk') }} — {{ warningText(warning, t) }}</span>
            </label>
            <div class="ts-row">
              <button
                type="button"
                class="ts-btn go sm"
                :disabled="applyShare.busy.value || !allAcked(`s${share.id}`, share.candidate)"
                @click="doApplyShare(share)"
              >
                {{ t('agent.confirmApply') }}
              </button>
              <button type="button" class="ts-btn sm" @click="openConfirm = null">{{ t('common.cancel') }}</button>
            </div>
          </div>
        </div>
      </template>
    </template>

    <h3 class="ts-agent-h">{{ t('agent.thread') }}</h3>
    <div class="ts-msg" :class="{ me: message.role === 'USER' }" v-for="(message, index) in messages" :key="index">
      {{ message.content }}
    </div>
    <div v-if="messages.length === 0" class="ts-sub">{{ t('agent.noMessages') }}</div>
    <div v-if="!closed" class="ts-askbox">
      <textarea v-model="chatText" rows="2" :placeholder="t('agent.chatPlaceholder')" :aria-label="t('agent.chatPlaceholder')" />
      <div class="ts-row" style="margin-top: 6px">
        <button type="button" class="ts-btn sm" :disabled="chatBusy || !chatText.trim()" @click="sendChat">
          {{ t('agent.send') }}
        </button>
        <button type="button" class="ts-btn ghost sm" :disabled="messages.length === 0" @click="requestClear">
          {{ confirmClear ? t('agent.clearConfirm') : t('agent.clearThread') }}
        </button>
        <span class="ts-push ts-sub">{{ t('agent.privateNote') }}</span>
      </div>
    </div>
    <span v-if="error" class="ts-err-text">{{ error }}</span>
  </div>
</template>
