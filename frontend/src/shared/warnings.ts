import type { Warning } from './api/types'

type Translate = (key: string, params?: Record<string, unknown>) => string

const KEYS: Record<string, string> = {
  OVERLAP: 'warn.overlap',
  DURATION: 'warn.duration',
  RANGE: 'warn.range',
  CROSS_NIGHT: 'warn.crossNight',
  DUPLICATE: 'warn.duplicate',
  HOURS: 'warn.hours',
  TRANSFER_UNKNOWN: 'warn.transferUnknown',
  EMPTY_DAY: 'warn.emptyDay',
  DENSE_DAY: 'warn.denseDay',
  'DRAFT-ADD': 'warn.draftTime',
  'DRAFT-MOVE': 'warn.draftTime',
  'DRAFT-TIME': 'warn.draftTime'
}

/** Turns a server warning into a readable sentence; unknown ids fall back to the original message. */
export function warningText(warning: Warning, t: Translate): string {
  const id = warning.id ?? ''
  const message = warning.message ?? ''
  if (id.startsWith('TRANSFER-')) {
    const match = /Only (\d+) minutes are left for a transfer that needs about (\d+) minutes\./.exec(message)
    if (match) {
      return t('warn.transfer', { a: match[1], b: match[2] })
    }
  }
  const key = Object.keys(KEYS).find((prefix) => id === prefix || id.startsWith(`${prefix}-`))
  return key ? t(KEYS[key]) : message
}
