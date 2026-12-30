<script setup lang="ts">
definePageMeta({ middleware: 'auth' })
import { useCommercialStore } from '~/stores/commercial'
interface RouteRow { id: number; origin: string; destination: string; active: boolean }
interface FareObservation { observedAt: string; averageFare: number; yieldAmount: number; seatsRemaining: number; source: string }
interface PagedRoutes { content: RouteRow[] }
interface FarePage { content: FareObservation[] }
interface LatestFare { observation: FareObservation | null }
interface SimulationRun { status: string }
interface CommercialScheduleUpdate {
    routeId?: number
    scarcityTier?: 'NORMAL' | 'LOW' | 'CRITICAL'
}
interface CommercialUpdatePayload { schedules?: CommercialScheduleUpdate[] }

const auth = useAuthStore()
const api = useApi()
const commercial = useCommercialStore()
const routes = ref<RouteRow[]>([])
const routeId = computed({
    get: () => commercial.selectedRouteId,
    set: (value: number | undefined) => commercial.setRouteId(value)
})
const cabin = ref('ECONOMY')
const count = ref(12)
const interval = ref(15)
const baseFare = ref(250)
const latest = ref<FareObservation>()
const rows = ref<FareObservation[]>([])
const loading = ref(false)
const starting = ref(false)
const runStatus = ref('')
const error = ref('')
const scarcityTier = ref<'NORMAL' | 'LOW' | 'CRITICAL'>('NORMAL')
let streamController: AbortController | null = null

async function load() {
    loading.value = true; error.value = ''
    try {
        routes.value = await commercial.loadRoutes()
        if (!routeId.value && routes.value.length) routeId.value = routes.value[0]?.id
        await refreshData()
    } catch (e: unknown) { error.value = e instanceof Error ? e.message : 'Unable to load fare and yield data' }
    finally { loading.value = false }
}
async function refreshData() {
    if (!routeId.value) return
    loading.value = true
    try {
        const [l, h] = await Promise.all([
            api.request<LatestFare>(`/routes/${routeId.value}/fare-yield/latest?cabin=${cabin.value}`),
            api.request<FarePage>(`/routes/${routeId.value}/fare-yield?cabin=${cabin.value}`)
        ])
        latest.value = l.observation ?? undefined
        rows.value = h.content || []
    } catch (e: unknown) { error.value = e instanceof Error ? e.message : 'Unable to refresh fare and yield data' }
    finally { loading.value = false }
}
async function start() {
    starting.value = true; runStatus.value = 'PENDING'; error.value = ''
    try {
        const run = await api.request<SimulationRun>('/simulations/fare-yield', {
            method: 'POST',
            body: JSON.stringify({ routeId: routeId.value, cabin: cabin.value, intervalSeconds: interval.value, observationCount: count.value, baseFare: baseFare.value, currency: 'USD', seed: 42 })
        })
        runStatus.value = run.status
        await refreshData()
    } catch (e: unknown) { error.value = e instanceof Error ? e.message : 'Unable to start simulation'; runStatus.value = 'FAILED' }
    finally { starting.value = false }
}
const chartData = computed(() => ({
    labels: [...rows.value].reverse().map((r: FareObservation) => new Date(r.observedAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })),
    datasets: [{ label: 'Average fare', data: [...rows.value].reverse().map((r: FareObservation) => r.averageFare), borderColor: '#2f6fed', backgroundColor: 'rgba(47,111,237,.12)', fill: true, tension: .35 }]
}))
async function openCommercialStream(): Promise<void> {
    const token = await auth.token()
    if (!token) return
    streamController = new AbortController()
    const base = String(useRuntimeConfig().public.apiBase).replace(/\/$/, '')
    fetch(`${base}/commercial/stream`, {
        headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
        signal: streamController.signal
    }).then(async response => {
        if (!response.body) return
        const reader = response.body.getReader()
        const decoder = new TextDecoder()
        let buffer = ''
        while (true) {
            const { value, done } = await reader.read()
            if (done) break
            buffer += decoder.decode(value, { stream: true })
            if (buffer.includes('\n\n')) {
                const blocks = buffer.split('\n\n')
                buffer = blocks.pop() || ''
                if (blocks.some(block => block.includes('event: commercial-update') || block.includes('data:'))) {
                    for (const block of blocks) {
                        if (!block.includes('event: commercial-update')) continue
                        const dataLine = block.split(/\r?\n/).find(line => line.startsWith('data:'))
                        if (!dataLine) continue
                        try {
                            const payload = JSON.parse(dataLine.slice(5).trimStart()) as unknown
                            if (typeof payload !== 'object' || payload === null) continue
                            const update = (payload as CommercialUpdatePayload).schedules?.find(
                                (schedule: CommercialScheduleUpdate) => schedule.routeId === routeId.value,
                            )
                            if (update?.scarcityTier) scarcityTier.value = update.scarcityTier
                        } catch {
                            // Ignore malformed SSE payloads.
                        }
                    }
                    await refreshData()
                }
            }
        }
    }).catch(() => { })
}
onMounted(async () => {
    await load()
    setTimeout(() => void openCommercialStream(), 5000)
})
onBeforeUnmount(() => streamController?.abort())
</script>

<template>
    <div class="page">
        <div class="simulation-banner"><i class="pi pi-info-circle" />
            <div><b>SIMULATION — Not real market data</b><span>Observations are generated for dashboard demonstration
                    only.</span></div>
        </div>
        <div class="filterbar">
            <div class="field"><label>Route</label><Select v-model="routeId" :options="routes" optionLabel="origin"
                    optionValue="id" @change="refreshData"><template #value="{ value }"><span
                            v-if="value">{{ routes.find((r: RouteRow) => r.id === value)?.origin }} —
                            {{ routes.find((r: RouteRow) => r.id === value)?.destination }}</span></template><template
                        #option="{ option }">{{ option.origin }} — {{ option.destination }}</template></Select></div>
            <div class="field"><label>Cabin</label><Select v-model="cabin"
                    :options="['ECONOMY', 'PREMIUM_ECONOMY', 'BUSINESS', 'FIRST']" @change="refreshData" /></div>
        </div>
        <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
        <section class="grid-kpi-chart">
            <div class="kpis fare-kpis">
                <article><span>Latest average
                        fare</span><strong>{{ latest?.averageFare ? `$${Number(latest.averageFare).toFixed(2)}` : '—' }}</strong><small>SIMULATION
                        <Tag v-if="scarcityTier !== 'NORMAL'" :value="scarcityTier"
                            :severity="scarcityTier === 'CRITICAL' ? 'danger' : 'warn'" />
                    </small></article>
                <article><span>Latest
                        yield</span><strong>{{ latest?.yieldAmount ? `$${Number(latest.yieldAmount).toFixed(2)}` : '—' }}</strong><small>Fare
                        / 12 segment factor
                        <Tag v-if="scarcityTier !== 'NORMAL'" :value="scarcityTier"
                            :severity="scarcityTier === 'CRITICAL' ? 'danger' : 'warn'" />
                    </small></article>
                <article><span>Seats
                        remaining</span><strong>{{ latest?.seatsRemaining ?? '—' }}</strong><small>{{ cabin }}</small>
                </article>
            </div>
            <Card><template #title>Historical fare</template><template #subtitle>SIMULATION
                    observations</template><template #content>
                    <div class="chart">
                        <Chart v-if="rows.length" type="line" :data="chartData"
                            :options="{ responsive: true, maintainAspectRatio: false, plugins: { legend: { display: false } } }" />
                        <div v-else class="empty"><i class="pi pi-dollar" /><b>No simulated observations</b></div>
                    </div>
                </template></Card>
        </section>
        <section class="grid-2 lower">
            <Card><template #title>Observation history</template><template #content>
                    <DataTable :value="rows" paginator :rows="7" size="small" class="dense">
                        <Column field="observedAt" header="Observed UTC"><template
                                #body="{ data }">{{ new Date(data.observedAt).toLocaleString() }}</template></Column>
                        <Column field="averageFare" header="Fare"><template
                                #body="{ data }">${{ Number(data.averageFare).toFixed(2) }}</template></Column>
                        <Column field="yieldAmount" header="Yield"><template
                                #body="{ data }">${{ Number(data.yieldAmount).toFixed(2) }}</template></Column>
                        <Column field="seatsRemaining" header="Remaining" />
                        <Column field="source" header="Source" />
                    </DataTable>
                </template></Card>
            <Card v-if="auth.isRevenueManager"><template #title>Start simulation</template><template
                    #subtitle>Revenue-manager control</template><template #content>
                    <div class="form-grid">
                        <div class="field"><label>Base fare (USD)</label>
                            <InputNumber v-model="baseFare" :min="0" />
                        </div>
                        <div class="field"><label>Interval (seconds)</label>
                            <InputNumber v-model="interval" :min="1" :max="3600" />
                        </div>
                        <div class="field"><label>Observation count</label>
                            <InputNumber v-model="count" :min="1" :max="100" />
                        </div>
                    </div>
                    <Button label="Start bounded run" icon="pi pi-play" :loading="starting" @click="start" />
                    <Tag v-if="runStatus" :value="runStatus"
                        :severity="runStatus === 'COMPLETED' ? 'success' : runStatus === 'FAILED' ? 'danger' : 'warn'"
                        class="run-tag" />
                </template></Card>
            <Card v-else><template #title>Simulation controls</template><template #content>
                    <div class="empty"><i class="pi pi-lock" /><b>Revenue Manager role required</b><span>Only simulation
                            start controls are restricted.</span></div>
                </template></Card>
        </section>
    </div>
</template>
