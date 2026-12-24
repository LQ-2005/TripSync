import type { AppModule } from '../../app/module'

export const profileModule: AppModule = {
  id: 'profile',
  titleKey: 'profile.title',
  enabled: true,
  routes: [
    {
      path: '/profile',
      name: 'profile',
      component: () => import('./ProfileView.vue'),
      meta: { layout: 'app', rail: true }
    }
  ],
  nav: [{ id: 'profile', group: 'personal', labelKey: 'nav.profile', icon: 'profile', route: 'profile' }]
}
