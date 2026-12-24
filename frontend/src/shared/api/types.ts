/** Shapes of docs/design/openapi.json. Optional fields are omitted by the server when unknown. */

export type TripState = 'COLLECTING' | 'SCHEDULING' | 'PUBLISHED' | 'ONGOING' | 'COMPLETED' | 'CANCELLED'
export type TripMode = 'FIXED' | 'FLEXIBLE'
export type Role = 'ORGANISER' | 'MEMBER'
export type AnswerStatus = 'AVAILABLE' | 'MAYBE' | 'UNAVAILABLE'
export type VoteChoice = 'INTERESTED' | 'NEUTRAL' | 'AGAINST'
export type Grade = 'WAITING' | 'HIGH' | 'RECOMMENDED' | 'DISCUSS' | 'LOW'
export type WindowGrade = 'PERFECT' | 'FLEXIBLE' | 'PARTIAL' | 'UNAVAILABLE'
export type WarningLevel = 'ERROR' | 'WARNING' | 'SUGGESTION'
export type FeedbackDecision = 'CONFIRMED' | 'CHANGES' | 'PENDING'

/** Revision domains exposed by GET /trips/{trip}/versions. */
export type RevisionDomain =
  | 'trip'
  | 'plan'
  | 'roster'
  | 'votes'
  | 'review'
  | 'proposals'
  | 'availability'
  | 'comments'

export interface Account {
  id: number
  name: string
  email: string
  avatarId?: number
  registeredAt?: string
  created: number
  joined: number
  completed: number
}

export interface Session {
  csrf: string
  account?: Account
  admin: boolean
}

export interface City {
  id?: number
  name?: string
  zone?: string
}

export interface Trip {
  id: number
  title: string
  cities: City[]
  role: Role
  zone: string
  state: TripState
  expired: boolean
  suspended: boolean
  mode: TripMode
  start?: string
  end?: string
  days: number
  version: number
  description?: string
  coverId?: number
}

export interface TripInput {
  title: string
  cities: { name: string; zone: string }[]
  mode: TripMode
  start?: string
  end?: string
  days?: number
  description?: string
  coverId?: number
}

export type Revisions = Record<RevisionDomain, number>

export interface Member {
  id: number
  name: string
  role: Role
  blocked: boolean
}

export interface Answer {
  day: string
  status: AnswerStatus
}

export interface Reply {
  days: Answer[]
}

export interface Window {
  start: string
  end: string
  available: number
  maybe: number
  unavailable: number
  score: number
  grade: WindowGrade
  reasons: string[]
  coordinationDays: string[]
}

export interface Matches {
  windows: Window[]
  pending: Member[]
  provisional: boolean
  shorterDays?: number
  shorterWindow?: Window
  expand: boolean
  revision: number
}

export interface ProposalInput {
  name?: string
  category?: string
  cityId?: number
  location?: string
  durationMinutes?: number
  placeId?: string
  coverId?: number
  description?: string
  link?: string
  period?: string
  confirmReset?: boolean
  allowDuplicate?: boolean
  latitude?: number
  longitude?: number
  hours?: string[]
}

export interface Proposal {
  id: number
  authorId: number
  activity: ProposalInput
  version: number
  source: string
}

export interface Ballot {
  member: Member
  choice: VoteChoice
}

export interface Votes {
  ballots: Ballot[]
  missing: Member[]
  turnout: number
  score?: number
  grade: Grade
}

export interface Point {
  cityId?: number
  place?: string
  local?: string
  zone?: string
  offset?: string
}

export interface Slot {
  proposalId?: number
  start?: Point
  end?: Point
  notes?: string
  acknowledge?: string[]
}

export interface Item {
  id: number
  slot: Slot
  version: number
}

export interface Itinerary {
  planVersion: number
  days: string[]
  items: Item[]
}

export interface Warning {
  id: string
  level: WarningLevel
  message: string
  itemIds: number[]
}

export interface Check {
  warnings: Warning[]
  planVersion: number
}

export interface HistoryEntry {
  actor: string
  action: string
  at: string
  source: string
  objectId?: number
  changes: string[]
}

export interface Feedback {
  decision: FeedbackDecision
  reason?: string
  planVersion: number
}

export interface Opinion {
  member: Member
  feedback: Feedback
}

export interface Review {
  planVersion: number
  reviewVersion: number
  feedback: Opinion[]
  pending: Member[]
  warnings: Warning[]
}

export interface Invitation {
  title: string
  start?: string
  end?: string
  selected: boolean
}

export interface InviteCode {
  code: string
  link: string
}

/** Account the organiser may invite directly; the email is masked by the server. */
export interface AccountSuggestion {
  id: number
  name: string
  email: string
}

export interface Impact {
  moved: number[]
  unscheduled: number[]
  warnings: string[]
  revision: number
}


export interface Comment {
  id: number
  author: Member
  text: string
  createdAt: string
}

export interface Notice {
  id: number
  kind: string
  tripId: number
  target: string
  createdAt: string
  read: boolean
}

export interface Inbox {
  unread: number
  entries: Notice[]
}

export interface Place {
  name: string
  address?: string
  placeId?: string
  latitude?: number
  longitude?: number
  hours?: string[]
  source?: string
  image?: string
}

export interface Estimate {
  minutes?: number
  source: 'ROUTE' | 'DISTANCE' | 'CITY' | 'SAME' | 'UNKNOWN'
  manualCheck: boolean
}

export interface MapStop {
  itemId: number
  location?: Place
  next?: Estimate
}

export interface ChatMessage {
  role: 'USER' | 'ASSISTANT'
  content: string
  places?: Place[]
  at: string
}

export interface ChatRequest {
  text: string
  day?: string
  itemId?: number
}

export interface PlanRequest {
  mode: 'FULL' | 'LOCAL' | 'BULK'
  source: 'AGENT' | 'JAVA'
  instruction: string
  day?: string
  itemIds?: number[]
  preserve?: number[]
  allowNew?: boolean
  pace?: string
  hours?: string
  maxPerDay?: number
  breaks?: string[]
  parentId?: number
}

export interface Job {
  id: number
  state: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED' | 'CANCELLED'
  step: string
  candidateId?: number
  error?: string
  request?: PlanRequest
}

export interface Change {
  kind: 'ADD' | 'MOVE' | 'REMOVE' | 'KEEP'
  itemId?: number
  proposalId?: number
  newActivity?: ProposalInput
  start?: Point
  end?: Point
  reason?: string
}

export interface Candidate {
  id: number
  state: 'READY' | 'APPLIED' | 'OUTDATED' | 'DISCARDED'
  source: 'AGENT' | 'JAVA'
  planVersion: number
  changes: Change[]
  warnings: Warning[]
  omitted: string[]
  impact: 'VALID' | 'ADVISORY' | 'OUTDATED'
}

export interface Snapshot {
  id: number
  author: Member
  candidate: Candidate
}

export interface ApplyRequest {
  confirm: boolean
  acknowledge: string[]
  planVersion: number
}

export interface Bucket {
  label: string
  count: number
}

export interface AuditEntry {
  actor: string
  at: string
  target: string
  action: string
  reason: string
}

export interface AdminMetrics {
  users: number
  trips: number
  active: number
  registrations: Bucket[]
  states: Bucket[]
  cities: Bucket[]
  recent: AuditEntry[]
}

export interface AdminUser {
  id: number
  name: string
  disabled: boolean
}

export interface AdminTrip {
  id: number
  title: string
  state: string
  suspended: boolean
}
