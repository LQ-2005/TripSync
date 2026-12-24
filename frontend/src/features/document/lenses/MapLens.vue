<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { describeError } from '../../../shared/api/client'
import type { MapStop } from '../../../shared/api/types'
import { documentApi } from '../api'
import type { TripDocument } from '../useTripDocument'

/** M11 daily map: numbered stops in visit order with transfer estimates and a schematic fallback. */
const props = defineProps<{ doc: TripDocument }>()
const { t } = useI18n()

const stops = ref<MapStop[]>([])
const day = ref('')
const error = ref('')
const loading = ref(false)
const selectedId = ref<number | null>(null)

const days = computed(() => props.doc.itinerary.value?.days ?? [])
const selected = computed(() => stops.value.find((stop) => stop.itemId === selectedId.value) ?? null)

function itemOf(stop: MapStop) {
  return props.doc.itinerary.value?.items.find((entry) => entry.id === stop.itemId)
}

function proposalOf(stop: MapStop) {
  const item = itemOf(stop)
  return props.doc.proposals.value.find((entry) => entry.id === item?.slot.proposalId)
}

function proposalName(stop: MapStop): string {
  return proposalOf(stop)?.activity.name ?? stop.location?.name ?? `#${stop.itemId}`
}

function timeLabel(stop: MapStop): string {
  const slot = itemOf(stop)?.slot
  if (!slot?.start?.local) {
    return '—'
  }
  const start = slot.start.local.replace('T', ' ')
  const end = slot.end?.local ? slot.end.local.slice(11, 16) : ''
  return end ? `${start}–${end}` : start
}

function descriptionOf(stop: MapStop): string {
  return proposalOf(stop)?.activity.description ?? ''
}

function selectStop(id: number): void {
  selectedId.value = id
}

async function load(): Promise<void> {
  const trip = props.doc.trip.value
  if (!trip) {
    return
  }
  loading.value = true
  error.value = ''
  try {
    stops.value = await documentApi.map(trip.id, day.value || undefined)
    if (!stops.value.some((stop) => stop.itemId === selectedId.value)) {
      selectedId.value = stops.value.length > 0 ? stops.value[0].itemId : null
    }
  } catch (failure) {
    error.value = describeError(failure)
    stops.value = []
    selectedId.value = null
  } finally {
    loading.value = false
  }
}

watch(
  () => props.doc.trip.value?.id,
  () => {
    day.value = days.value[0] ?? ''
    void load()
  },
  { immediate: true }
)
watch(day, () => void load())
watch(
  () => props.doc.revisions.value?.plan,
  () => void load()
)

const located = computed(() =>
  stops.value
    .map((stop, index) => ({ stop, index }))
    .filter((entry) => entry.stop.location?.latitude !== undefined && entry.stop.location?.longitude !== undefined)
)

const points = computed(() => {
  const entries = located.value
  if (entries.length === 0) {
    return []
  }
  const lats = entries.map((entry) => entry.stop.location!.latitude as number)
  const lngs = entries.map((entry) => entry.stop.location!.longitude as number)
  const minLat = Math.min(...lats)
  const maxLat = Math.max(...lats)
  const minLng = Math.min(...lngs)
  const maxLng = Math.max(...lngs)
  const latSpan = maxLat - minLat || 0.01
  const lngSpan = maxLng - minLng || 0.01
  return entries.map((entry) => ({
    id: entry.stop.itemId,
    number: entry.index + 1,
    label: proposalName(entry.stop),
    x: 10 + ((entry.stop.location!.longitude! - minLng) / lngSpan) * 80,
    y: 88 - ((entry.stop.location!.latitude! - minLat) / latSpan) * 76
  }))
})

/* ---------- AMap JS API basemap with schematic fallback ---------- */
// Build-time configuration from frontend/.env (VITE_ prefix). Both empty keeps the schematic.
const AMAP_KEY = ((import.meta.env.VITE_AMAP_JS_KEY as string | undefined) ?? '').trim()
const AMAP_SECURITY = ((import.meta.env.VITE_AMAP_JS_SECURITY as string | undefined) ?? '').trim()
const AMAP_COLOR = '#006c65'

const mapEl = ref<HTMLElement | null>(null)
const mapState = ref<'off' | 'loading' | 'ready' | 'failed'>('off')
const realMapEnabled = computed(() => AMAP_KEY !== '' && mapState.value !== 'failed')
const realMap = computed(() => AMAP_KEY !== '' && mapState.value === 'ready')

let amapLoader: Promise<any> | null = null

function loadAmap(): Promise<any> {
  const w = window as any
  if (w.AMap) {
    return Promise.resolve(w.AMap)
  }
  if (!amapLoader) {
    amapLoader = new Promise((resolve, reject) => {
      if (AMAP_SECURITY) {
        w._AMapSecurityConfig = { securityJsCode: AMAP_SECURITY }
      }
      const script = document.createElement('script')
      script.src = `https://webapi.amap.com/maps?v=2.0&key=${encodeURIComponent(AMAP_KEY)}`
      script.async = true
      script.onload = () => (w.AMap ? resolve(w.AMap) : reject(new Error('AMap unavailable')))
      script.onerror = () => reject(new Error('AMap failed to load'))
      document.head.appendChild(script)
    })
  }
  return amapLoader
}

function escapeHtml(text: string): string {
  return text.replace(/[&<>"]/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[char] as string))
}

function pinContent(number: number, label: string, active: boolean): string {
  return `<div class="ts-amap-pin${active ? ' sel' : ''}"><b>${number}</b><span>${escapeHtml(label)}</span></div>`
}

let amap: any = null
let markers: any[] = []
const markerByStop = new Map<number, any>()
let drawToken = 0

function destroyMap(): void {
  drawToken += 1
  if (amap) {
    try {
      amap.destroy()
    } catch {
      /* the map may already be detached */
    }
    amap = null
  }
  markers = []
  markerByStop.clear()
  if (mapState.value === 'ready' || mapState.value === 'loading') {
    mapState.value = 'off'
  }
}

async function drawRealMap(): Promise<void> {
  if (AMAP_KEY === '' || stops.value.length === 0 || located.value.length === 0) {
    return
  }
  const token = ++drawToken
  mapState.value = 'loading'
  await nextTick()
  if (token !== drawToken || !mapEl.value) {
    return
  }
  try {
    const AMap = await loadAmap()
    if (token !== drawToken || !mapEl.value) {
      return
    }
    if (amap && amap.getContainer && amap.getContainer() !== mapEl.value) {
      try {
        amap.destroy()
      } catch {
        /* ignore */
      }
      amap = null
    }
    if (amap) {
      amap.clearMap()
    } else {
      amap = new AMap.Map(mapEl.value, { viewMode: '2D', zoom: 13, resizeEnable: true })
    }
    markers = []
    markerByStop.clear()
    for (const entry of located.value) {
      const position: [number, number] = [entry.stop.location!.longitude!, entry.stop.location!.latitude!]
      const marker = new AMap.Marker({
        position,
        anchor: 'center',
        content: pinContent(entry.index + 1, proposalName(entry.stop), selectedId.value === entry.stop.itemId)
      })
      marker.on('click', () => selectStop(entry.stop.itemId))
      markerByStop.set(entry.stop.itemId, marker)
      markers.push(marker)
    }
    amap.add(markers)
    if (located.value.length > 1) {
      const line = new AMap.Polyline({
        path: located.value.map((entry) => [entry.stop.location!.longitude!, entry.stop.location!.latitude!]),
        strokeColor: AMAP_COLOR,
        strokeWeight: 4,
        strokeStyle: 'dashed',
        strokeDasharray: [8, 8],
        lineJoin: 'round'
      })
      amap.add(line)
    }
    if (located.value.length === 1) {
      amap.setZoomAndCenter(15, [located.value[0].stop.location!.longitude!, located.value[0].stop.location!.latitude!])
    } else {
      amap.setFitView(markers, false, [60, 60, 60, 60])
    }
    mapState.value = 'ready'
  } catch {
    if (token !== drawToken) {
      return
    }
    if (amap) {
      try {
        amap.destroy()
      } catch {
        /* ignore */
      }
      amap = null
    }
    markers = []
    markerByStop.clear()
    mapState.value = 'failed'
  }
}

function refreshSelection(): void {
  if (mapState.value !== 'ready') {
    return
  }
  for (const entry of located.value) {
    const marker = markerByStop.get(entry.stop.itemId)
    if (marker) {
      marker.setContent(pinContent(entry.index + 1, proposalName(entry.stop), selectedId.value === entry.stop.itemId))
    }
  }
}

watch(
  [() => stops.value, () => AMAP_KEY],
  () => {
    if (AMAP_KEY === '' || stops.value.length === 0 || located.value.length === 0) {
      destroyMap()
      return
    }
    void drawRealMap()
  },
  { immediate: true, flush: 'post' }
)
watch(selectedId, () => refreshSelection())
onBeforeUnmount(() => destroyMap())

function estimateLabel(stop: MapStop): string {
  const next = stop.next
  if (!next) {
    return ''
  }
  if (next.minutes === undefined || next.minutes === null) {
    return t('map.unknown')
  }
  const source = t(`map.source.${next.source}`)
  return next.manualCheck
    ? `${next.minutes} min · ${source} · ${t('plan.transferManual')}`
    : `${next.minutes} min · ${source}`
}
</script>

<template>
  <div class="ts-stack">
    <div class="ts-row">
      <label class="ts-field">
        <span class="ts-label">{{ t('map.day') }}</span>
        <select v-model="day">
          <option v-for="entry in days" :key="entry" :value="entry">{{ entry }}</option>
        </select>
      </label>
      <span class="ts-push"></span>
      <span v-if="loading" class="ts-sub">{{ t('common.loading') }}</span>
      <button type="button" class="ts-btn sm" @click="load">{{ t('common.reload') }}</button>
    </div>
    <div v-if="error" class="ts-row">
      <span class="ts-err-text">{{ error }}</span>
    </div>

    <div v-if="stops.length === 0 && !loading" class="ts-empty">{{ t('map.empty') }}</div>

    <template v-else>
      <template v-if="points.length > 0">
        <div v-if="realMapEnabled" ref="mapEl" class="ts-mapwrap ts-amap" style="min-height: 260px"></div>
        <div v-if="mapState === 'loading'" class="ts-sub">{{ t('map.loading') }}</div>
        <div v-if="!realMapEnabled" class="ts-mapwrap" style="min-height: 260px">
          <svg viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true" style="position: absolute; inset: 0; width: 100%; height: 100%">
            <line
              v-for="(point, index) in points.slice(1)"
              :key="`line-${point.id}`"
              :x1="points[index].x"
              :y1="points[index].y"
              :x2="point.x"
              :y2="point.y"
              stroke="var(--ts-teal)"
              stroke-width="0.5"
              stroke-dasharray="1.5 1.5"
            />
          </svg>
          <div
            v-for="point in points"
            :key="point.id"
            class="ts-pin"
            role="button"
            tabindex="0"
            style="cursor: pointer"
            :style="{
              left: `${point.x}%`,
              top: `${point.y}%`,
              borderColor: selectedId === point.id ? 'var(--ts-teal)' : undefined
            }"
            @click="selectStop(point.id)"
            @keydown.enter="selectStop(point.id)"
          >
            <b>{{ point.number }}</b>
            <span>{{ point.label }}</span>
          </div>
        </div>
        <p v-if="mapState === 'failed'" class="ts-sub">{{ t('map.fallback') }}</p>
      </template>
      <p v-else class="ts-sub">{{ t('map.noCoordinates') }}</p>
      <div v-if="selected" class="ts-card ts-stack">
        <h3>{{ t('map.detail') }} · {{ proposalName(selected) }}</h3>
        <div class="ts-sub">{{ t('map.address') }}: {{ selected.location?.address ?? '—' }}</div>
        <div class="ts-sub">{{ t('map.time') }}: {{ timeLabel(selected) }}</div>
        <div v-if="selected.next" class="ts-sub">{{ t('map.next') }}: {{ estimateLabel(selected) }}</div>
        <div v-if="descriptionOf(selected)">{{ descriptionOf(selected) }}</div>
      </div>
      <p v-else class="ts-sub">{{ t('map.noSelection') }}</p>
      <p v-if="realMap" class="ts-sub">{{ t('map.noteAmap') }}</p>
    </template>
  </div>
</template>
