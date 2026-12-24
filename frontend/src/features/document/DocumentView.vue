<script setup lang="ts">
import { computed, defineAsyncComponent, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useSession } from '../../app/stores/session'
import { useUi } from '../../app/stores/ui'
import AppDrawer from '../../shared/ui/AppDrawer.vue'
import SectionCard from '../../shared/ui/SectionCard.vue'
import SkeletonBlock from '../../shared/ui/SkeletonBlock.vue'
import StateBadge from '../../shared/ui/StateBadge.vue'
import { buildDocumentModel, type OpenItemView, type SectionId } from './derive'
import DatesSection from './sections/DatesSection.vue'
import IdeasSection from './sections/IdeasSection.vue'
import PlanSection from './sections/PlanSection.vue'
import ReviewSection from './sections/ReviewSection.vue'
// The lenses are loaded on first use: the calendar and the map carry the heavy libraries.
const CalendarLens = defineAsyncComponent(() => import('./lenses/CalendarLens.vue'))
const MapLens = defineAsyncComponent(() => import('./lenses/MapLens.vue'))
const TableLens = defineAsyncComponent(() => import('./lenses/TableLens.vue'))
import OpenItemsPanel from './panel/OpenItemsPanel.vue'
import AssistantPanel from './panel/AssistantPanel.vue'
import MembersDrawer from './drawers/MembersDrawer.vue'
import SettingsDrawer from './drawers/SettingsDrawer.vue'
import HistoryDrawer from './drawers/HistoryDrawer.vue'
import ListsDrawer from './drawers/ListsDrawer.vue'
import { useTripDocument } from './useTripDocument'

type Lens = 'doc' | 'calendar' | 'map' | 'table'

const route = useRoute()
const router = useRouter()
const session = useSession()
const ui = useUi()
const { t } = useI18n()

const tripId = computed(() => Number(route.params.id))
const accountName = computed(() => session.account?.name)
const doc = useTripDocument(tripId, accountName)
const model = computed(() => buildDocumentModel(doc, t))

const lens = ref<Lens>('doc')
const ideasRef = ref<InstanceType<typeof IdeasSection> | null>(null)
const planRef = ref<InstanceType<typeof PlanSection> | null>(null)
const open = ref<Record<SectionId, boolean>>({ dates: false, ideas: false, plan: false, review: false })
const scheduleProposalId = ref<number | null>(null)
const drawerTab = ref<'members' | 'settings' | 'history' | 'lists'>('members')

const trip = computed(() => doc.trip.value)
const openCount = computed(() => model.value.openItems.length)

/** Target element each primary action jumps to; the section itself always opens. */
const actionTargets: Record<string, string> = {
  openReplies: 'dates-grid',
  chooseDates: 'dates-windows',
  newProposal: 'ideas-form',
  openPool: 'pool',
  newItem: 'plan-form',
  focusConflict: 'plan-conflicts',
  confirm: 'review-feedback',
  publish: 'review-publish',
  reopen: 'review-reopen'
}

/** Which section a jump target lives in. */
const targetSections: Record<string, SectionId> = {
  'dates-grid': 'dates',
  'dates-windows': 'dates',
  'ideas-form': 'ideas',
  pool: 'ideas',
  'plan-form': 'plan',
  'plan-conflicts': 'plan',
  'review-feedback': 'review',
  'review-publish': 'review',
  'review-reopen': 'review'
}

function sectionOf(target: string): SectionId | null {
  const known = targetSections[target]
  if (known) {
    return known
  }
  return (['dates', 'ideas', 'plan', 'review'] as SectionId[]).find((id) => target === `sec-${id}`) ?? null
}

watch(
  () => model.value.focus,
  (focus) => {
    open.value = { dates: focus === 'dates', ideas: focus === 'ideas', plan: focus === 'plan', review: focus === 'review' }
  },
  { immediate: true }
)

watch(
  () => route.hash,
  (hash) => {
    const target = hash.replace('#', '')
    if (target) {
      void jumpTo(target)
    }
  },
  { immediate: true }
)

// Notification deep links: ?proposal={id} opens the ideas section at that proposal,
// ?share={id} opens the assistant panel where shared plans are listed.
watch(
  () => route.query.proposal,
  (value) => {
    if (typeof value !== 'string' || !value) {
      return
    }
    open.value.ideas = true
    lens.value = 'doc'
    void nextTick(() => {
      const element = document.getElementById(`proposal-${value}`)
      if (!element) {
        void jumpTo('ideas-form', 'ideas')
        return
      }
      element.scrollIntoView({ block: 'center', behavior: 'smooth' })
      element.classList.add('ts-flash-on')
      window.setTimeout(() => element.classList.remove('ts-flash-on'), 1700)
    })
  },
  { immediate: true }
)

watch(
  () => route.query.share,
  (value) => {
    if (typeof value === 'string' && value) {
      ui.rightPanel = true
      ui.rightTab = 'ai'
    }
  },
  { immediate: true }
)

// The rail shows how much is outstanding in the open document.
watch(
  openCount,
  (value) => {
    ui.openItems = value
  },
  { immediate: true }
)

const resizing = ref(false)

function startResize(event: PointerEvent): void {
  if (event.button !== 0) {
    return
  }
  event.preventDefault()
  resizing.value = true
  const startX = event.clientX
  const startWidth = ui.rightWidth
  const move = (moveEvent: PointerEvent): void => {
    ui.setRightWidth(startWidth + (startX - moveEvent.clientX))
  }
  const stop = (): void => {
    resizing.value = false
    window.removeEventListener('pointermove', move)
    window.removeEventListener('pointerup', stop)
    window.removeEventListener('pointercancel', stop)
  }
  window.addEventListener('pointermove', move)
  window.addEventListener('pointerup', stop)
  window.addEventListener('pointercancel', stop)
}

onBeforeUnmount(() => {
  ui.openItems = 0
  document.body.classList.remove('ts-resizing')
})

async function jumpTo(target: string, section?: SectionId): Promise<void> {
  const id = section ?? sectionOf(target)
  if (id) {
    open.value[id] = true
    lens.value = 'doc'
  }
  await nextTick()
  const element = document.getElementById(target)
  if (!element) {
    return
  }
  element.scrollIntoView({ block: 'center', behavior: 'smooth' })
  element.classList.add('ts-flash-on')
  window.setTimeout(() => element.classList.remove('ts-flash-on'), 1700)
}

function toggle(id: SectionId): void {
  open.value[id] = !open.value[id]
}

function primary(section: SectionId): void {
  const action = model.value.sections[section].primary
  if (!action) {
    return
  }
  // The header button is the single entry point: it opens the section and the form directly
  // instead of scrolling to a second, identical button inside the section.
  if (section === 'ideas' && action.action === 'newProposal') {
    open.value.ideas = true
    lens.value = 'doc'
    ideasRef.value?.openNew()
    void nextTick(() => {
      document.getElementById('ideas-form')?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
    })
    return
  }
  if (section === 'plan' && action.action === 'newItem') {
    open.value.plan = true
    lens.value = 'doc'
    planRef.value?.openNew()
    void nextTick(() => {
      document.getElementById('plan-form')?.scrollIntoView({ block: 'nearest', behavior: 'smooth' })
    })
    return
  }
  void jumpTo(actionTargets[action.action] ?? `sec-${section}`, section)
}

function goItem(item: OpenItemView): void {
  void jumpTo(item.target ?? `sec-${item.section}`, item.section)
}

function schedule(proposalId: number): void {
  scheduleProposalId.value = proposalId
  window.setTimeout(() => {
    scheduleProposalId.value = null
  }, 0)
  void jumpTo('plan-form', 'plan')
}

const drawerTabs = computed(() => [
  { id: 'members', label: t('drawer.members') },
  { id: 'settings', label: t('drawer.settings') },
  { id: 'history', label: t('drawer.history') },
  { id: 'lists', label: t('drawer.lists') }
])

watch(
  () => ui.drawer,
  (id) => {
    if (id) {
      drawerTab.value = id
    }
  }
)

function onDrawerTab(id: string): void {
  drawerTab.value = id as typeof drawerTab.value
  ui.openDrawer(id as typeof drawerTab.value)
}

function printPlan(): void {
  window.print()
}

async function afterDelete(): Promise<void> {
  ui.openDrawer(null)
  await router.push('/trips')
}

async function afterLeave(): Promise<void> {
  ui.openDrawer(null)
  await router.push('/trips')
}
</script>

<template>
  <div class="ts-main">
    <div class="ts-docwrap">
      <div v-if="doc.loading.value && !trip" class="ts-card">
        <SkeletonBlock :rows="4" />
      </div>
      <div v-else-if="!trip" class="ts-card">
        <p class="ts-err-text">{{ doc.error.value || t('errors.notFound') }}</p>
        <button type="button" class="ts-btn" @click="doc.reload()">{{ t('common.reload') }}</button>
      </div>

      <template v-else>
        <div v-if="trip.coverId" class="ts-cover">
          <img :src="`/api/v1/media/${trip.coverId}`" :alt="trip.title" />
          <div class="ts-cover-shade" />
          <div class="ts-cover-title">
            <h1>{{ trip.title }}</h1>
            <div class="meta">
              {{ trip.cities.map((city) => city.name).join(' → ') }} · {{ trip.start }} → {{ trip.end }} ·
              {{ t('doc.tripClock') }} {{ trip.zone }}
            </div>
          </div>
        </div>
        <div class="ts-dochd">
          <div v-if="!trip.coverId">
            <h1>{{ trip.title }}</h1>
            <div class="meta">
              {{ trip.cities.map((city) => city.name).join(' → ') }} · {{ trip.start }} → {{ trip.end }} ·
              {{ t('doc.tripClock') }} {{ trip.zone }}
            </div>
          </div>
          <div class="ts-row ts-push">
            <StateBadge :state="trip.state" :expired="trip.expired" :suspended="trip.suspended" />
            <button
              v-if="trip.state === 'PUBLISHED' || trip.state === 'ONGOING' || trip.state === 'COMPLETED'"
              type="button"
              class="ts-btn sm"
              @click="printPlan"
            >
              {{ t('doc.print') }}
            </button>
            <span class="ts-badge mute">{{ t(`role.${trip.role}`) }}</span>
            <span class="ts-badge mute">{{ t('doc.revTrip') }} v{{ trip.version }}</span>
            <span v-if="doc.revisions.value" class="ts-badge mute">
              {{ t('doc.revPlan') }} v{{ doc.revisions.value.plan }}
            </span>
          </div>
        </div>

        <div class="ts-docbar">
          <span class="ts-sub">{{ t('doc.view') }}</span>
          <div class="ts-seg" role="tablist">
            <button type="button" :class="{ on: lens === 'doc' }" role="tab" :aria-selected="lens === 'doc'" @click="lens = 'doc'">
              {{ t('doc.lensDoc') }}
            </button>
            <button type="button" :class="{ on: lens === 'calendar' }" role="tab" :aria-selected="lens === 'calendar'" @click="lens = 'calendar'">
              {{ t('doc.lensCalendar') }}
            </button>
            <button type="button" :class="{ on: lens === 'map' }" role="tab" :aria-selected="lens === 'map'" @click="lens = 'map'">
              {{ t('doc.lensMap') }}
            </button>
            <button type="button" :class="{ on: lens === 'table' }" role="tab" :aria-selected="lens === 'table'" @click="lens = 'table'">
              {{ t('doc.lensTable') }}
            </button>
          </div>
          <span class="ts-push"></span>
          <button type="button" class="ts-btn sm" @click="ui.openDrawer('members')">{{ t('nav.members') }}</button>
          <button type="button" class="ts-btn sm" @click="ui.openDrawer('history')">{{ t('nav.history') }}</button>
          <button type="button" class="ts-btn sm" @click="ui.openDrawer('lists')">{{ t('nav.lists') }}</button>
        </div>

        <div v-if="doc.error.value" class="ts-why ts-err-text">{{ doc.error.value }}</div>

        <template v-if="lens === 'doc'">
          <SectionCard
            id="dates"
            :title="t('doc.sectionDates')"
            :summary="model.sections.dates.summary"
            :status="model.sections.dates.status"
            :status-label="t(`status.${model.sections.dates.status}`)"
            :rev="String(doc.revisions.value?.availability ?? '')"
            :open="open.dates"
            :primary="model.sections.dates.primary"
            @toggle="toggle('dates')"
            @primary="primary('dates')"
          >
            <DatesSection :doc="doc" />
          </SectionCard>

          <SectionCard
            id="ideas"
            :title="t('doc.sectionIdeas')"
            :summary="model.sections.ideas.summary"
            :status="model.sections.ideas.status"
            :status-label="t(`status.${model.sections.ideas.status}`)"
            :rev="String(doc.revisions.value?.votes ?? '')"
            :open="open.ideas"
            :primary="model.sections.ideas.primary"
            @toggle="toggle('ideas')"
            @primary="primary('ideas')"
          >
            <IdeasSection
              ref="ideasRef"
              :doc="doc"
              :create-in-header="model.sections.ideas.primary?.action === 'newProposal'"
              @schedule="schedule"
            />
          </SectionCard>

          <SectionCard
            id="plan"
            :title="t('doc.sectionPlan')"
            :summary="model.sections.plan.summary"
            :status="model.sections.plan.status"
            :status-label="t(`status.${model.sections.plan.status}`)"
            :rev="String(doc.revisions.value?.plan ?? '')"
            :open="open.plan"
            :primary="model.sections.plan.primary"
            @toggle="toggle('plan')"
            @primary="primary('plan')"
          >
            <PlanSection
              ref="planRef"
              :doc="doc"
              :create-in-header="model.sections.plan.primary?.action === 'newItem'"
              :schedule-proposal-id="scheduleProposalId"
            />
          </SectionCard>

          <SectionCard
            id="review"
            :title="t('doc.sectionReview')"
            :summary="model.sections.review.summary"
            :status="model.sections.review.status"
            :status-label="t(`status.${model.sections.review.status}`)"
            :rev="String(doc.revisions.value?.review ?? '')"
            :open="open.review"
            :primary="model.sections.review.primary"
            @toggle="toggle('review')"
            @primary="primary('review')"
          >
            <ReviewSection :doc="doc" />
          </SectionCard>
        </template>

        <div v-else class="ts-card">
          <CalendarLens v-if="lens === 'calendar'" :doc="doc" />
          <MapLens v-else-if="lens === 'map'" :doc="doc" />
          <TableLens v-else :doc="doc" />
        </div>
      </template>
    </div>
  </div>

  <aside
    v-if="ui.rightPanel && trip"
    class="ts-rpanel"
    :class="{ resizing }"
    :style="{ width: `${ui.rightWidth}px` }"
    :aria-label="t('nav.openItems')"
  >
    <div
      class="ts-rpanel-resizer"
      role="separator"
      aria-orientation="vertical"
      :aria-label="t('nav.resizePanel')"
      @pointerdown="startResize"
    />
    <div class="tabs">
      <button type="button" :class="{ on: ui.rightTab === 'open' }" @click="ui.rightTab = 'open'">
        {{ t('nav.openItems') }} ({{ openCount }})
      </button>
      <button type="button" :class="{ on: ui.rightTab === 'ai' }" @click="ui.rightTab = 'ai'">
        {{ t('nav.assistant') }}
      </button>
      <button type="button" class="ts-btn ghost sm" :aria-label="t('nav.hidePanel')" @click="ui.rightPanel = false">
        ✕
      </button>
    </div>
    <div class="body">
      <OpenItemsPanel v-if="ui.rightTab === 'open'" :items="model.openItems" @go="goItem" />
      <AssistantPanel v-else :doc="doc" />
    </div>
  </aside>

  <button v-if="!ui.rightPanel && trip" type="button" class="ts-rpanel-fab" @click="ui.rightPanel = true">
    {{ t('nav.openItems') }} ({{ openCount }})
  </button>

  <AppDrawer
    :open="ui.drawer !== null"
    :title="t('nav.members')"
    :tabs="drawerTabs"
    :tab="drawerTab"
    @close="ui.openDrawer(null)"
    @tab="onDrawerTab"
  >
    <MembersDrawer v-if="drawerTab === 'members'" :doc="doc" @left="afterLeave" />
    <SettingsDrawer v-else-if="drawerTab === 'settings'" :doc="doc" @deleted="afterDelete" />
    <HistoryDrawer v-else-if="drawerTab === 'history'" :doc="doc" />
    <ListsDrawer v-else :doc="doc" />
  </AppDrawer>
</template>
