import { http } from '../../shared/api/client'
import type { Trip, TripInput } from '../../shared/api/types'
import type { WriteContext } from '../../shared/composables/useMutation'

export const tripsApi = {
  list: () => http.get<Trip[]>('/trips').then((response) => response.data),
  create: (context: WriteContext, input: TripInput) =>
    http.post<Trip>('/trips', input, { headers: context.headers }).then((response) => response.data)
}
