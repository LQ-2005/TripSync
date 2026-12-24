import type { AppModule } from '../../app/module'

export const authModule: AppModule = {
  id: 'auth',
  titleKey: 'auth.title',
  enabled: true,
  routes: [
    {
      path: '/auth',
      name: 'auth',
      component: () => import('./AuthView.vue'),
      meta: { public: true, layout: 'auth' }
    }
  ]
}
