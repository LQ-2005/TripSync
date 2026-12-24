import type { ComposerTranslation } from 'vue-i18n'
import type { Member, Trip, Window } from '../../shared/api/types'
import type { TripDocument } from './useTripDocument'

export type SectionId = 'dates' | 'ideas' | 'plan' | 'review'
export type SectionStatus = 'done' | 'current' | 'blocked' | 'todo'

export interface PrimaryAction {
  /** Identifier the document view turns into a real action. */
  action: string
  label: string
  disabled?: boolean
  danger?: boolean
}

export interface SectionView {
  id: SectionId
  status: SectionStatus
  summary: string
  primary: PrimaryAction | null
}

export interface OpenItemView {
  id: string
  level: 'err' | 'warn' | 'info'
  text: string
  section: SectionId
  /** Element id inside the section that resolves the item. */
  target?: string
}

export interface DocumentModel {
  sections: Record<SectionId, SectionView>
  openItems: OpenItemView[]
  /** Section the document opens on: the first one that is not done. */
  focus: SectionId
}

const order: SectionId[] = ['dates', 'ideas', 'plan', 'review']

function names(members: Member[]): string {
  return members.map((member) => member.name).join('、')
}

function range(window: Window | undefined): string {
  return window ? `${window.start.slice(5)}–${window.end.slice(5)}` : ''
}

function isPlanning(trip: Trip): boolean {
  return trip.state === 'COLLECTING' || trip.state === 'SCHEDULING'
}

/**
 * Derives the state of every section and every open item from server data only.
 * Nothing here invents progress: a section without data reads "not started".
 */
export function buildDocumentModel(doc: TripDocument, t: ComposerTranslation): DocumentModel {
  const trip = doc.trip.value
  const members = doc.members.value
  const total = members.length
  const pendingReplies = doc.matches.value?.pending ?? []
  const replied = total - pendingReplies.length
  const top = doc.matches.value?.windows[0]
  const goodTop = top && (top.grade === 'PERFECT' || top.grade === 'FLEXIBLE') ? top : null
  const organiser = trip?.role === 'ORGANISER'
  const items = doc.itinerary.value?.items ?? []
  const errors = doc.errors.value
  const risks = doc.risks.value
  const proposals = doc.proposals.value
  const opinions = doc.review.value?.feedback ?? []
  const pendingConfirm = doc.review.value?.pending ?? []
  const confirmed = opinions.filter((opinion) => opinion.feedback.decision === 'CONFIRMED').length
  // A confirmation written for an older plan revision no longer counts as current.
  const stale =
    doc.review.value !== null &&
    opinions.some((opinion) => opinion.feedback.planVersion < (doc.review.value?.planVersion ?? 0))

  const sections = {} as Record<SectionId, SectionView>
  const openItems: OpenItemView[] = []

  // ---------- dates ----------
  if (!trip || trip.state === 'CANCELLED') {
    sections.dates = { id: 'dates', status: 'todo', summary: t('doc.noData'), primary: null }
  } else if (trip.state === 'COLLECTING') {
    const summary = `${t('dates.replied', { done: replied, total })} · ${
      goodTop ? `${t('dates.windows')} ${range(goodTop)}` : top ? t('dates.noGoodTitle') : t('dates.noWindow')
    }`
    if (trip.expired) {
      sections.dates = { id: 'dates', status: 'blocked', summary: t('state.expired'), primary: null }
      openItems.push({
        id: 'dates-expired',
        level: 'err',
        text: t('state.expired'),
        section: 'dates'
      })
    } else {
      sections.dates = {
        id: 'dates',
        status: 'current',
        summary,
        primary: organiser && top
          ? { action: 'chooseDates', label: t('dates.choose', { range: range(top) }) }
          : { action: 'openReplies', label: t('dates.submit') }
      }
      if (pendingReplies.length > 0) {
        openItems.push({
          id: 'dates-pending',
          level: 'warn',
          text: `${names(pendingReplies)} ${t('dates.pending')}`,
          section: 'dates',
          target: 'dates-grid'
        })
      }
      if (Object.keys(doc.ownAnswers.value).length === 0) {
        openItems.push({
          id: 'dates-mine',
          level: 'warn',
          text: t('dates.myReplies'),
          section: 'dates',
          target: 'dates-grid'
        })
      }
    }
  } else {
    const chosen = trip.mode === 'FIXED' ? t('state.FIXED') : t('dates.chosen')
    sections.dates = {
      id: 'dates',
      status: 'done',
      summary: `${trip.start} → ${trip.end} · ${chosen}`,
      primary: null
    }
  }

  // ---------- ideas ----------
  if (proposals.length === 0) {
    sections.ideas = {
      id: 'ideas',
      status: trip && isPlanning(trip) ? 'current' : 'todo',
      summary: t('ideas.noProposals'),
      primary: trip && isPlanning(trip) ? { action: 'newProposal', label: t('ideas.newProposal') } : null
    }
    openItems.push({ id: 'ideas-none', level: 'info', text: t('ideas.noProposals'), section: 'ideas' })
  } else {
    const tallies = proposals.map((proposal) => doc.votes.value[proposal.id]).filter(Boolean)
    const waiting = tallies.length > 0 && tallies.every((tally) => tally.grade === 'WAITING')
    const missingVoters = members.filter((member) =>
      tallies.every((tally) => tally.missing.some((entry) => entry.id === member.id))
    )
    const hot = doc.hotPool.value.length
    const status: SectionStatus = waiting || hot > 0 || missingVoters.length > 0 ? 'current' : 'done'
    const summary = [
      `${proposals.length} ${t('ideas.name')}`,
      `${t('ideas.turnout')} ${Math.round(((tallies[0]?.turnout ?? 0) * 100))}%`,
      hot > 0 ? t('ideas.unscheduledCount', { n: hot }) : ''
    ]
      .filter(Boolean)
      .join(' · ')
    sections.ideas = {
      id: 'ideas',
      status,
      summary,
      primary:
        hot > 0
          ? { action: 'openPool', label: t('ideas.schedule') }
          : { action: 'newProposal', label: t('ideas.newProposal') }
    }
    if (missingVoters.length > 0) {
      openItems.push({
        id: 'ideas-missing',
        level: 'warn',
        text: `${names(missingVoters)} ${t('ideas.missing')}`,
        section: 'ideas'
      })
    }
    if (hot > 0) {
      openItems.push({
        id: 'ideas-pool',
        level: 'warn',
        text: t('ideas.unscheduledCount', { n: hot }),
        section: 'ideas',
        target: 'pool'
      })
    }
  }

  // ---------- plan ----------
  if (items.length === 0) {
    sections.plan = {
      id: 'plan',
      status: trip && trip.state === 'SCHEDULING' ? 'current' : 'todo',
      summary: t('plan.empty'),
      primary: trip && trip.state === 'SCHEDULING' ? { action: 'newItem', label: t('plan.addItem') } : null
    }
  } else if (errors.length > 0) {
    sections.plan = {
      id: 'plan',
      status: 'blocked',
      summary: `${errors.length} ${t('review.blocking')}`,
      primary: { action: 'focusConflict', label: t('panel.chipsFix'), danger: true }
    }
    openItems.push({
      id: 'plan-errors',
      level: 'err',
      text: `${errors.length} ${t('review.blocking')}`,
      section: 'plan',
      target: `item-${errors[0].itemIds[0] ?? ''}`
    })
  } else if (risks.length > 0) {
    sections.plan = {
      id: 'plan',
      status: 'current',
      summary: `${risks.length} ${t('review.risks')}`,
      primary: { action: 'newItem', label: t('plan.addItem') }
    }
    openItems.push({
      id: 'plan-risks',
      level: 'warn',
      text: `${risks.length} ${t('review.risks')}`,
      section: 'plan'
    })
  } else {
    sections.plan = {
      id: 'plan',
      status: 'done',
      summary: `${doc.itinerary.value?.days.length ?? 0} ${t('doc.daysUnit')} · ${t('plan.items', { n: items.length })} · ${t('plan.noConflict')}`,
      primary: null
    }
  }

  // ---------- review ----------
  if (!trip || trip.state === 'CANCELLED' || trip.state === 'COLLECTING') {
    sections.review = { id: 'review', status: 'todo', summary: t('doc.noData'), primary: null }
  } else if (trip.state === 'PUBLISHED' || trip.state === 'ONGOING' || trip.state === 'COMPLETED') {
    sections.review = {
      id: 'review',
      status: 'done',
      summary: t('state.PUBLISHED'),
      primary: organiser && trip.state === 'PUBLISHED' ? { action: 'reopen', label: t('review.reopen') } : null
    }
  } else if (errors.length > 0) {
    sections.review = {
      id: 'review',
      status: 'blocked',
      summary: t('review.cannotPublish'),
      primary: null
    }
  } else {
    const summary = `${confirmed}/${total} ${t('review.confirmations')}`
    sections.review = {
      id: 'review',
      status: 'current',
      summary,
      primary: organiser
        ? { action: 'publish', label: t('review.publish'), disabled: items.length === 0 }
        : { action: 'confirm', label: t('decision.CONFIRMED') }
    }
    if (pendingConfirm.length > 0) {
      openItems.push({
        id: 'review-pending',
        level: 'warn',
        text: `${names(pendingConfirm)} ${t('review.pending')}`,
        section: 'review'
      })
    }
  }

  if (stale && trip && trip.state === 'SCHEDULING') {
    openItems.push({
      id: 'review-changed',
      level: 'warn',
      text: t('review.newOpinion'),
      section: 'review'
    })
  }

  const focus = order.find((id) => sections[id].status !== 'done') ?? 'review'

  return { sections, openItems, focus }
}
