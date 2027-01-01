export interface CommercialRoute {
  id: number;
  origin: string;
  destination: string;
  active: boolean;
}

interface PagedRoutes {
  content: CommercialRoute[];
}

export const useCommercialStore = defineStore("commercial", () => {
  const api = useApi();
  const routeId = ref<number>();
  const routes = ref<CommercialRoute[]>([]);
  const routesLoaded = ref(false);
  const wakingUpBackend = ref(false);
  let routeLoadPromise: Promise<CommercialRoute[]> | null = null;
  const dateRange = reactive({
    from: "2026-01-01",
    to: "2026-01-31",
  });

  const selectedRouteId = computed(() => routeId.value);

  function setRouteId(value: number | undefined) {
    routeId.value = value;
  }

  function setDateRange(from: string, to: string) {
    dateRange.from = from;
    dateRange.to = to;
  }

  async function loadRoutes(force = false): Promise<CommercialRoute[]> {
    if (!force && routesLoaded.value) return routes.value;
    if (!force && routeLoadPromise) return routeLoadPromise;

    const wakeTimer = setTimeout(() => {
      wakingUpBackend.value = true;
    }, 2500);

    const loadPromise = (async () => {
      const maxAttempts = 5;
      for (let attempt = 1; attempt <= maxAttempts; attempt++) {
        try {
          const page = await api.request<PagedRoutes>("/routes");
          routes.value = page.content || [];
          routesLoaded.value = true;
          return routes.value;
        } catch (err) {
          if (attempt === maxAttempts) throw err;
          wakingUpBackend.value = true;
          await new Promise((resolve) => setTimeout(resolve, 3500));
        }
      }
      return routes.value;
    })().finally(() => {
      clearTimeout(wakeTimer);
      wakingUpBackend.value = false;
      if (routeLoadPromise === loadPromise) routeLoadPromise = null;
    });

    routeLoadPromise = loadPromise;
    return loadPromise;
  }

  return {
    routeId,
    routes,
    routesLoaded,
    wakingUpBackend,
    selectedRouteId,
    dateRange,
    setRouteId,
    setDateRange,
    loadRoutes,
  };
});
