import { ref } from 'vue'
import { newKey, quoted, toFailure, type ApiFailure } from '../api/client'

export interface WriteContext {
  /** Headers the contract requires for this write: If-Match and/or Idempotency-Key. */
  headers: Record<string, string>
}

export interface MutationOptions {
  /** Revision the write is based on; sent as If-Match so the server can answer 412. */
  ifMatch?: () => number | undefined
  /** Operations marked K in the contract need an Idempotency-Key. */
  idempotent?: boolean
  onDone?: () => void
}

export interface Conflict {
  /** Revision the server reported as current. */
  current?: number
  /** Revision the client based its edit on. */
  mine?: number
}

export interface Mutation<A extends unknown[], R> {
  run: (...args: A) => Promise<R | undefined>
  busy: ReturnType<typeof ref<boolean>>
  error: ReturnType<typeof ref<string>>
  failure: ReturnType<typeof ref<ApiFailure | null>>
  conflict: ReturnType<typeof ref<Conflict | null>>
  reset: () => void
}

/**
 * Write path of the data layer: adds If-Match / Idempotency-Key, normalises failures and
 * keeps a 412 conflict visible instead of dropping the member's unsaved edit.
 */
export function useMutation<A extends unknown[], R>(
  writer: (context: WriteContext, ...args: A) => Promise<R>,
  options: MutationOptions = {}
): Mutation<A, R> {
  const busy = ref(false)
  const error = ref('')
  const failure = ref<ApiFailure | null>(null)
  const conflict = ref<Conflict | null>(null)

  function reset(): void {
    error.value = ''
    failure.value = null
    conflict.value = null
  }

  async function run(...args: A): Promise<R | undefined> {
    busy.value = true
    reset()
    const revision = options.ifMatch?.()
    const headers: Record<string, string> = {}
    if (revision !== undefined) {
      headers['If-Match'] = quoted(revision)
    }
    if (options.idempotent) {
      headers['Idempotency-Key'] = newKey()
    }
    try {
      const result = await writer({ headers }, ...args)
      options.onDone?.()
      // 204 responses (deletions, sign-out, …) arrive with an empty body. Callers use
      // truthiness to detect success, so report such empty results as a successful write.
      if (result === '' || result === null || result === undefined) {
        return true as R
      }
      return result
    } catch (thrown) {
      const normalised = toFailure(thrown)
      failure.value = normalised
      error.value = normalised.message
      if (normalised.status === 412) {
        conflict.value = { current: normalised.current, mine: revision }
      }
      return undefined
    } finally {
      busy.value = false
    }
  }

  return { run, busy, error, failure, conflict, reset }
}
