import { computed, onBeforeUnmount, onMounted, ref, watch, type Ref } from 'vue'
import { watchedDomains } from '../../app/modules'
import { describeError } from '../../shared/api/client'
import type {
  AnswerStatus,
  HistoryEntry,
  Itinerary,
  Matches,
  Member,
  Proposal,
  Reply,
  Review,
  RevisionDomain,
  Revisions,
  Trip,
  Votes,
  Warning
} from '../../shared/api/types'
import { documentApi } from './api'

const POLL_INTERVAL = 4000

function isDay(value: string | undefined): value is string {
  return !!value && /^\d{4}-\d{2}-\d{2}$/.test(value)
}

export function daysBetween(start: string, end: string): string[] {
  const days: string[] = []
  const from = new Date(`${start}T00:00:00Z`)
  const to = new Date(`${end}T00:00:00Z`)
  for (let time = from.getTime(); time <= to.getTime(); time += 86400000) {
    days.push(new Date(time).toISOString().slice(0, 10))
  }
  return days
}

/**
 * Loads everything the living document shows and keeps it fresh. Polling reads only
 * GET /versions; a domain that did not change is not refetched, which is what the module
 * registry's `watches` declaration is for.
 */
export function useTripDocument(tripId: Ref<number>, accountName: Ref<string | undefined>) {
  const trip = ref<Trip | null>(null)
  const members = ref<Member[]>([])
  const revisions = ref<Revisions | null>(null)
  const ownReply = ref<Reply | null>(null)
  const matches = ref<Matches | null>(null)
  const proposals = ref<Proposal[]>([])
  const votes = ref<Record<number, Votes>>({})
  const itinerary = ref<Itinerary | null>(null)
  const review = ref<Review | null>(null)
  const history = ref<HistoryEntry[]>([])
  const loading = ref(true)
  const error = ref('')
  let timer: number | undefined
  let disposed = false
  let snapshot = ''

  const myMemberId = computed<number | null>(() => {
    const sameName = members.value.filter((member) => member.name === accountName.value)
    return sameName.length === 1 ? sameName[0].id : null
  })

  const candidateDays = computed<string[]>(() => {
    const current = trip.value
    if (!current || !isDay(current.start) || !isDay(current.end)) {
      return []
    }
    return daysBetween(current.start, current.end)
  })

  const ownAnswers = computed<Record<string, AnswerStatus | undefined>>(() => {
    const answers: Record<string, AnswerStatus | undefined> = {}
    for (const answer of ownReply.value?.days ?? []) {
      answers[answer.day] = answer.status
    }
    return answers
  })

  async function loadTrip(): Promise<void> {
    trip.value = await documentApi.trip(tripId.value)
  }

  async function loadRoster(): Promise<void> {
    members.value = await documentApi.members(tripId.value)
  }

  async function loadAvailability(): Promise<void> {
    const [reply, windows] = await Promise.all([
      documentApi.ownReply(tripId.value),
      documentApi.matches(tripId.value)
    ])
    ownReply.value = reply
    matches.value = windows
  }

  async function loadProposals(): Promise<void> {
    proposals.value = await documentApi.proposals(tripId.value)
  }

  async function loadVotes(): Promise<void> {
    const results = await Promise.allSettled(
      proposals.value.map((proposal) => documentApi.votes(tripId.value, proposal.id))
    )
    const next: Record<number, Votes> = {}
    results.forEach((result, index) => {
      if (result.status === 'fulfilled') {
        next[proposals.value[index].id] = result.value
      }
    })
    votes.value = next
  }

  async function loadPlan(): Promise<void> {
    const [plan, log] = await Promise.all([
      documentApi.itinerary(tripId.value),
      documentApi.history(tripId.value)
    ])
    itinerary.value = plan
    history.value = log
  }

  async function loadReview(): Promise<void> {
    review.value = await documentApi.review(tripId.value)
  }

  const loaders: Record<RevisionDomain, () => Promise<void>> = {
    trip: loadTrip,
    roster: loadRoster,
    availability: loadAvailability,
    proposals: async () => {
      await loadProposals()
      await loadVotes()
    },
    votes: loadVotes,
    plan: async () => {
      await loadPlan()
      await loadReview()
    },
    review: loadReview,
    comments: async () => undefined
  }

  /** Refetch the given domains; without arguments everything is reloaded. */
  async function refresh(domains?: RevisionDomain[]): Promise<void> {
    error.value = ''
    const list = domains ?? (Object.keys(loaders) as RevisionDomain[])
    const results = await Promise.allSettled(list.map((domain) => loaders[domain]()))
    const failure = results.find((result) => result.status === 'rejected')
    if (failure && failure.status === 'rejected') {
      error.value = describeError(failure.reason)
    }
  }

  async function reload(): Promise<void> {
    loading.value = true
    try {
      await loadTrip()
      if (disposed) return
      await Promise.all([loadRoster(), loadAvailability(), loadProposals(), loadPlan(), loadReview()])
      if (disposed) return
      await loadVotes()
      if (disposed) return
      revisions.value = await documentApi.versions(tripId.value)
      snapshot = JSON.stringify(revisions.value)
    } catch (failure) {
      error.value = describeError(failure)
    } finally {
      loading.value = false
    }
  }

  async function poll(): Promise<void> {
    try {
      const next = await documentApi.versions(tripId.value)
      const nextSnapshot = JSON.stringify(next)
      const previous = snapshot ? (JSON.parse(snapshot) as Revisions) : null
      revisions.value = next
      if (!previous) {
        snapshot = nextSnapshot
        return
      }
      if (nextSnapshot === snapshot) {
        return
      }
      const watched = new Set(watchedDomains())
      const changed = (Object.keys(next) as RevisionDomain[]).filter(
        (domain) => next[domain] !== previous[domain] && watched.has(domain)
      )
      snapshot = nextSnapshot
      await refresh(changed)
    } catch {
      // Polling is best effort; the next action reports the real error.
    }
  }

  /** Warnings of the current plan, grouped by level. */
  const warnings = computed<Warning[]>(() => review.value?.warnings ?? [])
  const errors = computed(() => warnings.value.filter((warning) => warning.level === 'ERROR'))
  const risks = computed(() => warnings.value.filter((warning) => warning.level === 'WARNING'))
  const suggestions = computed(() => warnings.value.filter((warning) => warning.level === 'SUGGESTION'))

  /** Proposals with a high score that are not scheduled yet. */
  const scheduledProposalIds = computed(
    () => new Set((itinerary.value?.items ?? []).map((item) => item.slot.proposalId).filter(Boolean))
  )

  const hotPool = computed(() =>
    proposals.value.filter((proposal) => {
      const tally = votes.value[proposal.id]
      if (!tally) {
        return false
      }
      const high = tally.grade === 'HIGH' || tally.grade === 'RECOMMENDED'
      return high && !scheduledProposalIds.value.has(proposal.id)
    })
  )

  const myVotes = computed<Record<number, string>>(() => {
    const mine: Record<number, string> = {}
    if (myMemberId.value === null) {
      return mine
    }
    for (const [proposalId, tally] of Object.entries(votes.value)) {
      const ballot = tally.ballots.find((entry) => entry.member.id === myMemberId.value)
      if (ballot) {
        mine[Number(proposalId)] = ballot.choice
      }
    }
    return mine
  })

  function onVisibility(): void {
    if (document.visibilityState === 'visible') {
      void poll()
    }
  }

  function onFocus(): void {
    void poll()
  }

  onMounted(async () => {
    await reload()
    if (disposed) return
    // Suspend polling while the tab is hidden and recheck as soon as it returns (BR-22).
    timer = window.setInterval(() => {
      if (document.visibilityState === 'visible') {
        void poll()
      }
    }, POLL_INTERVAL)
    document.addEventListener('visibilitychange', onVisibility)
    window.addEventListener('focus', onFocus)
  })

  // Opening another trip reuses this view: drop everything and load the new document.
  watch(tripId, () => {
    trip.value = null
    members.value = []
    revisions.value = null
    ownReply.value = null
    matches.value = null
    proposals.value = []
    votes.value = {}
    itinerary.value = null
    review.value = null
    history.value = []
    error.value = ''
    snapshot = ''
    void reload()
  })

  onBeforeUnmount(() => {
    disposed = true
    if (timer) {
      window.clearInterval(timer)
    }
    document.removeEventListener('visibilitychange', onVisibility)
    window.removeEventListener('focus', onFocus)
  })

  return {
    trip,
    members,
    revisions,
    ownReply,
    ownAnswers,
    matches,
    proposals,
    votes,
    itinerary,
    review,
    history,
    loading,
    error,
    myMemberId,
    myVotes,
    candidateDays,
    warnings,
    errors,
    risks,
    suggestions,
    hotPool,
    scheduledProposalIds,
    reload,
    refresh,
    poll
  }
}

export type TripDocument = ReturnType<typeof useTripDocument>
