import type { AppModule } from '../../app/module'

export const documentModule: AppModule = {
  id: 'document',
  titleKey: 'app.document',
  enabled: true,
  routes: [
    {
      path: '/trips/:id',
      name: 'trip',
      component: () => import('./DocumentView.vue'),
      meta: { layout: 'app', rail: true, rightPanel: true }
    }
  ],
  nav: [
    { id: 'members', group: 'trip', labelKey: 'nav.members', icon: 'members', action: 'drawer', drawer: 'members', tripOnly: true },
    { id: 'history', group: 'trip', labelKey: 'nav.history', icon: 'history', action: 'drawer', drawer: 'history', tripOnly: true },
    { id: 'lists', group: 'trip', labelKey: 'nav.lists', icon: 'lists', action: 'drawer', drawer: 'lists', tripOnly: true },
    { id: 'panel', group: 'trip', labelKey: 'nav.showPanel', icon: 'panel', action: 'panel', tripOnly: true }
  ],
  watches: ['trip', 'plan', 'roster', 'votes', 'review', 'proposals', 'availability', 'comments'],
  documentSections: [
    { id: 'dates', labelKey: 'doc.sectionDates' },
    { id: 'ideas', labelKey: 'doc.sectionIdeas' },
    { id: 'plan', labelKey: 'doc.sectionPlan' },
    { id: 'review', labelKey: 'doc.sectionReview' }
  ]
}
