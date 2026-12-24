/** One row of the command palette (⌘K). */
export interface PaletteItem {
  id: string
  label: string
  hint?: string
  /** Planned features are listed but cannot be picked. */
  disabled?: boolean
}
