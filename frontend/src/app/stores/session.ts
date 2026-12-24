import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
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

  function apply(session: Session): void {
    csrf.value = session.csrf
    account.value = session.account ?? null
    admin.value = session.admin
    setCsrf(session.csrf)
  }

  async function bootstrap(): Promise<void> {
    const response = await http.get<Session>('/session')
    apply(response.data)
    ready.value = true
  }

  async function signIn(email: string, password: string): Promise<void> {
    const response = await http.post<Session>('/session', { email, password })
    apply(response.data)
  }

  async function signOut(): Promise<void> {
    await http.delete('/session')
    await bootstrap()
  }

  async function refreshProfile(): Promise<void> {
    const response = await http.get<Account>('/me')
    account.value = response.data
  }

  return { csrf, account, admin, ready, authenticated, apply, bootstrap, signIn, signOut, refreshProfile }
})
