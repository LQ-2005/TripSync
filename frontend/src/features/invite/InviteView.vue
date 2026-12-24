<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useSession } from '../../app/stores/session'
import { http } from '../../shared/api/client'
import { useMutation } from '../../shared/composables/useMutation'
import type { Invitation, Trip } from '../../shared/api/types'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const session = useSession()

const token = computed(() => (typeof route.query.token === 'string' ? route.query.token : ''))
const invitation = ref<Invitation | null>(null)
const confirm = ref(false)
const acceptDates = ref(false)
const loading = ref(false)
const error = ref('')

const join = useMutation(
  (context) =>
    http
      .post<Trip>('/invitations/join', { token: token.value, confirm: confirm.value, acceptDates: acceptDates.value }, { headers: context.headers })
      .then((response) => response.data),
  { idempotent: true }
)

async function resolve(): Promise<void> {
  loading.value = true
  error.value = ''
  try {
    const response = await http.post<Invitation>('/invitations/resolve', { token: token.value })
    invitation.value = response.data
  } catch (failure) {
    error.value = (failure as { response?: { data?: { message?: string } } }).response?.data?.message ?? t('errors.generic')
  } finally {
    loading.value = false
  }
}

async function accept(): Promise<void> {
  const trip = await join.run()
  if (trip) {
    await router.push(`/trips/${trip.id}`)
  }
}

onMounted(() => {
  if (session.authenticated && token.value) {
    void resolve()
  }
})
</script>

<template>
  <div class="ts-main">
    <div class="ts-docwrap" style="max-width: 560px">
    <h1>{{ t('invite.title') }}</h1>

    <div v-if="!session.authenticated" class="ts-card ts-stack">
      <p>{{ t('invite.needAccount') }}</p>
      <button type="button" class="ts-btn go" @click="router.push({ path: '/auth', query: { next: route.fullPath } })">
        {{ t('invite.goSignIn') }}
      </button>
    </div>

    <div v-else-if="loading" class="ts-card">
      <p class="ts-sub">{{ t('invite.checking') }}</p>
    </div>

    <div v-else-if="invitation" class="ts-card ts-stack">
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
        <button type="button" class="ts-btn go" :disabled="!confirm || join.busy.value" @click="accept">
          {{ t('invite.join') }}
        </button>
        <span v-if="join.error.value" class="ts-err-text">{{ join.error.value }}</span>
      </div>
    </div>

    <div v-else class="ts-card">
      <p class="ts-err-text">{{ error || t('errors.notFound') }}</p>
      <button type="button" class="ts-btn" @click="resolve">{{ t('common.retry') }}</button>
    </div>
    </div>
  </div>
</template>
