<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useUi } from '../app/stores/ui'
import ToastHost from '../shared/ui/ToastHost.vue'

/** Sign in, register and password reset: no rail, no navigation, one card. */
const { t } = useI18n()
const ui = useUi()
</script>

<template>
  <div class="ts-auth">
    <div class="box">
      <div class="brand">Trip<i>Sync</i></div>
      <div class="tag">{{ t('app.tagline') }}</div>
      <slot />
      <div class="ts-row" style="justify-content: center; margin-top: 14px">
        <div class="ts-seg">
          <button type="button" :class="{ on: ui.locale === 'zh-CN' }" @click="ui.locale = 'zh-CN'">中文</button>
          <button type="button" :class="{ on: ui.locale === 'en' }" @click="ui.locale = 'en'">English</button>
        </div>
        <button type="button" class="ts-btn sm" @click="ui.toggleTheme()">
          {{ ui.theme === 'light' ? t('profile.themeDark') : t('profile.themeLight') }}
        </button>
      </div>
    </div>
    <ToastHost />
  </div>
</template>
