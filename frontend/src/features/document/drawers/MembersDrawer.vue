<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useUi } from '../../../app/stores/ui'
import { useMutation } from '../../../shared/composables/useMutation'
import { describeError } from '../../../shared/api/client'
import type { AccountSuggestion, InviteCode, Member } from '../../../shared/api/types'
import { documentApi } from '../api'
import type { TripDocument } from '../useTripDocument'

const props = defineProps<{ doc: TripDocument }>()
const emit = defineEmits<{ (event: 'left'): void }>()
const { t } = useI18n()
const ui = useUi()

const invite = ref<InviteCode | null>(null)
const target = ref<number | null>(null)
const confirmTransfer = ref(false)
const confirmKick = ref<number | null>(null)
const confirmLeave = ref(false)
const blocked = ref<Member[]>([])

const query = ref('')
const suggestions = ref<AccountSuggestion[]>([])
const searching = ref(false)
const searched = ref(false)
const searchError = ref('')
let searchTimer: number | undefined
let searchSeq = 0

const trip = computed(() => props.doc.trip.value)
const organiser = computed(() => trip.value?.role === 'ORGANISER')
const members = computed(() => props.doc.members.value)
const others = computed(() => members.value.filter((member) => member.role !== 'ORGANISER'))

const rotate = useMutation((context) => documentApi.rotateInvite(trip.value!.id, context), { idempotent: true })

const inviteDirect = useMutation(
  (context, accountId: number) => documentApi.inviteDirect(trip.value!.id, context, accountId),
  { idempotent: true }
)

async function searchAccounts(term: string, seq: number): Promise<void> {
  try {
    const found = await documentApi.inviteSuggestions(trip.value!.id, term)
    if (seq !== searchSeq) {
      return
    }
    suggestions.value = found
    searchError.value = ''
  } catch (failure) {
    if (seq !== searchSeq) {
      return
    }
    suggestions.value = []
    searchError.value = describeError(failure)
  } finally {
    if (seq === searchSeq) {
      searching.value = false
      searched.value = true
    }
  }
}

watch(query, (value) => {
  if (searchTimer) {
    window.clearTimeout(searchTimer)
    searchTimer = undefined
  }
  const term = value.trim()
  searchError.value = ''
  inviteDirect.reset()
  if (term.length < 1) {
    searchSeq++
    suggestions.value = []
    searching.value = false
    searched.value = false
    return
  }
  searching.value = true
  const seq = ++searchSeq
  searchTimer = window.setTimeout(() => void searchAccounts(term, seq), 240)
})

async function inviteAccount(account: AccountSuggestion): Promise<void> {
  const result = await inviteDirect.run(account.id)
  if (result) {
    ui.showToast(t('drawer.inviteSent', { name: account.name }))
    query.value = ''
    suggestions.value = []
    searched.value = false
    await props.doc.refresh(['roster', 'availability', 'votes'])
  }
}

onBeforeUnmount(() => {
  if (searchTimer) {
    window.clearTimeout(searchTimer)
  }
})

const removeMember = useMutation(
  (context, member: Member) => documentApi.removeMember(trip.value!.id, context, member.id),
  { ifMatch: () => props.doc.revisions.value?.roster }
)

const transfer = useMutation((context, memberId: number) => documentApi.transfer(trip.value!.id, context, memberId), {
  ifMatch: () => trip.value?.version,
  idempotent: true
})

const leave = useMutation(() => documentApi.leave(trip.value!.id))

async function loadBlocked(): Promise<void> {
  if (!organiser.value) {
    return
  }
  try {
    blocked.value = await documentApi.blocked(trip.value!.id)
  } catch {
    blocked.value = []
  }
}

onMounted(() => void loadBlocked())

async function newInvite(): Promise<void> {
  const result = await rotate.run()
  if (result) {
    invite.value = result
    await props.doc.refresh(['roster'])
  }
}

async function kick(member: Member): Promise<void> {
  if (confirmKick.value !== member.id) {
    confirmKick.value = member.id
    return
  }
  confirmKick.value = null
  const result = await removeMember.run(member)
  if (result) {
    await props.doc.refresh(['roster', 'availability', 'votes', 'plan', 'review'])
  }
}

async function lift(member: Member): Promise<void> {
  try {
    await documentApi.unblock(trip.value!.id, member.id)
    await props.doc.refresh(['roster'])
    await loadBlocked()
  } catch (failure) {
    ui.showToast((failure as Error).message)
  }
}

async function handOver(): Promise<void> {
  if (target.value === null) {
    return
  }
  if (!confirmTransfer.value) {
    confirmTransfer.value = true
    return
  }
  confirmTransfer.value = false
  const result = await transfer.run(target.value)
  if (result) {
    await props.doc.reload()
  }
}

async function copyInvite(): Promise<void> {
  if (!invite.value) {
    return
  }
  try {
    await navigator.clipboard.writeText(invite.value.link)
    ui.showToast(t('drawer.copied'))
  } catch {
    ui.showToast(invite.value.link)
  }
}

function targetName(): string {
  return others.value.find((member) => member.id === target.value)?.name ?? ''
}

async function quit(): Promise<void> {
  if (!confirmLeave.value) {
    confirmLeave.value = true
    return
  }
  confirmLeave.value = false
  const result = await leave.run()
  if (result) {
    emit('left')
  }
}
</script>

<template>
  <div class="ts-stack">
    <h3>{{ t('drawer.roster') }}</h3>
    <table class="ts-dt">
      <thead>
        <tr>
          <th>{{ t('common.name') }}</th>
          <th>{{ t('common.role') }}</th>
          <th v-if="organiser"></th>
        </tr>
      </thead>
      <tbody>
        <tr v-for="member in members" :key="member.id">
          <td>
            {{ member.name }}
            <span v-if="member.blocked" class="ts-badge err">{{ t('drawer.blocked') }}</span>
          </td>
          <td>{{ t(`role.${member.role}`) }}</td>
          <td v-if="organiser">
            <div class="ts-row">
              <button
                v-if="member.blocked"
                type="button"
                class="ts-btn sm"
                @click="lift(member)"
              >
                {{ t('drawer.unblock') }}
              </button>
              <button
                v-if="member.role !== 'ORGANISER'"
                type="button"
                class="ts-btn danger sm"
                :disabled="removeMember.busy.value"
                @click="kick(member)"
              >
                {{ confirmKick === member.id ? t('drawer.removeConfirm') : t('drawer.removeMember') }}
              </button>
              <button
                v-if="confirmKick === member.id"
                type="button"
                class="ts-btn ghost sm"
                @click="confirmKick = null"
              >
                {{ t('common.cancel') }}
              </button>
            </div>
          </td>
        </tr>
      </tbody>
    </table>

    <template v-if="organiser && blocked.length > 0">
      <h3>{{ t('drawer.restrictedList') }}</h3>
      <div v-for="member in blocked" :key="`b-${member.id}`" class="ts-row">
        <span>{{ member.name }}</span>
        <span class="ts-badge err">{{ t('drawer.blocked') }}</span>
        <span class="ts-push"></span>
        <button type="button" class="ts-btn sm" @click="lift(member)">{{ t('drawer.unblock') }}</button>
      </div>
    </template>

    <template v-if="organiser">
      <h3>{{ t('drawer.directInvite') }}</h3>
      <p class="ts-sub">{{ t('drawer.directInviteHint') }}</p>
      <div class="ts-invite-search">
        <input
          v-model="query"
          :placeholder="t('drawer.inviteSearchPlaceholder')"
          :aria-label="t('drawer.directInvite')"
        />
        <div v-if="query.trim().length < 1" class="ts-sub">{{ t('drawer.inviteSearchStart') }}</div>
        <div v-else-if="searching" class="ts-sub">{{ t('common.loading') }}</div>
        <div v-else-if="searchError" class="ts-err-text">{{ searchError }}</div>
        <div v-else-if="searched && suggestions.length === 0" class="ts-sub">
          {{ t('drawer.inviteSearchEmpty') }}
        </div>
        <ul v-else-if="suggestions.length > 0" class="ts-invite-list">
          <li v-for="account in suggestions" :key="account.id" class="ts-invite-row">
            <span class="ts-comment-avatar" aria-hidden="true">{{ account.name.slice(0, 1) }}</span>
            <div class="ts-invite-who">
              <b>{{ account.name }}</b>
              <span class="ts-sub">{{ account.email }}</span>
            </div>
            <span class="ts-push"></span>
            <button
              type="button"
              class="ts-btn go sm"
              :disabled="inviteDirect.busy.value"
              @click="inviteAccount(account)"
            >
              {{ t('drawer.inviteAction') }}
            </button>
          </li>
        </ul>
      </div>
      <span v-if="inviteDirect.error.value" class="ts-err-text">{{ inviteDirect.error.value }}</span>

      <h3>{{ t('drawer.invite') }}</h3>
      <p class="ts-sub">{{ t('drawer.inviteHint') }}</p>
      <button type="button" class="ts-btn go" :disabled="rotate.busy.value" @click="newInvite">
        {{ t('drawer.newInvite') }}
      </button>
      <div v-if="invite" class="ts-card">
        <div>{{ t('drawer.code') }}: <b>{{ invite.code }}</b></div>
        <div class="ts-row">
          {{ t('drawer.link') }}: <code style="word-break: break-all">{{ invite.link }}</code>
          <button type="button" class="ts-btn sm" @click="copyInvite">{{ t('drawer.copyLink') }}</button>
        </div>
        <div class="ts-sub">{{ t('drawer.codeOnce') }}</div>
      </div>
      <span v-if="rotate.error.value" class="ts-err-text">{{ rotate.error.value }}</span>

      <h3>{{ t('drawer.transfer') }}</h3>
      <div class="ts-row">
        <select v-model.number="target" :aria-label="t('drawer.transferTo')">
          <option :value="null">—</option>
          <option v-for="member in others" :key="member.id" :value="member.id">{{ member.name }}</option>
        </select>
        <button
          type="button"
          class="ts-btn"
          :class="{ danger: confirmTransfer }"
          :disabled="target === null || transfer.busy.value"
          @click="handOver"
        >
          {{ confirmTransfer ? t('drawer.transferConfirmBtn') : t('drawer.transfer') }}
        </button>
        <button v-if="confirmTransfer" type="button" class="ts-btn ghost" @click="confirmTransfer = false">
          {{ t('common.cancel') }}
        </button>
      </div>
      <div v-if="confirmTransfer" class="ts-why">
        {{ t('drawer.transferConfirm', { name: targetName() }) }}
      </div>
      <span v-if="transfer.error.value" class="ts-err-text">{{ transfer.error.value }}</span>
    </template>

    <template v-else>
      <p class="ts-sub">{{ t('drawer.leaveHint') }}</p>
      <div class="ts-row">
        <button type="button" class="ts-btn danger" :disabled="leave.busy.value" @click="quit">
          {{ confirmLeave ? t('drawer.leaveConfirm') : t('drawer.leave') }}
        </button>
        <button v-if="confirmLeave" type="button" class="ts-btn ghost" @click="confirmLeave = false">
          {{ t('common.cancel') }}
        </button>
      </div>
      <span v-if="leave.error.value" class="ts-err-text">{{ leave.error.value }}</span>
    </template>
  </div>
</template>
