import type { AppModule } from '../../app/module'

export const tripsModule: AppModule = {
  id: 'trips',
  titleKey: 'trips.title',
  enabled: true,
  routes: [
    {
      path: '/trips',
      name: 'trips',
      component: () => import('./TripsView.vue'),
      meta: { layout: 'app', rail: true }
    },
    {
      path: '/trips/new',
      name: 'trip-new',
      component: () => import('./NewTripView.vue'),
      meta: { layout: 'app', rail: true }
    }
  ],
  nav: [
    { id: 'new-trip', group: 'trips', labelKey: 'nav.newTrip', icon: 'plus', route: 'trip-new' }
  ],
  watches: ['trip']
}
