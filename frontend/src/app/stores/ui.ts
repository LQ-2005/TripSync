import { defineStore } from 'pinia'
import { ref, watch } from 'vue'

export type Theme = 'light' | 'dark'
export type Locale = 'zh-CN' | 'en'
export type RightTab = 'open' | 'ai'
export type DrawerId = 'members' | 'settings' | 'history' | 'lists' | null

const THEME_KEY = 'tripsync.theme'
const LOCALE_KEY = 'tripsync.locale'
const PANEL_WIDTH_KEY = 'tripsync.rightWidth'
const PANEL_MIN = 280
const PANEL_MAX = 680

function read<T extends string>(key: string, fallback: T): T {
  try {
    const stored = localStorage.getItem(key)
    return stored ? (stored as T) : fallback
  } catch {
    return fallback
  }
}

function readPanelWidth(): number {
  try {
    const stored = Number(localStorage.getItem(PANEL_WIDTH_KEY))
    if (Number.isFinite(stored) && stored >= PANEL_MIN && stored <= PANEL_MAX) {
      return stored
    }
  } catch {
    /* storage is optional */
  }
  return 344
}

/** Cross-cutting interface state: theme, language, overlays and toasts. */
export const useUi = defineStore('ui', () => {
  const theme = ref<Theme>(read<Theme>(THEME_KEY, 'light'))
  const locale = ref<Locale>(read<Locale>(LOCALE_KEY, 'zh-CN'))
  const rightPanel = ref(true)
  const rightTab = ref<RightTab>('open')
  const rightWidth = ref<number>(readPanelWidth())
  const drawer = ref<DrawerId>(null)
  const palette = ref(false)
  /** Open items of the open trip document, published for the rail badge. */
  const openItems = ref(0)
  /** Unread in-app notifications for the inbox badge. */
  const unread = ref(0)
  const toast = ref<{ id: number; text: string } | null>(null)
  let toastTimer: number | undefined

  function applyTheme(): void {
    const root = document.documentElement
    root.classList.toggle('dark', theme.value === 'dark')
    root.setAttribute('data-theme', theme.value)
  }

  watch(theme, (value) => {
    applyTheme()
    try {
      localStorage.setItem(THEME_KEY, value)
    } catch {
      /* storage is optional */
    }
  })

  watch(locale, (value) => {
    document.documentElement.setAttribute('lang', value)
    try {
      localStorage.setItem(LOCALE_KEY, value)
    } catch {
      /* storage is optional */
    }
  })

  watch(rightWidth, (value) => {
    try {
      localStorage.setItem(PANEL_WIDTH_KEY, String(value))
    } catch {
      /* storage is optional */
    }
  })

  function setRightWidth(value: number): void {
    rightWidth.value = Math.min(PANEL_MAX, Math.max(PANEL_MIN, Math.round(value)))
  }

  function toggleTheme(): void {
    theme.value = theme.value === 'light' ? 'dark' : 'light'
  }

  function showToast(text: string): void {
    toast.value = { id: Date.now(), text }
    if (toastTimer) {
      window.clearTimeout(toastTimer)
    }
    toastTimer = window.setTimeout(() => {
      toast.value = null
    }, 3600)
  }

  function openDrawer(id: DrawerId): void {
    drawer.value = id
  }

  function closeOverlays(): void {
    drawer.value = null
    palette.value = false
  }

  applyTheme()

  return {
    theme,
    locale,
    rightPanel,
    rightTab,
    rightWidth,
    drawer,
    palette,
    openItems,
    unread,
    toast,
    toggleTheme,
    showToast,
    setRightWidth,
    openDrawer,
    closeOverlays
  }
})
