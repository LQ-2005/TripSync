import { createRouter, createWebHistory } from 'vue-router'
import { moduleRoutes } from './modules'
import { useSession } from './stores/session'

/**
 * Routes come from the module registry. The guard asks the server who the visitor is before
 * the first navigation: GET /session also hands out the CSRF token every write needs.
 */
export const router = createRouter({
  history: createWebHistory(),
  routes: [
    { path: '/', redirect: '/trips' },
    ...moduleRoutes(),
    { path: '/:pathMatch(.*)*', redirect: '/trips' }
  ],
  scrollBehavior(to, _from, saved) {
    // The trip document scrolls to its own anchors.
    if (to.hash) {
      return false
    }
    return saved ?? { top: 0 }
  }
})

router.beforeEach(async (to) => {
  const session = useSession()
  if (!session.ready) {
    try {
      await session.bootstrap()
    } catch {
      // The screen itself reports the failure; the guard only decides where to go.
    }
  }

  const signedIn = session.account !== null
  if (to.meta.public) {
    return to.name === 'auth' && signedIn ? { path: '/trips' } : true
  }
  if (!signedIn) {
    return { path: '/auth', query: { next: to.fullPath } }
  }
  if (to.meta.admin && !session.admin) {
    return { path: '/trips' }
  }
  return true
})
