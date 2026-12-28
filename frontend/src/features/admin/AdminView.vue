<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { describeError } from '../../shared/api/client'
import type { AdminMetrics, AdminTrip, AdminUser, AuditEntry } from '../../shared/api/types'
import { adminApi } from '../document/api'

const { t } = useI18n()
const router = useRouter()

function stateLabel(label: string): string {
  const key = `state.${label}`
  const text = t(key)
  return text === key ? label : text
}

function actionLabel(action: string): string {
  const key = `drawer.action.${action}`
  const text = t(key)
  return text === key ? action : text
}

type Tab = 'overview' | 'users' | 'trips' | 'logs'
const tab = ref<Tab>('overview')
const tabs: Tab[] = ['overview', 'users', 'trips', 'logs']

const metrics = ref<AdminMetrics | null>(null)
const users = ref<AdminUser[]>([])
const trips = ref<AdminTrip[]>([])
const logs = ref<AuditEntry[]>([])
const userQuery = ref('')
const tripQuery = ref('')
const reason = ref('')
const error = ref('')
const busy = ref(false)

async function loadMetrics(): Promise<void> {
  error.value = ''
  try {
    metrics.value = await adminApi.metrics()
  } catch (failure) {
    error.value = describeError(failure)
  }
}

async function loadUsers(): Promise<void> {
  error.value = ''
  try {
    users.value = await adminApi.users(userQuery.value)
  } catch (failure) {
    error.value = describeError(failure)
  }
}

async function loadTrips(): Promise<void> {
  error.value = ''
  try {
    trips.value = await adminApi.trips(tripQuery.value)
  } catch (failure) {
    error.value = describeError(failure)
  }
}

async function loadLogs(): Promise<void> {
  error.value = ''
  try {
    logs.value = await adminApi.logs()
  } catch (failure) {
    error.value = describeError(failure)
  }
}

async function select(next: Tab): Promise<void> {
  if (next !== tab.value) {
    reason.value = ''
    error.value = ''
  }
  tab.value = next
  if (next === 'overview') {
    await loadMetrics()
  } else if (next === 'users') {
    await loadUsers()
  } else if (next === 'trips') {
    await loadTrips()
  } else {
    await loadLogs()
  }
}

async function toggleUser(user: AdminUser): Promise<void> {
  if (!reason.value.trim()) {
    error.value = t('admin.reasonRequired')
    return
  }
  busy.value = true
  error.value = ''
  try {
    const updated = await adminApi.restrictUser(user.id, !user.disabled, reason.value.trim())
    users.value = users.value.map((row) => (row.id === updated.id ? updated : row))
    reason.value = ''
  } catch (failure) {
    error.value = describeError(failure)
  } finally {
    busy.value = false
  }
}

async function toggleTrip(trip: AdminTrip): Promise<void> {
  if (!reason.value.trim()) {
    error.value = t('admin.reasonRequired')
    return
  }
  busy.value = true
  error.value = ''
  try {
    const updated = await adminApi.restrictTrip(trip.id, !trip.suspended, reason.value.trim())
    trips.value = trips.value.map((row) => (row.id === updated.id ? updated : row))
    reason.value = ''
  } catch (failure) {
    error.value = describeError(failure)
  } finally {
    busy.value = false
  }
}

onMounted(() => void loadMetrics())
</script>

<template>
  <div class="ts-admin">
    <div class="side">
      <div style="font-size: 17px; font-weight: 700; color: #fff; padding: 2px 8px 12px">
        Trip<i style="color: #5fd0c4; font-style: normal">Sync</i> {{ t('admin.title') }}
      </div>
      <button v-for="item in tabs" :key="item" type="button" :class="{ on: tab === item }" :disabled="busy" @click="select(item)">
        {{ t(`admin.${item}`) }}
      </button>
      <div style="margin-top: 14px">
        <button type="button" @click="router.push('/trips')">{{ t('admin.back') }}</button>
      </div>
    </div>
    <div class="main">
      <div class="ts-row">
        <h1>{{ t(`admin.${tab}`) }}</h1>
        <span class="ts-push"></span>
        <span v-if="error" class="ts-err-text">{{ error }}</span>
      </div>

      <template v-if="tab === 'overview' && metrics">
        <div class="ts-metrics" style="margin-top: 12px">
          <div class="ts-metric"><span class="ts-sub">{{ t('admin.users') }}</span><b>{{ metrics.users }}</b></div>
          <div class="ts-metric"><span class="ts-sub">{{ t('admin.trips') }}</span><b>{{ metrics.trips }}</b></div>
          <div class="ts-metric">
            <span class="ts-sub">{{ t('admin.active') }}</span>
            <b>{{ metrics.active }}</b>
            <span class="ts-sub">{{ t('admin.activeHint') }}</span>
          </div>
        </div>

        <div class="ts-card ts-stack" style="margin-top: 12px">
          <h3>{{ t('admin.registrations') }}</h3>
          <table class="ts-dt">
            <tbody>
              <tr v-for="bucket in metrics.registrations" :key="bucket.label">
                <td>{{ bucket.label }}</td>
                <td>{{ bucket.count }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="ts-card ts-stack" style="margin-top: 12px">
          <h3>{{ t('admin.states') }}</h3>
          <table class="ts-dt">
            <tbody>
              <tr v-for="bucket in metrics.states" :key="bucket.label">
                <td>{{ stateLabel(bucket.label) }}</td>
                <td>{{ bucket.count }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="ts-card ts-stack" style="margin-top: 12px">
          <h3>{{ t('admin.cities') }}</h3>
          <p v-if="metrics.cities.length === 0" class="ts-sub">{{ t('common.empty') }}</p>
          <table v-else class="ts-dt">
            <tbody>
              <tr v-for="bucket in metrics.cities" :key="bucket.label">
                <td>{{ bucket.label }}</td>
                <td>{{ bucket.count }}</td>
              </tr>
            </tbody>
          </table>
        </div>

        <div class="ts-card ts-stack" style="margin-top: 12px">
          <h3>{{ t('admin.recent') }}</h3>
          <p v-if="metrics.recent.length === 0" class="ts-sub">{{ t('common.empty') }}</p>
          <table v-else class="ts-dt">
            <thead>
              <tr>
                <th>{{ t('common.who') }}</th>
                <th>{{ t('common.what') }}</th>
                <th>{{ t('admin.target') }}</th>
                <th>{{ t('admin.reason') }}</th>
                <th>{{ t('common.when') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(row, index) in metrics.recent" :key="index">
                <td>{{ row.actor }}</td>
                <td>{{ actionLabel(row.action) }}</td>
                <td>{{ row.target }}</td>
                <td>{{ row.reason }}</td>
                <td>{{ row.at.slice(0, 16).replace('T', ' ') }}</td>
              </tr>
            </tbody>
          </table>
        </div>
      </template>

      <template v-else-if="tab === 'users'">
        <div class="ts-row" style="margin-top: 12px">
          <input v-model="userQuery" :placeholder="t('admin.searchUsers')" @keydown.enter="loadUsers" />
          <button type="button" class="ts-btn sm" @click="loadUsers">{{ t('admin.search') }}</button>
        </div>
        <div class="ts-row" style="margin-top: 8px">
          <input v-model="reason" class="ts-push" maxlength="255" :placeholder="t('admin.reasonRequired')" />
        </div>
        <div class="ts-card ts-stack" style="margin-top: 12px">
          <table class="ts-dt">
            <thead>
              <tr>
                <th>{{ t('common.name') }}</th>
                <th>{{ t('admin.status') }}</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="user in users" :key="user.id">
                <td>{{ user.name }}</td>
                <td>{{ user.disabled ? t('admin.disabled') : t('admin.activeAccount') }}</td>
                <td>
                  <button type="button" class="ts-btn sm" :disabled="busy" @click="toggleUser(user)">
                    {{ user.disabled ? t('admin.restoreUser') : t('admin.disableUser') }}
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
          <p v-if="users.length === 0" class="ts-sub">{{ t('common.empty') }}</p>
        </div>
      </template>

      <template v-else-if="tab === 'trips'">
        <div class="ts-row" style="margin-top: 12px">
          <input v-model="tripQuery" :placeholder="t('admin.searchTrips')" @keydown.enter="loadTrips" />
          <button type="button" class="ts-btn sm" @click="loadTrips">{{ t('admin.search') }}</button>
        </div>
        <div class="ts-row" style="margin-top: 8px">
          <input v-model="reason" class="ts-push" maxlength="255" :placeholder="t('admin.reasonRequired')" />
        </div>
        <div class="ts-card ts-stack" style="margin-top: 12px">
          <table class="ts-dt">
            <thead>
              <tr>
                <th>{{ t('admin.tripTitle') }}</th>
                <th>{{ t('admin.state') }}</th>
                <th></th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="trip in trips" :key="trip.id">
                <td>{{ trip.title }}</td>
                <td>
                  {{ trip.state }}
                  <span v-if="trip.suspended" class="ts-badge err">{{ t('admin.suspended') }}</span>
                </td>
                <td>
                  <button type="button" class="ts-btn sm" :disabled="busy" @click="toggleTrip(trip)">
                    {{ trip.suspended ? t('admin.restoreTrip') : t('admin.suspendTrip') }}
                  </button>
                </td>
              </tr>
            </tbody>
          </table>
          <p v-if="trips.length === 0" class="ts-sub">{{ t('common.empty') }}</p>
        </div>
      </template>

      <template v-else-if="tab === 'logs'">
        <div class="ts-card ts-stack" style="margin-top: 12px">
          <table class="ts-dt">
            <thead>
              <tr>
                <th>{{ t('common.who') }}</th>
                <th>{{ t('common.what') }}</th>
                <th>{{ t('admin.target') }}</th>
                <th>{{ t('admin.reason') }}</th>
                <th>{{ t('common.when') }}</th>
              </tr>
            </thead>
            <tbody>
              <tr v-for="(row, index) in logs" :key="index">
                <td>{{ row.actor }}</td>
                <td>{{ actionLabel(row.action) }}</td>
                <td>{{ row.target }}</td>
                <td>{{ row.reason }}</td>
                <td>{{ row.at.slice(0, 16).replace('T', ' ') }}</td>
              </tr>
            </tbody>
          </table>
          <p v-if="logs.length === 0" class="ts-sub">{{ t('common.empty') }}</p>
        </div>
      </template>
    </div>
  </div>
</template>
