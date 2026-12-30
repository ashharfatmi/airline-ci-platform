export const useCommercialStore = defineStore('commercial', () => {
  const routeId = ref<number>()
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

  return {
    routeId,
    selectedRouteId,
    dateRange,
    setRouteId,
    setDateRange
  }
})
