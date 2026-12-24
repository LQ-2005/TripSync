import type { AppModule } from '../../app/module'

export const inboxModule: AppModule = {
  id: 'inbox',
  titleKey: 'inbox.title',
  enabled: true,
  routes: [
    {
      path: '/inbox',
      name: 'inbox',
      component: () => import('./InboxView.vue'),
      meta: { layout: 'app', rail: true }
    }
  ],
  nav: [{ id: 'inbox', group: 'personal', labelKey: 'nav.inbox', icon: 'inbox', route: 'inbox', badge: 'inbox' }],
  watches: ['comments']
}
