<script setup lang="ts">
definePageMeta({ middleware: 'auth' })

interface RouteRow { id: number; origin: string; destination: string; active: boolean }
interface LoadFactorRow { periodStart: string; seats: number; passengers: number; loadFactor: number | null }
interface LoadFactorResponse {
  summary: { seats: number; passengers: number; loadFactor: number | null; revenue: number; yieldAmount: number | null }
  rows: LoadFactorRow[]
}
interface PagedRoutes { content: RouteRow[] }

const api = useApi()
const loading = ref(true)
const error = ref('')
const routes = ref<RouteRow[]>([])
const routeId = ref<number>()
const from = ref('2026-01-01')
const to = ref('2026-01-31')
const data = ref<LoadFactorResponse>({ summary: { seats: 0, passengers: 0, loadFactor: null, revenue: 0, yieldAmount: null }, rows: [] })

async function loadRoutes() {
  loading.value = true
  error.value = ''
  try {
    const page = await api.request<PagedRoutes>('/routes')
    routes.value = page.content || []
    if (routes.value.length) {
      routeId.value = routeId.value || routes.value[0]?.id
      await loadAnalytics()
    }
  } catch (e: any) { error.value = e.message }
  finally { loading.value = false }
}
async function loadAnalytics() {
  if (!routeId.value) return
  loading.value = true
  error.value = ''
  try {
    data.value = await api.request<LoadFactorResponse>(`/routes/${routeId.value}/load-factor?from=${from.value}&to=${to.value}`)
  } catch (e: any) { error.value = e.message }
  finally { loading.value = false }
}
const chartData = computed(() => ({
  labels: data.value.rows.map((r: LoadFactorRow) => r.periodStart),
  datasets: [{
    label: 'Load factor (%)',
    data: data.value.rows.map((r: LoadFactorRow) => r.loadFactor),
    borderColor: '#2f6fed',
    backgroundColor: 'rgba(47,111,237,.12)',
    fill: true, tension: .35
  }]
}))
const chartOptions = { responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } }, scales: { y: { beginAtZero: true, max: 100, ticks: { callback: (v: number) => `${v}%` } } } }
onMounted(loadRoutes)
</script>

<template>
  <div class="page">
    <div class="filterbar">
      <div class="field"><label>Route</label><Select v-model="routeId" :options="routes" optionLabel="origin" optionValue="id" :loading="loading" @change="loadAnalytics">
        <template #value="{ value }"><span v-if="value">{{ routes.find((r: RouteRow) => r.id === value)?.origin }} — {{ routes.find((r: RouteRow) => r.id === value)?.destination }}</span></template>
        <template #option="{ option }">{{ option.origin }} — {{ option.destination }}</template>
      </Select></div>
      <div class="field"><label>From</label><InputText v-model="from" type="date" /></div>
      <div class="field"><label>To</label><InputText v-model="to" type="date" /></div>
      <Button label="Apply" icon="pi pi-search" :loading="loading" @click="loadAnalytics" />
    </div>
    <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
    <div v-if="loading" class="loading"><ProgressSpinner /></div>
    <template v-else>
      <section class="kpis">
        <article><span>Seats available</span><strong>{{ data.summary.seats?.toLocaleString() }}</strong><small><i class="pi pi-users" /> Selected period</small></article>
        <article><span>Passengers booked</span><strong>{{ data.summary.passengers?.toLocaleString() }}</strong><small><i class="pi pi-ticket" /> Confirmed bookings</small></article>
        <article><span>Load factor</span><strong>{{ data.summary.loadFactor == null ? '—' : `${data.summary.loadFactor}%` }}</strong><small><i class="pi pi-chart-line" /> Aggregate</small></article>
        <article><span>Revenue</span><strong>${{ Number(data.summary.revenue || 0).toLocaleString() }}</strong><small><i class="pi pi-dollar" /> Period total</small></article>
      </section>
      <section class="grid-2">
        <Card><template #title>Load factor trend</template><template #subtitle>Daily passenger / seat utilization</template><template #content>
          <div v-if="!data.rows.length" class="empty"><i class="pi pi-chart-line" /><b>No metrics for this range</b></div>
          <div v-else class="chart"><Chart type="line" :data="chartData" :options="chartOptions" /></div>
        </template></Card>
        <Card><template #title>Period detail</template><template #subtitle>Source: SEED_DATA</template><template #content>
          <DataTable :value="data.rows" paginator :rows="8" size="small" class="dense">
            <Column field="periodStart" header="Date" sortable />
            <Column field="seats" header="Seats" sortable><template #body="{ data }">{{ data.seats.toLocaleString() }}</template></Column>
            <Column field="passengers" header="Booked" sortable />
            <Column field="loadFactor" header="Load"><template #body="{ data }">{{ data.loadFactor == null ? '—' : `${data.loadFactor}%` }}</template></Column>
          </DataTable>
        </template></Card>
      </section>
    </template>
  </div>
</template>
