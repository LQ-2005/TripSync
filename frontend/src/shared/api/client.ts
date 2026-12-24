import axios, { type AxiosError, type AxiosRequestConfig } from 'axios'

/**
 * Base path of the documented API: context root /api plus the application path /v1.
 * Every screen goes through this client so that CSRF, If-Match and Idempotency-Key are
 * handled in one place (see shared/composables/useMutation.ts for the write path).
 */
export const http = axios.create({
  baseURL: '/api/v1',
  withCredentials: true
})

let csrf = ''

export function setCsrf(token: string): void {
  csrf = token
}

export function csrfToken(): string {
  return csrf
}

http.interceptors.request.use((config) => {
  const method = (config.method ?? 'get').toLowerCase()
  if (method !== 'get' && method !== 'head' && method !== 'options') {
    config.headers.set('X-CSRF-Token', csrf)
  }
  return config
})

interface RetriableConfig extends AxiosRequestConfig {
  _csrfRetried?: boolean
}

let csrfRecovery: Promise<void> | null = null

/** Fetch a fresh CSRF token after the session expired or the server restarted. */
function recoverCsrf(): Promise<void> {
  if (!csrfRecovery) {
    csrfRecovery = http
      .get<{ csrf: string }>('/session')
      .then((response) => {
        setCsrf(response.data.csrf)
      })
      .finally(() => {
        csrfRecovery = null
      })
  }
  return csrfRecovery
}

// A write rejected for a stale CSRF token was never applied, so fetching a new token and sending
// it once more is safe. This keeps a tab that stayed open across a server restart or sign-out
// usable without asking the traveller to reload the page.
http.interceptors.response.use(undefined, async (error: AxiosError<ApiErrorBody>) => {
  const config = error.config as RetriableConfig | undefined
  if (
    error.response?.status === 403 &&
    error.response.data?.code === 'CSRF_INVALID' &&
    config &&
    !config._csrfRetried
  ) {
    config._csrfRetried = true
    try {
      await recoverCsrf()
      return await http.request(config)
    } catch {
      // The retry failed as well; report the original rejection.
    }
  }
  return Promise.reject(error)
})

/** Body of the documented error envelope. */
export interface ApiErrorBody {
  code?: string
  message?: string
  field?: string
  current?: number
  warnings?: string[]
}

export interface ApiFailure {
  status: number
  code: string
  message: string
  field?: string
  current?: number
  warnings: string[]
}

function asFailure(error: unknown): ApiFailure {
  const axiosError = error as AxiosError<ApiErrorBody>
  const body = axiosError.response?.data
  return {
    status: axiosError.response?.status ?? 0,
    code: body?.code ?? 'UNKNOWN',
    message: body?.message ?? axiosError.message ?? 'The request failed.',
    field: body?.field,
    current: body?.current,
    warnings: body?.warnings ?? []
  }
}

/** Normalised view of any thrown request failure. */
export function toFailure(error: unknown): ApiFailure {
  return asFailure(error)
}

/** Message shown to the member, including the field and the acknowledged warning ids. */
export function describeError(error: unknown): string {
  const failure = asFailure(error)
  const parts = [failure.message]
  if (failure.field) {
    parts.push(`(${failure.field})`)
  }
  if (failure.warnings.length > 0) {
    parts.push(`[${failure.warnings.join(', ')}]`)
  }
  return parts.join(' ')
}

export function errorCode(error: unknown): string {
  return asFailure(error).code
}

export function errorStatus(error: unknown): number {
  return asFailure(error).status
}

export function errorWarnings(error: unknown): string[] {
  return asFailure(error).warnings
}

/** True when the server rejected the write because the revision moved on. */
export function isPreconditionFailed(error: unknown): boolean {
  return asFailure(error).status === 412
}

/** Idempotency key for the operations marked K in the contract. */
export function newKey(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID()
  }
  return `key-${Date.now()}-${Math.random().toString(36).slice(2)}`
}

/** If-Match value for a revision number. */
export function quoted(version: number): string {
  return `"${version}"`
}

export type RequestConfig = AxiosRequestConfig
