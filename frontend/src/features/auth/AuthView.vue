<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useSession } from '../../app/stores/session'
import { describeError, http } from '../../shared/api/client'

const { t } = useI18n()
const session = useSession()
const router = useRouter()
const route = useRoute()

type Mode = 'signin' | 'register' | 'reset'
const mode = ref<Mode>('signin')
const busy = ref(false)
const error = ref('')
const info = ref('')
const form = ref({ name: '', email: '', password: '', confirmation: '', code: '' })
const cooldown = ref(0)
let cooldownTimer: number | undefined

function startCooldown(): void {
  cooldown.value = 60
  if (cooldownTimer) {
    window.clearInterval(cooldownTimer)
  }
  cooldownTimer = window.setInterval(() => {
    cooldown.value = Math.max(0, cooldown.value - 1)
    if (cooldown.value === 0 && cooldownTimer) {
      window.clearInterval(cooldownTimer)
      cooldownTimer = undefined
    }
  }, 1000)
}

onBeforeUnmount(() => {
  if (cooldownTimer) {
    window.clearInterval(cooldownTimer)
  }
})

const next = computed(() => (typeof route.query.next === 'string' ? route.query.next : '/trips'))

async function sendCode(purpose: 'SIGNUP' | 'RESET'): Promise<void> {
  busy.value = true
  error.value = ''
  info.value = ''
  try {
    await http.post('/codes', { email: form.value.email, purpose })
    info.value = t('auth.codeSent')
    startCooldown()
  } catch (failure) {
    error.value = describeError(failure)
  } finally {
    busy.value = false
  }
}

async function submit(): Promise<void> {
  busy.value = true
  error.value = ''
  info.value = ''
  try {
    if (mode.value === 'signin') {
      await session.signIn(form.value.email, form.value.password)
      await router.push(next.value)
      return
    }
    if (mode.value === 'register') {
      await http.post('/accounts', {
        name: form.value.name,
        email: form.value.email,
        password: form.value.password,
        confirmation: form.value.confirmation,
        code: form.value.code
      })
      await session.signIn(form.value.email, form.value.password)
      await router.push(next.value)
      return
    }
    await http.post('/resets', {
      email: form.value.email,
      password: form.value.password,
      confirmation: form.value.confirmation,
      code: form.value.code
    })
    info.value = t('auth.resetDone')
    mode.value = 'signin'
  } catch (failure) {
    error.value = describeError(failure)
  } finally {
    busy.value = false
  }
}
</script>

<template>
  <div class="ts-card">
    <div class="ts-tabs2" role="tablist">
      <button type="button" :class="{ on: mode === 'signin' }" role="tab" :aria-selected="mode === 'signin'" @click="mode = 'signin'">
        {{ t('auth.signIn') }}
      </button>
      <button type="button" :class="{ on: mode === 'register' }" role="tab" :aria-selected="mode === 'register'" @click="mode = 'register'">
        {{ t('auth.register') }}
      </button>
      <button type="button" :class="{ on: mode === 'reset' }" role="tab" :aria-selected="mode === 'reset'" @click="mode = 'reset'">
        {{ t('auth.reset') }}
      </button>
    </div>

    <form class="ts-stack" @submit.prevent="submit">
      <label v-if="mode === 'register'" class="ts-field">
        <span class="ts-label">{{ t('auth.displayName') }}</span>
        <input v-model="form.name" required autocomplete="name" />
      </label>
      <label class="ts-field">
        <span class="ts-label">{{ t('auth.email') }}</span>
        <input v-model="form.email" type="email" required autocomplete="email" />
      </label>
      <label class="ts-field">
        <span class="ts-label">{{ t('auth.password') }}</span>
        <input v-model="form.password" type="password" required autocomplete="current-password" minlength="8" />
      </label>
      <label v-if="mode !== 'signin'" class="ts-field">
        <span class="ts-label">{{ t('auth.confirmPassword') }}</span>
        <input v-model="form.confirmation" type="password" required autocomplete="new-password" minlength="8" />
      </label>
      <div v-if="mode !== 'signin'" class="ts-field">
        <span class="ts-label">{{ t('auth.code') }}</span>
        <div class="ts-codein">
          <input v-model="form.code" required inputmode="numeric" maxlength="6" :aria-label="t('auth.code')" />
          <button
            type="button"
            class="ts-btn"
            :disabled="busy || !form.email || cooldown > 0"
            @click="sendCode(mode === 'register' ? 'SIGNUP' : 'RESET')"
          >
            {{ cooldown > 0 ? t('auth.resendIn', { s: cooldown }) : t('auth.sendCode') }}
          </button>
        </div>
        <span class="ts-sub">{{ t('auth.codeRule') }}</span>
      </div>

      <button type="submit" class="ts-btn go block" :disabled="busy">
        {{ mode === 'signin' ? t('auth.signIn') : mode === 'register' ? t('auth.createAccount') : t('auth.changePassword') }}
      </button>

      <p v-if="info" class="ts-ok-text">{{ info }}</p>
      <p v-if="error" class="ts-err-text">{{ error }}</p>
      <p class="ts-sub">{{ t('auth.passwordRule') }}</p>
    </form>
  </div>
</template>
