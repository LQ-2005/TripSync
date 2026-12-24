<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import FullCalendar from '@fullcalendar/vue3'
import zhCn from '@fullcalendar/core/locales/zh-cn'
import dayGridPlugin from '@fullcalendar/daygrid'
import timeGridPlugin from '@fullcalendar/timegrid'
import interactionPlugin from '@fullcalendar/interaction'
import type { CalendarOptions, EventClickArg } from '@fullcalendar/core'

export interface CalendarEvent {
  id: string
  title: string
  start: string
  end: string
  level?: 'ERROR' | 'WARNING' | 'SUGGESTION'
}

const props = defineProps<{ events: CalendarEvent[]; initialDate?: string; todayLabel?: string }>()
const { locale } = useI18n()
const emit = defineEmits<{ (event: 'pick', id: string): void }>()

const options = computed<CalendarOptions>(() => ({
  plugins: [dayGridPlugin, timeGridPlugin, interactionPlugin],
  initialView: 'timeGridWeek',
  initialDate: props.initialDate,
  firstDay: 1,
  locale: locale.value.startsWith('zh') ? zhCn : 'en',
  headerToolbar: { left: 'prev,next today', center: 'title', right: 'timeGridWeek,dayGridMonth' },
  buttonText: { today: props.todayLabel ?? 'Today' },
  slotMinTime: '06:00:00',
  slotMaxTime: '24:00:00',
  slotDuration: '00:30:00',
  slotLabelInterval: '01:00:00',
  slotLabelFormat: { hour: '2-digit', minute: '2-digit', hour12: false },
  eventTimeFormat: { hour: '2-digit', minute: '2-digit', hour12: false },
  dayHeaderFormat: { weekday: 'short', month: 'numeric', day: 'numeric' },
  allDaySlot: false,
  height: 'auto',
  nowIndicator: true,
  expandRows: true,
  fixedWeekCount: false,
  dayMaxEvents: 4,
  eventDisplay: 'block',
  events: props.events.map((event) => ({
    id: event.id,
    title: event.title,
    start: event.start,
    end: event.end,
    classNames: event.level ? [`ts-cal-${event.level.toLowerCase()}`] : []
  })),
  eventClick: (arg: EventClickArg) => emit('pick', arg.event.id)
}))
</script>

<template>
  <div class="ts-cal">
    <FullCalendar :options="options" />
  </div>
</template>

<style>
.ts-cal {
  border: 1px solid var(--ts-line);
  border-radius: 16px;
  padding: 14px 16px 10px;
  background: var(--ts-card);
  box-shadow: var(--ts-shadow);
}

.ts-cal .fc {
  --fc-border-color: var(--ts-line);
  --fc-page-bg-color: var(--ts-card);
  --fc-neutral-bg-color: var(--ts-line-2);
  --fc-today-bg-color: var(--ts-teal-soft);
  --fc-now-indicator-color: var(--ts-err);
  --fc-button-bg-color: var(--ts-card);
  --fc-button-border-color: var(--ts-line);
  --fc-button-text-color: var(--ts-ink);
  --fc-button-hover-bg-color: var(--ts-teal-soft);
  --fc-button-hover-border-color: var(--ts-teal);
  --fc-button-active-bg-color: var(--ts-teal);
  --fc-button-active-border-color: var(--ts-teal);
  font-size: 13px;
  color: var(--ts-ink);
}

.ts-cal .fc .fc-toolbar {
  margin-bottom: 12px;
  gap: 10px;
  flex-wrap: wrap;
}

.ts-cal .fc .fc-toolbar-title {
  font-size: 18px;
  font-weight: 700;
  letter-spacing: -0.2px;
  color: var(--ts-ink);
}

.ts-cal .fc .fc-button {
  border-radius: 9px;
  padding: 5px 11px;
  font-size: 12.5px;
  font-weight: 600;
  box-shadow: none;
  text-transform: none;
  transition: background 0.15s, color 0.15s, border-color 0.15s;
}

.ts-cal .fc .fc-button .fc-icon {
  font-size: 1.1em;
}

.ts-cal .fc .fc-button-primary:not(:disabled).fc-button-active,
.ts-cal .fc .fc-button-primary:not(:disabled):active {
  background: var(--ts-teal);
  border-color: var(--ts-teal);
  color: #fff;
}

.ts-cal .fc .fc-button-primary:focus {
  box-shadow: 0 0 0 2px var(--ts-teal-soft);
}

.ts-cal .fc .fc-col-header-cell {
  background: transparent;
  padding: 6px 0;
  border-bottom: 1px solid var(--ts-line);
}

.ts-cal .fc .fc-col-header-cell-cushion {
  font-size: 12px;
  font-weight: 600;
  color: var(--ts-muted);
  text-decoration: none;
  padding: 4px 6px;
  border-radius: 8px;
}

.ts-cal .fc .fc-col-header-cell.fc-day-today .fc-col-header-cell-cushion {
  background: var(--ts-teal);
  color: #fff;
}

.ts-cal .fc .fc-timegrid-slot-label-cushion {
  font-size: 11px;
  color: var(--ts-faint);
  padding-right: 6px;
}

.ts-cal .fc .fc-timegrid-slot {
  height: 2.6em;
}

.ts-cal .fc .fc-timegrid-slot-minor {
  border-top-style: dotted;
  border-top-color: var(--ts-line);
}

.ts-cal .fc .fc-daygrid-day-number,
.ts-cal .fc .fc-timegrid-col-frame {
  color: var(--ts-ink);
}

.ts-cal .fc .fc-scrollgrid {
  border-radius: 11px;
  overflow: hidden;
  border-color: var(--ts-line);
}

.ts-cal .fc .fc-scrollgrid-section > * {
  border-color: var(--ts-line);
}

.ts-cal .fc .fc-timegrid-now-indicator-line {
  border-width: 2px 0 0;
}

.ts-cal .fc-event {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  background: var(--ts-teal-soft);
  border: 1px solid var(--ts-teal-line);
  border-left: 3px solid var(--ts-teal);
  color: var(--ts-teal-ink);
  border-radius: 8px;
  padding: 4px 7px;
  font-size: 12px;
  font-weight: 600;
  line-height: 1.35;
  box-shadow: 0 1px 2px rgba(18, 47, 69, 0.08);
  cursor: pointer;
  transition: transform 0.12s ease, box-shadow 0.12s ease;
}

.ts-cal .fc-event:hover {
  transform: translateY(-1px);
  box-shadow: 0 3px 10px rgba(18, 47, 69, 0.14);
}

.ts-cal .fc-event .fc-event-main,
.ts-cal .fc-event .fc-event-main-frame,
.ts-cal .fc-event .fc-event-title-container {
  min-width: 0;
  overflow: hidden;
}

.ts-cal .fc-event .fc-event-title {
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.ts-cal .fc-event .fc-event-time {
  font-weight: 500;
  opacity: 0.8;
  margin-right: 4px;
}

.ts-cal .fc-event.ts-cal-error {
  background: var(--ts-err-soft);
  border-color: #efc4bf;
  border-left-color: var(--ts-err);
  color: var(--ts-err);
}

.ts-cal .fc-event.ts-cal-warning {
  background: var(--ts-warn-soft);
  border-color: #f0d9b5;
  border-left-color: var(--ts-warn);
  color: var(--ts-warn);
}

.ts-cal .fc-event.ts-cal-suggestion {
  background: var(--ts-info-soft);
  border-color: #cbd9f7;
  border-left-color: var(--ts-info);
  color: var(--ts-info);
}

.ts-cal-legend {
  display: flex;
  gap: 14px;
  flex-wrap: wrap;
  font-size: 12px;
  color: var(--ts-muted);
  margin: 0 0 10px;
  align-items: center;
}

.ts-cal-legend span {
  display: inline-flex;
  align-items: center;
  gap: 5px;
}

.ts-cal-legend i {
  width: 10px;
  height: 10px;
  border-radius: 3px;
  background: var(--ts-teal);
  display: inline-block;
}

.ts-cal-legend i.warn {
  background: var(--ts-warn);
}

.ts-cal-legend i.err {
  background: var(--ts-err);
}
</style>
