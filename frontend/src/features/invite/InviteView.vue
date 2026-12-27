<script setup lang="ts">
import { computed, onBeforeUnmount, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useSession } from '../../app/stores/session'
import { errorCode, http } from '../../shared/api/client'
import { useMutation } from '../../shared/composables/useMutation'
import type { Invitation, Trip } from '../../shared/api/types'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const session = useSession()

const code = ref('')
const link = ref(false)
const invitation = ref<Invitation | null>(null)
const confirm = ref(false)
const acceptDates = ref(false)
const loading = ref(false)
const error = ref('')
let revision = 0

const join = useMutation(
  (context, token: string) =>
    http
      .post<Trip>('/invitations/join', {
        token, confirm: confirm.value, acceptDates: acceptDates.value
      }, { headers: context.headers })
      .then((response) => response.data),
  { idempotent: true }
)

const canJoin = computed(() =>
  invitation.value && confirm.value && (!invitation.value.selected || acceptDates.value) && !join.busy.value
)

function clearPreview(): void {
  revision++
  invitation.value = null
  confirm.value = false
  acceptDates.value = false
  loading.value = false
  error.value = ''
  join.reset()
}

watch(code, clearPreview, { flush: 'sync' })
onBeforeUnmount(() => { revision++ })

async function resolve(): Promise<void> {
  const token = code.value.trim()
  if (!token || loading.value || invitation.value || join.busy.value) return
  clearPreview()
  const current = revision
  loading.value = true
  try {
    const response = await http.post<Invitation>('/invitations/resolve', { token })
    if (current === revision) invitation.value = response.data
  } catch (failure) {
    if (current !== revision) return
    link.value = false
    error.value = errorCode(failure) === 'INVITATION_INVALID' ? 'invite.invalid' : 'errors.unavailable'
  } finally {
    if (current === revision) loading.value = false
  }
}

async function accept(): Promise<void> {
  if (!canJoin.value) return
  const current = revision
  const trip = await join.run(code.value.trim())
  if (current !== revision) return
  if (trip) {
    await router.push(`/trips/${trip.id}`)
    return
  }
  const reason = join.failure.value?.code
  if (reason === 'DATES_ACCEPTANCE_REQUIRED') {
    clearPreview()
    await resolve()
    return
  }
  clearPreview()
  link.value = false
  const messages: Record<string, string> = {
    INVITATION_INVALID: 'invite.invalid',
    ALREADY_MEMBER: 'invite.alreadyMember',
    STATE_NOT_ALLOWED: 'invite.closed',
    MEMBER_BLOCKED: 'invite.blocked'
  }
  error.value = messages[reason ?? ''] ?? 'errors.generic'
}

watch(() => route.query.token, (token) => {
  clearPreview()
  code.value = typeof token === 'string' ? token.trim() : ''
  link.value = Boolean(code.value)
  if (session.authenticated && link.value) void resolve()
}, { immediate: true })
</script>

<template>
  <div class="ts-main">
    <div class="ts-docwrap" style="max-width: 560px">
      <div class="ts-row">
        <h1>{{ t('invite.join') }}</h1>
        <button v-if="session.authenticated" type="button" class="ts-btn ghost ts-push" @click="router.push('/trips')">
          {{ t('trips.title') }}
        </button>
      </div>

      <div v-if="!session.authenticated" class="ts-card ts-stack">
        <p>{{ t('invite.needAccount') }}</p>
        <button type="button" class="ts-btn go" @click="router.push({ path: '/auth', query: { next: route.fullPath } })">
          {{ t('invite.goSignIn') }}
        </button>
      </div>

      <div v-else class="ts-card ts-stack">
        <form v-if="!link" @submit.prevent="resolve">
          <label class="ts-field">
            <span class="ts-label">{{ t('invite.code') }}</span>
            <input v-model="code" :placeholder="t('invite.placeholder')" autocomplete="off"
              autocapitalize="none" spellcheck="false" :disabled="join.busy.value" />
          </label>
          <button v-if="!invitation" type="submit" class="ts-btn go" :disabled="!code.trim() || loading">
            {{ t('invite.preview') }}
          </button>
        </form>
        <p v-if="loading" class="ts-sub" role="status">{{ t('invite.checking') }}</p>
        <p v-if="error" class="ts-err-text" role="alert">{{ t(error) }}</p>
        <template v-if="invitation">
          <p>
            {{ t('invite.invitedTo') }} <b>{{ invitation.title }}</b>
            ({{ invitation.start }} → {{ invitation.end }})
          </p>
          <p v-if="invitation.selected" class="ts-why">{{ t('invite.datesChosen') }}</p>
          <label class="ts-check">
            <input v-model="confirm" type="checkbox" />
            <span>{{ t('invite.confirmJoin') }}</span>
          </label>
          <label v-if="invitation.selected" class="ts-check">
            <input v-model="acceptDates" type="checkbox" />
            <span>{{ t('invite.acceptDates') }}</span>
          </label>
          <div class="ts-row">
            <button type="button" class="ts-btn go" :disabled="!canJoin" @click="accept">
              {{ t('invite.join') }}
            </button>
          </div>
        </template>
      </div>
    </div>
  </div>
</template>
