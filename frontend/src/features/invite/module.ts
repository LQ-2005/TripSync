import type { AppModule } from '../../app/module'

export const inviteModule: AppModule = {
  id: 'invite',
  titleKey: 'invite.title',
  enabled: true,
  routes: [
    {
      path: '/invite',
      name: 'invite',
      component: () => import('./InviteView.vue'),
      meta: { public: true, layout: 'app', rail: false }
    }
  ]
}
