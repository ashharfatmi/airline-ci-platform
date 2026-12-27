export interface PageRoute { id: number; origin: string; destination: string; active: boolean }

export type InventoryStatus = 'LOW' | 'MODERATE' | 'HEALTHY'

export interface FlightSchedule {
  id: number
  routeId: number
  flightNumber: string
  departureUtc: string
  arrivalUtc: string
  durationMinutes: number
  seatsAvailable: number
  inventoryStatus: InventoryStatus
}

export function useApi() {
  const auth = useAuthStore()
  const config = useRuntimeConfig()
  const base = String(config.public.apiBase).replace(/\/$/, '')

  async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
    const token = await auth.token()
    const response = await fetch(`${base}${path}`, {
      ...options,
      headers: {
        'Content-Type': 'application/json',
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(options.headers || {})
      }
    })
    if (response.status === 401) throw new Error('Authentication required')
    if (response.status === 403) throw new Error('Forbidden: your role does not permit this action')
    if (!response.ok) {
      const body = await response.text()
      throw new Error(body || `Request failed (${response.status})`)
    }
    return response.json()
  }
  async function fetchRouteSchedules(routeId: number): Promise<FlightSchedule[]> {
    return request<FlightSchedule[]>(`/routes/${routeId}/schedules`)
  }

  return { request, fetchRouteSchedules }
}
