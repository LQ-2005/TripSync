import { http } from '../../shared/api/client'
import type {
  AccountSuggestion,
  AdminMetrics,
  AdminTrip,
  AdminUser,
  ApplyRequest,
  AuditEntry,
  Candidate,
  ChatMessage,
  ChatRequest,
  Comment,
  Estimate,
  Inbox,
  Job,
  MapStop,
  Place,
  PlanRequest,
  Point,
  Snapshot,
  Answer,
  Check,
  HistoryEntry,
  Impact,
  Itinerary,
  Item,
  Matches,
  Member,
  Proposal,
  ProposalInput,
  Reply,
  Review,
  Revisions,
  Slot,
  Trip,
  Votes,
  VoteChoice,
  FeedbackDecision,
  Window
} from '../../shared/api/types'
import type { WriteContext } from '../../shared/composables/useMutation'

const base = (tripId: number): string => `/trips/${tripId}`

/** Every call the trip document makes. Screens never build URLs themselves. */
export const documentApi = {
  trip: (tripId: number) => http.get<Trip>(base(tripId)).then((response) => response.data),
  versions: (tripId: number) => http.get<Revisions>(`${base(tripId)}/versions`).then((response) => response.data),
  members: (tripId: number) => http.get<Member[]>(`${base(tripId)}/members`).then((response) => response.data),
  ownReply: (tripId: number) =>
    http.get<Reply>(`${base(tripId)}/availability/me`).then((response) => response.data),
  matches: (tripId: number) => http.get<Matches>(`${base(tripId)}/matches`).then((response) => response.data),
  proposals: (tripId: number) =>
    http.get<Proposal[]>(`${base(tripId)}/proposals`).then((response) => response.data),
  votes: (tripId: number, proposalId: number) =>
    http.get<Votes>(`${base(tripId)}/proposals/${proposalId}/votes`).then((response) => response.data),
  itinerary: (tripId: number) =>
    http.get<Itinerary>(`${base(tripId)}/itinerary`).then((response) => response.data),
  review: (tripId: number) => http.get<Review>(`${base(tripId)}/review`).then((response) => response.data),
  history: (tripId: number) =>
    http.get<HistoryEntry[]>(`${base(tripId)}/history`).then((response) => response.data),

  submitReply: (tripId: number, days: Answer[]) =>
    http.put<Matches>(`${base(tripId)}/availability/me`, { days }).then((response) => response.data),

  chooseDates: (tripId: number, context: WriteContext, window: Window, confirm: boolean, revision: number) =>
    http
      .post(
        `${base(tripId)}/selection`,
        { start: window.start, end: window.end, confirm, revision },
        { headers: context.headers }
      )
      .then((response) => response.data),

  previewShift: (tripId: number, start: string, end: string) =>
    http.post<Impact>(`${base(tripId)}/dates/preview`, { start, end }).then((response) => response.data),

  shiftDates: (tripId: number, context: WriteContext, start: string, end: string) =>
    http
      .put(`${base(tripId)}/dates`, { start, end, confirm: true }, { headers: context.headers })
      .then((response) => response.data),

  createProposal: (tripId: number, context: WriteContext, input: ProposalInput) =>
    http.post(`${base(tripId)}/proposals`, input, { headers: context.headers }).then((response) => response.data),

  updateProposal: (tripId: number, context: WriteContext, proposalId: number, input: ProposalInput) =>
    http
      .put(`${base(tripId)}/proposals/${proposalId}`, input, { headers: context.headers })
      .then((response) => response.data),

  deleteProposal: (tripId: number, context: WriteContext, proposalId: number) =>
    http
      .delete(`${base(tripId)}/proposals/${proposalId}`, { headers: context.headers, params: { confirm: true } })
      .then((response) => response.data),

  vote: (tripId: number, proposalId: number, choice: VoteChoice) =>
    http.put<Votes>(`${base(tripId)}/proposals/${proposalId}/votes/me`, { choice }).then((response) => response.data),

  withdrawVote: (tripId: number, proposalId: number) =>
    http.delete<Votes>(`${base(tripId)}/proposals/${proposalId}/votes/me`).then((response) => response.data),

  validateSlot: (tripId: number, slot: Slot, itemId?: number) =>
    http
      .post<Check>(`${base(tripId)}/validation`, slot, { params: itemId ? { item: itemId } : undefined })
      .then((response) => response.data),

  createItem: (tripId: number, context: WriteContext, slot: Slot) =>
    http.post(`${base(tripId)}/items`, slot, { headers: context.headers }).then((response) => response.data),

  updateItem: (tripId: number, context: WriteContext, itemId: number, slot: Slot) =>
    http.put(`${base(tripId)}/items/${itemId}`, slot, { headers: context.headers }).then((response) => response.data),

  deleteItem: (tripId: number, context: WriteContext, itemId: number) =>
    http.delete(`${base(tripId)}/items/${itemId}`, { headers: context.headers }).then((response) => response.data),

  feedback: (tripId: number, decision: FeedbackDecision, reason: string | undefined, planVersion: number) =>
    http
      .put<Review>(`${base(tripId)}/feedback/me`, { decision, reason, planVersion })
      .then((response) => response.data),

  publish: (tripId: number, context: WriteContext, planVersion: number, reviewVersion: number, acknowledge: string[], confirm: boolean) =>
    http
      .post(
        `${base(tripId)}/publish`,
        { planVersion, reviewVersion, acknowledge, confirm },
        { headers: context.headers }
      )
      .then((response) => response.data),

  reopen: (tripId: number, context: WriteContext) =>
    http.post(`${base(tripId)}/reopen`, { confirm: true }, { headers: context.headers }).then((response) => response.data),

  rotateInvite: (tripId: number, context: WriteContext) =>
    http
      .post<{ code: string; link: string }>(`${base(tripId)}/invitation`, {}, { headers: context.headers })
      .then((response) => response.data),

  inviteSuggestions: (tripId: number, q: string) =>
    http
      .get<AccountSuggestion[]>(`${base(tripId)}/invite-suggestions`, { params: { q } })
      .then((response) => response.data),

  inviteDirect: (tripId: number, context: WriteContext, accountId: number) =>
    http
      .post<Member>(`${base(tripId)}/invitations/direct`, { accountId }, { headers: context.headers })
      .then((response) => response.data),

  leave: (tripId: number) => http.delete(`${base(tripId)}/members/me`).then((response) => response.data),

  removeMember: (tripId: number, context: WriteContext, memberId: number) =>
    http.delete(`${base(tripId)}/members/${memberId}`, { headers: context.headers }).then((response) => response.data),

  blocked: (tripId: number) =>
    http.get<Member[]>(`${base(tripId)}/restrictions`).then((response) => response.data),

  unblock: (tripId: number, memberId: number) =>
    http.delete(`${base(tripId)}/restrictions/${memberId}`).then((response) => response.data),

  transfer: (tripId: number, context: WriteContext, memberId: number) =>
    http
      .post(`${base(tripId)}/transfer`, { memberId, confirm: true }, { headers: context.headers })
      .then((response) => response.data),

  editTrip: (tripId: number, context: WriteContext, input: Record<string, unknown>) =>
    http.patch<Trip>(base(tripId), input, { headers: context.headers }).then((response) => response.data),

  cancelTrip: (tripId: number, context: WriteContext) =>
    http.post(`${base(tripId)}/cancel`, { confirm: true }, { headers: context.headers }).then((response) => response.data),

  deleteTrip: (tripId: number, context: WriteContext) =>
    http.delete(base(tripId), { headers: context.headers, params: { confirm: true } }).then((response) => response.data),

  itemById: (items: Item[], id: number): Item | undefined => items.find((item) => item.id === id),

  // M10 comments
  comments: (tripId: number, proposalId: number) =>
    http.get<Comment[]>(`${base(tripId)}/proposals/${proposalId}/comments`).then((response) => response.data),
  addComment: (tripId: number, context: WriteContext, proposalId: number, text: string) =>
    http
      .post<Comment>(`${base(tripId)}/proposals/${proposalId}/comments`, { text }, { headers: context.headers })
      .then((response) => response.data),
  deleteComment: (tripId: number, proposalId: number, commentId: number) =>
    http.delete(`${base(tripId)}/proposals/${proposalId}/comments/${commentId}`).then((response) => response.data),

  // M11 places, routes, map
  places: (tripId: number, q: string) =>
    http.get<Place[]>(`${base(tripId)}/places`, { params: { q } }).then((response) => response.data),
  route: (tripId: number, from: Point, to: Point) =>
    http.post<Estimate>(`${base(tripId)}/routes`, { from, to }).then((response) => response.data),
  map: (tripId: number, day?: string) =>
    http.get<MapStop[]>(`${base(tripId)}/map`, { params: day ? { day } : undefined }).then((response) => response.data),

  // M08 agent
  thread: (tripId: number) => http.get<ChatMessage[]>(`${base(tripId)}/thread`).then((response) => response.data),
  ask: (tripId: number, chat: ChatRequest) =>
    http.post<ChatMessage>(`${base(tripId)}/thread`, chat).then((response) => response.data),
  clearThread: (tripId: number) => http.delete(`${base(tripId)}/thread`).then((response) => response.data),
  jobs: (tripId: number) => http.get<Job[]>(`${base(tripId)}/jobs`).then((response) => response.data),
  createJob: (tripId: number, context: WriteContext, plan: PlanRequest) =>
    http.post<Job>(`${base(tripId)}/jobs`, plan, { headers: context.headers }).then((response) => response.data),
  cancelJob: (tripId: number, jobId: number) =>
    http.delete<Job>(`${base(tripId)}/jobs/${jobId}`).then((response) => response.data),
  candidates: (tripId: number) =>
    http.get<Candidate[]>(`${base(tripId)}/candidates`).then((response) => response.data),
  candidate: (tripId: number, id: number) =>
    http.get<Candidate>(`${base(tripId)}/candidates/${id}`).then((response) => response.data),
  discardCandidate: (tripId: number, id: number) =>
    http.delete(`${base(tripId)}/candidates/${id}`).then((response) => response.data),
  shareCandidate: (tripId: number, context: WriteContext, id: number) =>
    http.post<Snapshot>(`${base(tripId)}/candidates/${id}/share`, {}, { headers: context.headers }).then((response) => response.data),
  applyCandidate: (tripId: number, context: WriteContext, id: number, apply: ApplyRequest) =>
    http.post<Itinerary>(`${base(tripId)}/candidates/${id}/apply`, apply, { headers: context.headers }).then((response) => response.data),
  shares: (tripId: number) => http.get<Snapshot[]>(`${base(tripId)}/shares`).then((response) => response.data),
  share: (tripId: number, id: number) =>
    http.get<Snapshot>(`${base(tripId)}/shares/${id}`).then((response) => response.data),
  revokeShare: (tripId: number, id: number) =>
    http.delete(`${base(tripId)}/shares/${id}`).then((response) => response.data),
  copyShare: (tripId: number, context: WriteContext, id: number) =>
    http.post<Candidate>(`${base(tripId)}/shares/${id}/copy`, {}, { headers: context.headers }).then((response) => response.data),
  applyShare: (tripId: number, context: WriteContext, id: number, apply: ApplyRequest) =>
    http.post<Itinerary>(`${base(tripId)}/shares/${id}/apply`, apply, { headers: context.headers }).then((response) => response.data)
}

/** Inbox and admin calls live outside a single trip. */
export const inboxApi = {
  inbox: () => http.get<Inbox>('/notifications').then((response) => response.data),
  readOne: (id: number) => http.put(`/notifications/${id}/read`).then((response) => response.data),
  readAll: () => http.put('/notifications/read').then((response) => response.data)
}

export const adminApi = {
  metrics: () => http.get<AdminMetrics>('/admin/metrics').then((response) => response.data),
  users: (q: string) =>
    http.get<AdminUser[]>('/admin/users', { params: q ? { q } : undefined }).then((response) => response.data),
  trips: (q: string) =>
    http.get<AdminTrip[]>('/admin/trips', { params: q ? { q } : undefined }).then((response) => response.data),
  logs: () => http.get<AuditEntry[]>('/admin/logs').then((response) => response.data),
  restrictUser: (id: number, restricted: boolean, reason: string) =>
    http.put<AdminUser>(`/admin/users/${id}/restriction`, { restricted, reason }).then((response) => response.data),
  restrictTrip: (id: number, restricted: boolean, reason: string) =>
    http.put<AdminTrip>(`/admin/trips/${id}/restriction`, { restricted, reason }).then((response) => response.data)
}

/** Uploads a cover or avatar image and returns the stored asset id. */
export async function uploadMedia(file: File): Promise<number> {
  const bytes = await file.arrayBuffer()
  const response = await http.post<{ id: number }>('/media', bytes, {
    headers: { 'Content-Type': 'application/octet-stream' }
  })
  return response.data.id
}
