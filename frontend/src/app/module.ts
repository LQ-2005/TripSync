import type { RouteRecordRaw } from 'vue-router'
import type { RevisionDomain } from '../shared/api/types'

declare module 'vue-router' {
  interface RouteMeta {
    /** Which shell renders the screen. */
    layout?: 'app' | 'auth' | 'admin'
    /** Reachable without a session (sign in, invitation landing). */
    public?: boolean
    /** Show the global rail. */
    rail?: boolean
    /** The screen renders the right context panel itself. */
    rightPanel?: boolean
    /** Administrators only. */
    admin?: boolean
  }
}

export type NavGroup = 'trips' | 'personal' | 'trip'

export interface NavItem {
  id: string
  group: NavGroup
  labelKey: string
  icon: string
  /** Route name to navigate to; omitted when the item triggers an overlay instead. */
  route?: string
  /** Shell action instead of navigation. */
  action?: 'drawer' | 'panel'
  drawer?: 'members' | 'settings' | 'history' | 'lists'
  /** Only shown to administrators. */
  admin?: boolean
  /** Only shown while a trip document is open. */
  tripOnly?: boolean
  /** Badge source resolved by the shell. */
  badge?: 'openItems' | 'inbox'
}

/**
 * A feature module declares everything the shell needs: its routes, its navigation entries,
 * the revision domains it depends on and the document sections it contributes. Adding M08, M10,
 * M11 or M12 means adding one folder plus one entry in app/modules.ts — the shell, the rail,
 * the command palette and the polling logic need no change.
 */
export interface AppModule {
  id: string
  titleKey: string
  /** Disabled modules stay visible as "coming soon" instead of disappearing. */
  enabled: boolean
  routes?: RouteRecordRaw[]
  nav?: NavItem[]
  /** Revision domains this module reads; polling refetches only what changed. */
  watches?: RevisionDomain[]
  /** Anchors inside the trip document, used for deep links and the command palette. */
  documentSections?: { id: string; labelKey: string }[]
}
