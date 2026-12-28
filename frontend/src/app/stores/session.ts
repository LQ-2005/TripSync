import { defineStore } from 'pinia'
import { computed, onScopeDispose, ref } from 'vue'
import { http, setCsrf } from '../../shared/api/client'
import type { Account, Session } from '../../shared/api/types'

/**
 * Session state. The server decides identity; the client only keeps the CSRF token and the
 * account view it received from GET /session, POST /session and DELETE /session.
 */
export const useSession = defineStore('session', () => {
  const csrf = ref('')
  const account = ref<Account | null>(null)
  const admin = ref(false)
  const ready = ref(false)
  const authenticated = computed(() => account.value !== null)
  const externalChange = ref(0)
  let sequence = 0
  let requests = new AbortController()
  http.defaults.signal = requests.signal

  const channel = typeof BroadcastChannel === 'undefined' ? null : new BroadcastChannel('tripsync.session')

  function apply(session: Session): void {
    sequence++
    if (account.value?.id !== session.account?.id) {
      requests.abort()
      requests = new AbortController()
      http.defaults.signal = requests.signal
    }
    csrf.value = session.csrf
    account.value = session.account ?? null
    admin.value = session.admin
    ready.value = true
    setCsrf(session.csrf, bootstrap)
  }

  async function bootstrap(): Promise<void> {
    const current = ++sequence
    const response = await http.get<Session>('/session')
    if (current !== sequence) return
    const switched = ready.value && account.value?.id !== response.data.account?.id
    apply(response.data)
    if (switched) externalChange.value++
  }

  async function signIn(email: string, password: string): Promise<void> {
    const response = await http.post<Session>('/session', { email, password })
    apply(response.data)
    channel?.postMessage('changed')
  }

  async function signOut(): Promise<void> {
    await http.delete('/session')
    apply({ csrf: '', admin: false })
    try {
      await bootstrap()
    } catch {
      // The sign-out succeeded. Let the next navigation retry the guest session.
      ready.value = false
    }
    channel?.postMessage('changed')
  }

  function recheck(): void {
    if (ready.value) {
      // A transient network failure is not a sign-out.
      void bootstrap().catch(() => {})
    }
  }

  function onVisible(): void {
    if (document.visibilityState === 'visible') recheck()
  }

  channel?.addEventListener('message', recheck)
  document.addEventListener('visibilitychange', onVisible)
  window.addEventListener('focus', onVisible)
  onScopeDispose(() => {
    channel?.close()
    document.removeEventListener('visibilitychange', onVisible)
    window.removeEventListener('focus', onVisible)
  })

  return { csrf, account, admin, ready, authenticated, externalChange, bootstrap, signIn, signOut, recheck }
})
