<script setup lang="ts">
definePageMeta({ middleware: 'auth' })
import { useCommercialStore } from '~/stores/commercial'
interface RouteRow { id: number; origin: string; destination: string; active: boolean }
interface BenchmarkRow { period: string; airlineCode: string; frequency: number; seats: number; seatShare: number }
interface PagedRoutes { content: RouteRow[] }
interface CapacityResponse { rows: BenchmarkRow[]; label: string }

const auth = useAuthStore()
const api = useApi()
const commercial = useCommercialStore()
const routes = ref<RouteRow[]>([])
const routeId = computed({
    get: () => commercial.selectedRouteId,
    set: (value: number | undefined) => commercial.setRouteId(value)
})
const from = computed({
    get: () => commercial.dateRange.from,
    set: (value: string) => commercial.setDateRange(value, commercial.dateRange.to)
})
const to = computed({
    get: () => commercial.dateRange.to,
    set: (value: string) => commercial.setDateRange(commercial.dateRange.from, value)
})
const rows = ref<BenchmarkRow[]>([])
const loading = ref(false)
const saving = ref(false)
const error = ref('')
const label = ref('CONFIGURED_BENCHMARK')
const capacity = reactive({ airlineCode: 'UA', period: '2026-01-01', frequency: 1, seatsAvailable: 180 })
const baseline = reactive({ effectivePeriod: '2026-01-01', ownedSeatsPerPeriod: 180, ownedFrequencyPerPeriod: 2 })

async function loadRoutes() {
    loading.value = true
    try { routes.value = await commercial.loadRoutes(); if (!routeId.value && routes.value.length) routeId.value = routes.value[0]?.id; await loadCapacity() }
    catch (e: any) { error.value = e.message } finally { loading.value = false }
}
async function loadCapacity() {
    if (!routeId.value) return
    loading.value = true; error.value = ''
    try { const r = await api.request<CapacityResponse>(`/routes/${routeId.value}/competitors/capacity?from=${from.value}&to=${to.value}`); rows.value = r.rows || []; label.value = r.label || label.value }
    catch (e: any) { error.value = e.message } finally { loading.value = false }
}
async function saveCapacity() {
    saving.value = true; error.value = ''
    try { await api.request<any>(`/routes/${routeId.value}/competitors/capacity`, { method: 'POST', body: JSON.stringify(capacity) }); await loadCapacity() }
    catch (e: any) { error.value = e.message } finally { saving.value = false }
}
async function saveBaseline() {
    saving.value = true; error.value = ''
    try { await api.request<any>(`/routes/${routeId.value}/benchmark-baseline`, { method: 'POST', body: JSON.stringify(baseline) }); await loadCapacity() }
    catch (e: any) { error.value = e.message } finally { saving.value = false }
}
const chartData = computed(() => ({
    labels: [...new Set(rows.value.map((r: BenchmarkRow) => r.period))],
    datasets: [...new Set(rows.value.map((r: BenchmarkRow) => r.airlineCode))].map((code, i) => ({ label: String(code), data: [...new Set(rows.value.map((r: BenchmarkRow) => r.period))].map(p => rows.value.filter((r: BenchmarkRow) => r.period === p && r.airlineCode === code).reduce((s: number, r: BenchmarkRow) => s + r.seats, 0)), backgroundColor: ['#2f6fed', '#7c4dff', '#19a974', '#f59e0b'][i % 4] }))
}))
onMounted(loadRoutes)
</script>

<template>
    <div class="page">
        <div class="simulation-banner"><i class="pi pi-info-circle" />
            <div><b>CONFIGURED_BENCHMARK — configured benchmark data</b><span>No third-party or real-world competitor
                    feed is used.</span></div>
        </div>
        <div class="filterbar">
            <div class="field"><label>Route</label><Select v-model="routeId" :options="routes" optionLabel="origin"
                    optionValue="id" @change="loadCapacity"><template #value="{ value }"><span
                            v-if="value">{{ routes.find((r: RouteRow) => r.id === value)?.origin }} —
                            {{ routes.find((r: RouteRow) => r.id === value)?.destination }}</span></template><template
                        #option="{ option }">{{ option.origin }} — {{ option.destination }}</template></Select></div>
            <div class="field"><label>From</label>
                <InputText v-model="from" type="date" />
            </div>
            <div class="field"><label>To</label>
                <InputText v-model="to" type="date" />
            </div>
            <Button label="Apply" icon="pi pi-search" @click="loadCapacity" />
        </div>
        <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
        <section class="grid-2">
            <Card><template #title>Capacity comparison</template><template #subtitle>Seats available by
                    airline</template><template #content>
                    <div v-if="!rows.length" class="empty"><i class="pi pi-compass" /><b>No benchmark records</b></div>
                    <div v-else class="chart">
                        <Chart type="bar" :data="chartData"
                            :options="{ responsive: true, maintainAspectRatio: false, plugins: { legend: { position: 'bottom' } }, scales: { x: { stacked: true }, y: { stacked: true, beginAtZero: true } } }" />
                    </div>
                </template></Card>
            <Card><template #title>Benchmark data</template><template #subtitle>Configured benchmark
                    records</template><template #content>
                    <DataTable :value="rows" paginator :rows="8" size="small" class="dense">
                        <Column field="period" header="Period" />
                        <Column field="airlineCode" header="Airline" />
                        <Column field="frequency" header="Frequency" />
                        <Column field="seats" header="Seats" />
                        <Column field="seatShare" header="Seat share"><template
                                #body="{ data }">{{ Number(data.seatShare).toFixed(1) }}%</template></Column>
                    </DataTable>
                </template></Card>
        </section>
        <section v-if="auth.isRevenueManager" class="grid-2 write-grid">
            <Card><template #title>Replace competitor record</template><template #content>
                    <div class="form-grid">
                        <div class="field"><label>Airline code</label><Select v-model="capacity.airlineCode"
                                :options="['UA', 'DL', 'AA']" /></div>
                        <div class="field"><label>Period</label>
                            <InputText v-model="capacity.period" type="date" />
                        </div>
                        <div class="field"><label>Frequency</label>
                            <InputNumber v-model="capacity.frequency" :min="0" />
                        </div>
                        <div class="field"><label>Seats</label>
                            <InputNumber v-model="capacity.seatsAvailable" :min="0" />
                        </div>
                    </div><Button label="Replace capacity" icon="pi pi-save" :loading="saving" @click="saveCapacity" />
                </template></Card>
            <Card><template #title>Replace owned baseline</template><template #content>
                    <div class="form-grid">
                        <div class="field"><label>Effective period</label>
                            <InputText v-model="baseline.effectivePeriod" type="date" />
                        </div>
                        <div class="field"><label>Owned seats</label>
                            <InputNumber v-model="baseline.ownedSeatsPerPeriod" :min="0" />
                        </div>
                        <div class="field"><label>Owned frequency</label>
                            <InputNumber v-model="baseline.ownedFrequencyPerPeriod" :min="0" />
                        </div>
                    </div><Button label="Replace baseline" icon="pi pi-save" :loading="saving" @click="saveBaseline" />
                </template></Card>
        </section>
    </div>
</template>
