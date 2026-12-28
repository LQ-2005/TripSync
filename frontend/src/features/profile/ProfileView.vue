<script setup lang="ts">
import { onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useSession } from '../../app/stores/session'
import { useUi } from '../../app/stores/ui'
import { http } from '../../shared/api/client'
import { useMutation } from '../../shared/composables/useMutation'
import { uploadMedia } from '../document/api'

const { t } = useI18n()
const session = useSession()
const ui = useUi()

const name = ref('')
const passwords = ref({ currentPassword: '', newPassword: '', confirmation: '' })
const avatarBusy = ref(false)
const avatarError = ref('')

// GET /session includes the latest profile and trip counts.
onMounted(session.recheck)

watch(
  () => session.account?.name,
  (value) => {
    name.value = value ?? ''
  },
  { immediate: true }
)

const saveName = useMutation(() =>
  http.put('/me', { name: name.value }).then((response) => response.data)
)

const changePassword = useMutation(() =>
  http.put('/me/password', {
    currentPassword: passwords.value.currentPassword,
    newPassword: passwords.value.newPassword,
    confirmation: passwords.value.confirmation
  })
)

async function submitName(): Promise<void> {
  const result = await saveName.run()
  if (result) {
    ui.showToast(t('profile.saved'))
    await session.bootstrap()
  }
}

async function pickAvatar(event: Event): Promise<void> {
  const input = event.target as HTMLInputElement
  const file = input.files?.[0]
  if (!file) {
    return
  }
  // Allow selecting the same file again after removal or a failed upload.
  input.value = ''
  avatarBusy.value = true
  avatarError.value = ''
  try {
    const id = await uploadMedia(file)
    await http.put('/me', { name: name.value || undefined, avatarId: id })
    await session.bootstrap()
    ui.showToast(t('profile.avatarSaved'))
  } catch (failure) {
    avatarError.value = (failure as Error).message
  } finally {
    avatarBusy.value = false
  }
}

async function removeAvatar(): Promise<void> {
  avatarBusy.value = true
  avatarError.value = ''
  try {
    await http.put('/me', { name: name.value || undefined, clearAvatar: true })
    await session.bootstrap()
    ui.showToast(t('profile.avatarRemoved'))
  } catch (failure) {
    avatarError.value = (failure as Error).message
  } finally {
    avatarBusy.value = false
  }
}

async function submitPassword(): Promise<void> {
  const result = await changePassword.run()
  if (result !== undefined) {
    passwords.value = { currentPassword: '', newPassword: '', confirmation: '' }
    ui.showToast(t('profile.changed'))
  }
}
</script>

<template>
  <div class="ts-main">
    <div class="ts-docwrap" style="max-width: 720px">
    <h1>{{ t('profile.title') }}</h1>

    <div class="ts-card ts-stack">
      <div class="ts-row">
        <span class="ts-badge mute">{{ session.account?.email }}</span>
        <span class="ts-sub">{{ session.account?.registeredAt }}</span>
      </div>
      <label class="ts-field">
        <span class="ts-label">{{ t('profile.displayName') }}</span>
        <input v-model="name" />
      </label>
      <div class="ts-row">
        <button type="button" class="ts-btn go" :disabled="saveName.busy.value" @click="submitName">
          {{ t('profile.saveName') }}
        </button>
        <span v-if="saveName.error.value" class="ts-err-text">{{ saveName.error.value }}</span>
      </div>
      <div class="ts-row">
        <span class="ts-label">{{ t('profile.avatar') }}</span>
        <img
          v-if="session.account?.avatarId"
          :src="`/api/v1/media/${session.account.avatarId}`"
          :alt="t('profile.avatar')"
          style="width: 48px; height: 48px; object-fit: cover; border-radius: 50%"
        />
        <span v-else class="ts-badge mute">{{ t('profile.noAvatar') }}</span>
        <label class="ts-btn sm" style="cursor: pointer">
          {{ avatarBusy ? t('common.loading') : t('profile.uploadAvatar') }}
          <input type="file" accept="image/png,image/jpeg,image/gif,image/webp" hidden @change="pickAvatar" />
        </label>
        <button
          v-if="session.account?.avatarId"
          type="button"
          class="ts-btn ghost sm"
          :disabled="avatarBusy"
          @click="removeAvatar"
        >
          {{ t('profile.removeAvatar') }}
        </button>
        <span class="ts-sub">{{ t('profile.avatarHint') }}</span>
      </div>
      <span v-if="avatarError" class="ts-err-text">{{ avatarError }}</span>
    </div>

    <div class="ts-card ts-stack" style="margin-top: 12px">
      <h2>{{ t('profile.stats') }}</h2>
      <div class="ts-metrics">
        <div class="ts-metric">
          <span class="ts-sub">{{ t('profile.created') }}</span>
          <b>{{ session.account?.created ?? 0 }}</b>
        </div>
        <div class="ts-metric">
          <span class="ts-sub">{{ t('profile.joined') }}</span>
          <b>{{ session.account?.joined ?? 0 }}</b>
        </div>
        <div class="ts-metric">
          <span class="ts-sub">{{ t('profile.completed') }}</span>
          <b>{{ session.account?.completed ?? 0 }}</b>
          <span class="ts-sub">{{ t('profile.completedHint') }}</span>
        </div>
      </div>
    </div>

    <div class="ts-card ts-stack" style="margin-top: 12px">
      <h2>{{ t('profile.changePassword') }}</h2>
      <label class="ts-field">
        <span class="ts-label">{{ t('profile.currentPassword') }}</span>
        <input v-model="passwords.currentPassword" type="password" autocomplete="current-password" />
      </label>
      <label class="ts-field">
        <span class="ts-label">{{ t('profile.newPassword') }}</span>
        <input v-model="passwords.newPassword" type="password" autocomplete="new-password" minlength="8" />
      </label>
      <label class="ts-field">
        <span class="ts-label">{{ t('profile.confirmPassword') }}</span>
        <input v-model="passwords.confirmation" type="password" autocomplete="new-password" minlength="8" />
      </label>
      <div class="ts-row">
        <button type="button" class="ts-btn go" :disabled="changePassword.busy.value" @click="submitPassword">
          {{ t('profile.changePassword') }}
        </button>
        <span v-if="changePassword.error.value" class="ts-err-text">{{ changePassword.error.value }}</span>
      </div>
    </div>

    <div class="ts-card ts-stack" style="margin-top: 12px">
      <h2>{{ t('profile.language') }} · {{ t('profile.theme') }}</h2>
      <div class="ts-row">
        <div class="ts-seg">
          <button type="button" :class="{ on: ui.locale === 'zh-CN' }" @click="ui.locale = 'zh-CN'">中文</button>
          <button type="button" :class="{ on: ui.locale === 'en' }" @click="ui.locale = 'en'">English</button>
        </div>
        <div class="ts-seg">
          <button type="button" :class="{ on: ui.theme === 'light' }" @click="ui.theme = 'light'">
            {{ t('profile.themeLight') }}
          </button>
          <button type="button" :class="{ on: ui.theme === 'dark' }" @click="ui.theme = 'dark'">
            {{ t('profile.themeDark') }}
          </button>
        </div>
      </div>
    </div>
    </div>
  </div>
</template>
