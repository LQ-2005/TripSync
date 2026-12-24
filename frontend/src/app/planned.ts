import type { AppModule } from './module'

/**
 * Features that are designed but not built yet (M08 assistant, M10 comments, M11 places).
 * They stay in the registry as disabled entries so the shell shows them as "coming soon"
 * instead of hiding the plan, and so building one later is a folder plus one line here.
 */
export const plannedModules: AppModule[] = []
