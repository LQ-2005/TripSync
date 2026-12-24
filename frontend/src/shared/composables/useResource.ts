import { ref, type Ref } from 'vue'
import { describeError } from '../api/client'

export interface Resource<T> {
  data: Ref<T | null>
  loading: Ref<boolean>
  loaded: Ref<boolean>
  error: Ref<string>
  reload: () => Promise<void>
}

/**
 * Read path of the data layer. Every GET in the application goes through this so that
 * loading, error text and reloading behave the same on every screen.
 */
export function useResource<T>(fetcher: () => Promise<T>, immediate = true): Resource<T> {
  const data = ref<T | null>(null) as Ref<T | null>
  const loading = ref(false)
  const loaded = ref(false)
  const error = ref('')

  async function reload(): Promise<void> {
    loading.value = true
    error.value = ''
    try {
      data.value = await fetcher()
      loaded.value = true
    } catch (failure) {
      error.value = describeError(failure)
    } finally {
      loading.value = false
    }
  }

  if (immediate) {
    void reload()
  }

  return { data, loading, loaded, error, reload }
}
