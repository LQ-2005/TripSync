<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useUi } from '../../../app/stores/ui'
import { useMutation } from '../../../shared/composables/useMutation'
import type { Comment } from '../../../shared/api/types'
import { documentApi } from '../api'
import type { TripDocument } from '../useTripDocument'

/** M10 flat proposal comments: short text, author and time, author or organiser removal. */
const props = defineProps<{ doc: TripDocument; proposalId: number }>()
const { t } = useI18n()
const ui = useUi()

const comments = ref<Comment[]>([])
const text = ref('')
const loading = ref(false)

const tripId = computed(() => props.doc.trip.value!.id)
const organiser = computed(() => props.doc.trip.value?.role === 'ORGANISER')
const readOnly = computed(
  () => props.doc.trip.value?.state === 'COMPLETED' || props.doc.trip.value?.state === 'CANCELLED'
)

async function load(): Promise<void> {
  loading.value = true
  try {
    comments.value = await documentApi.comments(tripId.value, props.proposalId)
  } catch {
    comments.value = []
  } finally {
    loading.value = false
  }
}

const add = useMutation(
  (context) => documentApi.addComment(tripId.value, context, props.proposalId, text.value),
  { idempotent: true }
)

const remove = useMutation((_context, comment: Comment) =>
  documentApi.deleteComment(tripId.value, props.proposalId, comment.id)
)

async function submit(): Promise<void> {
  if (!text.value.trim()) {
    return
  }
  const created = await add.run()
  if (created) {
    comments.value = [...comments.value, created]
    text.value = ''
    await props.doc.refresh(['comments'])
  }
}

async function destroy(comment: Comment): Promise<void> {
  const result = await remove.run(comment)
  if (result !== undefined) {
    comments.value = comments.value.filter((entry) => entry.id !== comment.id)
    await props.doc.refresh(['comments'])
  }
}

function canDelete(comment: Comment): boolean {
  return organiser.value || (props.doc.myMemberId.value !== null && comment.author.id === props.doc.myMemberId.value)
}

watch(
  () => props.proposalId,
  () => void load(),
  { immediate: true }
)
// Polling bumps the comments revision; reload the list when another member wrote or removed one.
watch(
  () => props.doc.revisions.value?.comments,
  () => void load()
)
</script>

<template>
  <div class="ts-comments">
    <div class="ts-comments-head">
      <span class="ts-label">{{ t('comments.title') }}</span>
      <span class="ts-badge mute">{{ comments.length }}</span>
      <span v-if="loading" class="ts-sub">{{ t('common.loading') }}</span>
    </div>
    <p v-if="comments.length === 0" class="ts-sub ts-comments-empty">{{ t('comments.empty') }}</p>
    <ul v-else class="ts-comment-list">
      <li v-for="comment in comments" :key="comment.id" class="ts-comment">
        <span class="ts-comment-avatar" aria-hidden="true">{{ comment.author.name.slice(0, 1) }}</span>
        <div class="ts-comment-main">
          <div class="ts-comment-meta">
            <b>{{ comment.author.name }}</b>
            <span class="ts-sub">{{ comment.createdAt.slice(0, 16).replace('T', ' ') }}</span>
            <span class="ts-push"></span>
            <button
              v-if="canDelete(comment) && !readOnly"
              type="button"
              class="ts-btn ghost sm"
              @click="destroy(comment)"
            >
              {{ t('common.delete') }}
            </button>
          </div>
          <div class="ts-comment-text">{{ comment.text }}</div>
        </div>
      </li>
    </ul>
    <form v-if="!readOnly" class="ts-comment-form" @submit.prevent="submit">
      <textarea
        v-model="text"
        rows="2"
        maxlength="255"
        :placeholder="t('comments.placeholder')"
        :aria-label="t('comments.placeholder')"
      />
      <div class="ts-comment-actions">
        <span class="ts-sub">{{ text.length }}/255</span>
        <span class="ts-push"></span>
        <button type="submit" class="ts-btn go sm" :disabled="add.busy.value || !text.trim()">
          {{ t('comments.send') }}
        </button>
      </div>
    </form>
    <span v-if="add.error.value" class="ts-err-text">{{ add.error.value }}</span>
    <span v-if="remove.error.value" class="ts-err-text">{{ remove.error.value }}</span>
  </div>
</template>
