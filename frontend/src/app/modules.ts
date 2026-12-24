import type { RouteRecordRaw } from 'vue-router'
import type { RevisionDomain } from '../shared/api/types'
import type { AppModule, NavGroup, NavItem } from './module'
import { adminModule } from '../features/admin/module'
import { authModule } from '../features/auth/module'
import { documentModule } from '../features/document/module'
import { inboxModule } from '../features/inbox/module'
import { inviteModule } from '../features/invite/module'
import { profileModule } from '../features/profile/module'
import { tripsModule } from '../features/trips/module'
import { plannedModules } from './planned'

/**
 * The module registry. The shell (layouts, rail, command palette, polling) reads only from
 * here, so a new feature is added by creating `features/<name>/module.ts` and listing it
 * below — no shell file changes.
 */
export const modules: AppModule[] = [
  authModule,
  tripsModule,
  documentModule,
  inviteModule,
  inboxModule,
  profileModule,
  adminModule,
  ...plannedModules
]

export interface NavEntry {
  item: NavItem
  /** False for a planned module: the entry is shown, but disabled. */
  enabled: boolean
}

/** Routes of every enabled module. */
export function moduleRoutes(): RouteRecordRaw[] {
  return modules.filter((module) => module.enabled).flatMap((module) => module.routes ?? [])
}

/** Navigation entries of every module, optionally limited to one rail group. */
export function navEntries(group?: NavGroup): NavEntry[] {
  return modules.flatMap((module) =>
    (module.nav ?? [])
      .filter((item) => !group || item.group === group)
      .map((item) => ({ item, enabled: module.enabled }))
  )
}

/** Anchors a module contributes to the trip document. */
export function documentSections(): { id: string; labelKey: string }[] {
  return modules.filter((module) => module.enabled).flatMap((module) => module.documentSections ?? [])
}

/** Revision domains at least one enabled module reads; polling refetches nothing else. */
export function watchedDomains(): RevisionDomain[] {
  const domains = new Set<RevisionDomain>()
  for (const module of modules.filter((candidate) => candidate.enabled)) {
    for (const domain of module.watches ?? []) {
      domains.add(domain)
    }
  }
  return [...domains]
}
