import type { AppModule } from '../../app/module'

/**
 * The admin console has its own shell (no traveller rail). The screens are honest
 * placeholders until M12 is built; the route already requires the administrator role.
 */
export const adminModule: AppModule = {
  id: 'admin',
  titleKey: 'admin.title',
  enabled: true,
  routes: [
    {
      path: '/admin',
      name: 'admin',
      component: () => import('./AdminView.vue'),
      meta: { layout: 'admin', admin: true }
    }
  ],
  nav: [{ id: 'admin', group: 'personal', labelKey: 'nav.admin', icon: 'admin', route: 'admin', admin: true }]
}
