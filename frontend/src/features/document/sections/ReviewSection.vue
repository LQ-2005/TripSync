<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useUi } from '../../../app/stores/ui'
import { useMutation } from '../../../shared/composables/useMutation'
import WarningList from '../../../shared/ui/WarningList.vue'
import type { FeedbackDecision } from '../../../shared/api/types'
import { documentApi } from '../api'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument }>()
const { t } = useI18n()
const ui = useUi()

const decision = ref<FeedbackDecision>('CONFIRMED')
const reason = ref('')
const acknowledged = ref<string[]>([])
const confirm = ref(false)

const trip = computed(() => props.doc.trip.value)
const review = computed(() => props.doc.review.value)
const organiser = computed(() => trip.value?.role === 'ORGANISER')
const scheduling = computed(() => trip.value?.state === 'SCHEDULING')
const published = computed(() => trip.value?.state === 'PUBLISHED')
const errors = computed(() => props.doc.errors.value)
const risks = computed(() => props.doc.risks.value)
const opinions = computed(() => review.value?.feedback ?? [])
const pending = computed(() => review.value?.pending ?? [])
const confirmed = computed(
  () => opinions.value.filter((opinion) => opinion.feedback.decision === 'CONFIRMED').length
)
const total = computed(() => props.doc.members.value.length)

const feedback = useMutation(
  (_context, value: { decision: FeedbackDecision; reason?: string; planVersion: number }) =>
    documentApi.feedback(trip.value!.id, value.decision, value.reason, value.planVersion)
)

const publish = useMutation(
  (context) =>
    documentApi.publish(
      trip.value!.id,
      context,
      review.value?.planVersion ?? 0,
      review.value?.reviewVersion ?? 0,
      acknowledged.value,
      confirm.value
    ),
  { idempotent: true }
)

const reopen = useMutation((context) => documentApi.reopen(trip.value!.id, context), {
  ifMatch: () => trip.value?.version,
  idempotent: true
})

async function send(): Promise<void> {
  const result = await feedback.run({
    decision: decision.value,
    reason: reason.value || undefined,
    planVersion: review.value?.planVersion ?? 0
  })
  if (result) {
    reason.value = ''
    ui.showToast(t('review.sent'))
    await props.doc.refresh(['review'])
    return
  }
  await props.doc.refresh(['review'])
}

async function doPublish(): Promise<void> {
  const result = await publish.run()
  if (result) {
    ui.showToast(t('review.published'))
    await props.doc.reload()
    return
  }
  await props.doc.refresh(['review', 'plan'])
}

async function doReopen(): Promise<void> {
  const result = await reopen.run()
  if (result) {
    ui.showToast(t('review.reopened'))
    await props.doc.reload()
  }
}
</script>

<template>
  <div class="ts-stack">
    <div class="ts-metrics">
      <div class="ts-metric">
        <span class="ts-sub">{{ t('review.blocking') }}</span>
        <b :class="errors.length > 0 ? 'ts-err-text' : ''">{{ errors.length }}</b>
      </div>
      <div class="ts-metric">
        <span class="ts-sub">{{ t('review.risks') }}</span>
        <b>{{ risks.length }}</b>
      </div>
      <div class="ts-metric">
        <span class="ts-sub">{{ t('review.confirmations') }}</span>
        <b>{{ confirmed }}/{{ total }}</b>
      </div>
    </div>

    <WarningList :warnings="props.doc.warnings.value" />
    <div v-if="props.doc.suggestions.value.length > 0" class="ts-stack">
      <h3>{{ t('review.suggestions') }}</h3>
      <div v-for="suggestion in props.doc.suggestions.value" :key="suggestion.id" class="ts-sub">
        {{ suggestion.message }}
      </div>
    </div>
    <p v-if="errors.length > 0" class="ts-err-text">{{ t('review.cannotPublish') }}</p>

    <div class="ts-stack">
      <h3>{{ t('review.opinions') }}</h3>
      <table class="ts-dt">
        <thead>
          <tr>
            <th>{{ t('common.name') }}</th>
            <th>{{ t('review.myFeedback') }}</th>
            <th>{{ t('review.reason') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="opinion in opinions" :key="opinion.member.id">
            <td>{{ opinion.member.name }}</td>
            <td>{{ t(`decision.${opinion.feedback.decision}`) }}</td>
            <td class="ts-sub">{{ opinion.feedback.reason ?? '—' }}</td>
          </tr>
          <tr v-for="member in pending" :key="`pending-${member.id}`">
            <td>{{ member.name }}</td>
            <td class="ts-sub">{{ t('review.pending') }}</td>
            <td></td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="scheduling" id="review-feedback" class="ts-card ts-stack">
      <h3>{{ t('review.myFeedback') }}</h3>
      <div class="ts-row">
        <label class="ts-field" style="margin: 0">
          <span class="ts-label">{{ t('review.myFeedback') }}</span>
          <select v-model="decision">
            <option value="CONFIRMED">{{ t('decision.CONFIRMED') }}</option>
            <option value="CHANGES">{{ t('decision.CHANGES') }}</option>
            <option value="PENDING">{{ t('decision.PENDING') }}</option>
          </select>
        </label>
        <label class="ts-field" style="flex: 1; margin: 0">
          <span class="ts-label">{{ t('review.reason') }}</span>
          <input v-model="reason" />
        </label>
        <button type="button" class="ts-btn go" :disabled="feedback.busy.value" @click="send">
          {{ t('review.send') }}
        </button>
      </div>
      <span v-if="feedback.error.value" class="ts-err-text">{{ feedback.error.value }}</span>
    </div>

    <div v-if="organiser && scheduling" id="review-publish" class="ts-card ts-stack">
      <h3>{{ t('review.publish') }}</h3>
      <div v-if="risks.length > 0" class="ts-stack">
        <label v-for="risk in risks" :key="risk.id" class="ts-check">
          <input v-model="acknowledged" type="checkbox" :value="risk.id" />
          <span>{{ t('review.acknowledgeRisk', { id: risk.id }) }} — {{ risk.message }}</span>
        </label>
      </div>
      <label class="ts-check">
        <input v-model="confirm" type="checkbox" />
        <span>{{ t('review.publishConfirm') }}</span>
      </label>
      <div class="ts-row">
        <button
          type="button"
          class="ts-btn go"
          :disabled="publish.busy.value || errors.length > 0 || !confirm"
          @click="doPublish"
        >
          {{ t('review.publish') }}
        </button>
        <span v-if="publish.error.value" class="ts-err-text">{{ publish.error.value }}</span>
      </div>
      <div v-if="publish.failure.value && publish.failure.value.warnings.length > 0" class="ts-why">
        <div v-for="warning in publish.failure.value.warnings" :key="warning" class="ts-sub">{{ warning }}</div>
      </div>
    </div>

    <div v-if="organiser && published" id="review-reopen" class="ts-card ts-stack">
      <h3>{{ t('review.reopen') }}</h3>
      <p class="ts-sub">{{ t('review.reopenHint') }}</p>
      <button type="button" class="ts-btn danger" :disabled="reopen.busy.value" @click="doReopen">
        {{ t('review.reopen') }}
      </button>
      <span v-if="reopen.error.value" class="ts-err-text">{{ reopen.error.value }}</span>
    </div>
  </div>
</template>
