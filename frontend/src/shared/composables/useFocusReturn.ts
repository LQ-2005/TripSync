import { onBeforeUnmount, watch, type Ref } from 'vue'

/**
 * Overlay hygiene: remember the control that opened a drawer or modal and give the focus
 * back when it closes, so keyboard users never lose their place.
 */
export function useFocusReturn(open: Ref<boolean>): void {
  let trigger: HTMLElement | null = null

  watch(open, (isOpen) => {
    if (isOpen) {
      trigger = document.activeElement instanceof HTMLElement ? document.activeElement : null
      return
    }
    if (trigger) {
      trigger.focus()
      trigger = null
    }
  })

  onBeforeUnmount(() => {
    trigger = null
  })
}
