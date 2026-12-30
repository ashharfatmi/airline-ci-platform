export interface CommercialRoute {
  id: number
  origin: string
  destination: string
  active: boolean
}

interface PagedRoutes {
  content: CommercialRoute[]
}

export const useCommercialStore = defineStore('commercial', () => {
  const api = useApi()
  const routeId = ref<number>()
  const routes = ref<CommercialRoute[]>([])
  const routesLoaded = ref(false)
  let routeLoadPromise: Promise<CommercialRoute[]> | null = null
  const dateRange = reactive({
    from: '2026-01-01',
    to: '2026-01-31'
  })

  const selectedRouteId = computed(() => routeId.value)

  function setRouteId(value: number | undefined) {
    routeId.value = value
  }

  function setDateRange(from: string, to: string) {
    dateRange.from = from
    dateRange.to = to
  }

  async function loadRoutes(force = false): Promise<CommercialRoute[]> {
    if (!force && routesLoaded.value) return routes.value
    if (!force && routeLoadPromise) return routeLoadPromise

    const loadPromise = api.request<PagedRoutes>('/routes')
      .then((page) => {
        routes.value = page.content || []
        routesLoaded.value = true
        return routes.value
      })
      .finally(() => {
        if (routeLoadPromise === loadPromise) routeLoadPromise = null
      })

    routeLoadPromise = loadPromise
    return loadPromise
  }

  return {
    routeId,
    routes,
    routesLoaded,
    selectedRouteId,
    dateRange,
    setRouteId,
    setDateRange,
    loadRoutes
  }
})
