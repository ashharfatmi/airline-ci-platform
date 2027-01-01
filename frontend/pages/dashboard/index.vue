<script setup lang="ts">
definePageMeta({ middleware: 'auth' })

import { useAuthStore } from '~/stores/auth'
import { useCommercialStore } from '~/stores/commercial'
import { downloadCsv } from '~/utils/exportCsv'

interface RouteRow { id: number; origin: string; destination: string; active: boolean }
interface LoadFactorRow { periodStart: string; seats: number; passengers: number; loadFactor: number | null }
interface LoadFactorResponse {
    summary: { seats: number; passengers: number; loadFactor: number | null; revenue: number; yieldAmount: number | null }
    rows: LoadFactorRow[]
}
interface PagedRoutes { content: RouteRow[] }
interface LatestFare {
    observation?: { averageFare?: number | null }
}
interface FlightSchedule {
    id: number
    routeId: number
    flightNumber: string
    departureUtc: string
    arrivalUtc: string
    durationMinutes: number
    seatsAvailable: number
    inventoryStatus: 'LOW' | 'MODERATE' | 'HEALTHY'
    scarcityTier?: 'NORMAL' | 'LOW' | 'CRITICAL'
}
interface CommercialScheduleUpdate {
    routeId?: number
    flightScheduleId?: number
    flightNumber?: string
    seatsAvailable?: number
    scarcityTier?: 'NORMAL' | 'LOW' | 'CRITICAL'
    status?: string
}
interface CommercialUpdatePayload {
    schedules?: CommercialScheduleUpdate[]
}

const auth = useAuthStore()
const api = useApi()
const commercial = useCommercialStore()
const loading = ref(true)
const error = ref('')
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
const data = ref<LoadFactorResponse>({ summary: { seats: 0, passengers: 0, loadFactor: null, revenue: 0, yieldAmount: null }, rows: [] })
const schedules = ref<FlightSchedule[]>([])
const scheduleLoading = ref(false)
const toast = useToast()
let streamController: AbortController | null = null

async function loadRoutes() {
    loading.value = true
    error.value = ''
    try {
        routes.value = await commercial.loadRoutes()
        if (routes.value.length) {
            routeId.value = routeId.value || routes.value[0]?.id
            await loadSelectedRoute()
        }
    } catch (e: unknown) { error.value = e instanceof Error ? e.message : 'Unable to load routes' }
    finally { loading.value = false }
}
async function loadAnalytics() {
    if (!routeId.value) return
    loading.value = true
    error.value = ''
    try {
        data.value = await api.request<LoadFactorResponse>(`/routes/${routeId.value}/load-factor?from=${from.value}&to=${to.value}`)
    } catch (e: unknown) { error.value = e instanceof Error ? e.message : 'Unable to load analytics' }
    finally { loading.value = false }
}
async function loadSchedules() {
    if (!routeId.value) {
        schedules.value = []
        return
    }
    scheduleLoading.value = true
    try {
        schedules.value = await api.fetchRouteSchedules(routeId.value)
    } catch (e: unknown) {
        schedules.value = []
        error.value = e instanceof Error ? e.message : 'Unable to load flight schedules'
    } finally {
        scheduleLoading.value = false
    }
}
async function loadSelectedRoute() {
    await Promise.all([loadAnalytics(), loadSchedules()])
}
async function restockInventory(): Promise<void> {
    if (!routeId.value) return
    try {
        await api.request<FlightSchedule[]>(`/routes/${routeId.value}/schedules/reset`, { method: 'POST' })
        await loadSchedules()
        toast.add({ severity: 'success', summary: 'Inventory Restocked', detail: 'Upcoming flights restored to 45-65 seats', life: 4000 })
    } catch (e: unknown) {
        toast.add({ severity: 'error', summary: 'Restock Failed', detail: e instanceof Error ? e.message : 'Unable to restock inventory', life: 5000 })
    }
}
const totalUpcomingDepartures = computed(() => schedules.value.length)
const totalOpenSeats = computed(() =>
    schedules.value.reduce(
        (total: number, schedule: FlightSchedule) => total + schedule.seatsAvailable,
        0,
    ),
)
const selectedRoute = computed(() =>
    routes.value.find((route: RouteRow) => route.id === routeId.value)
)

function formatUtc(value: string): string {
    const date = new Date(value)
    if (Number.isNaN(date.getTime())) return '—'
    return `${date.toISOString().slice(0, 16).replace('T', ' ')} UTC`
}

function formatBlockDuration(minutes: number): string {
    const hours = Math.floor(minutes / 60)
    const remainingMinutes = minutes % 60
    return `${hours}h ${remainingMinutes.toString().padStart(2, '0')}m`
}

async function exportFlightCsv(): Promise<void> {
    if (!routeId.value || !selectedRoute.value || !schedules.value.length) return

    const latest = await api.request<LatestFare>(`/routes/${routeId.value}/fare-yield/latest?cabin=ECONOMY`)
    const dynamicFare = latest.observation?.averageFare ?? ''
    const totalSeats = 180
    const rows = schedules.value.map((schedule: FlightSchedule) => {
        const loadFactor = totalSeats > 0
            ? ((totalSeats - schedule.seatsAvailable) / totalSeats * 100).toFixed(2)
            : ''
        return [
            schedule.flightNumber,
            formatUtc(schedule.departureUtc),
            totalSeats,
            schedule.seatsAvailable,
            loadFactor,
            dynamicFare
        ]
    })
    const origin = selectedRoute.value.origin
    const destination = selectedRoute.value.destination
    downloadCsv(
        `${origin}-${destination}-${from.value}-to-${to.value}.csv`,
        ['Flight Number', 'Departure UTC', 'Total Seats', 'Available Seats', 'Load Factor %', 'Dynamic Fare'],
        rows,
    )
}

function inventorySeverity(status: FlightSchedule['inventoryStatus']): 'danger' | 'warn' | 'success' {
    if (status === 'LOW') return 'danger'
    if (status === 'MODERATE') return 'warn'
    return 'success'
}

function inventoryStatus(seatsAvailable: number): FlightSchedule['inventoryStatus'] {
    if (seatsAvailable < 25) return 'LOW'
    if (seatsAvailable <= 45) return 'MODERATE'
    return 'HEALTHY'
}

function applyCommercialUpdate(payload: CommercialUpdatePayload): void {
    if (!Array.isArray(payload.schedules)) return

    for (const update of payload.schedules) {
        if (typeof update.routeId === 'number' && update.routeId !== routeId.value) continue
        if (typeof update.flightScheduleId !== 'number' || typeof update.seatsAvailable !== 'number') continue
        if (update.flightScheduleId == null || update.seatsAvailable == null) continue

        const schedule = schedules.value.find((row: FlightSchedule) => row.id === update.flightScheduleId)
        if (!schedule) continue

        schedule.seatsAvailable = update.seatsAvailable
        schedule.inventoryStatus = inventoryStatus(update.seatsAvailable)
        if (update.scarcityTier) schedule.scarcityTier = update.scarcityTier
    }
}

function parseSseBlock(block: string): void {
    const lines = block.split(/\r?\n/)
    let eventName = ''
    const dataLines: string[] = []

    for (const line of lines) {
        if (line.startsWith('event:')) eventName = line.slice(6).trim()
        if (line.startsWith('data:')) dataLines.push(line.slice(5).trimStart())
    }
    if (eventName !== 'commercial-update' || dataLines.length === 0) return

    try {
        const payload = JSON.parse(dataLines.join('\n')) as unknown
        if (typeof payload !== 'object' || payload === null) return
        applyCommercialUpdate(payload as CommercialUpdatePayload)
        void loadAnalytics()
    } catch {
        // Ignore malformed SSE payloads.
    }
}

async function openCommercialStream(): Promise<void> {
    const token = await auth.token()
    if (!token) return

    streamController = new AbortController()
    const base = String(useRuntimeConfig().public.apiBase).replace(/\/$/, '')

    try {
        const response = await fetch(`${base}/commercial/stream`, {
            headers: { Authorization: `Bearer ${token}`, Accept: 'text/event-stream' },
            signal: streamController.signal
        })
        if (!response.ok || !response.body) return

        const reader = response.body.getReader()
        const decoder = new TextDecoder()
        let buffer = ''

        while (true) {
            const { value, done } = await reader.read()
            if (done) break
            buffer += decoder.decode(value, { stream: true })

            const blocks = buffer.split(/\r?\n\r?\n/)
            buffer = blocks.pop() || ''
            for (const block of blocks) parseSseBlock(block)
        }
    } catch {
        // Abort or transient stream errors are handled by cleanup/reconnect-free behavior.
    }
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
onMounted(async () => {
    await loadRoutes()
    setTimeout(() => void openCommercialStream(), 5000)
})
onBeforeUnmount(() => streamController?.abort())
</script>

<template>
    <div class="page">
        <Toast />
        <div class="filterbar">
            <div class="field"><label>Route</label><Select v-model="routeId" :options="routes" optionLabel="origin"
                    optionValue="id" :loading="loading" @change="loadSelectedRoute">
                    <template #value="{ value }"><span
                            v-if="value">{{ routes.find((r: RouteRow) => r.id === value)?.origin }} —
                            {{ routes.find((r: RouteRow) => r.id === value)?.destination }}</span></template>
                    <template #option="{ option }">{{ option.origin }} — {{ option.destination }}</template>
                </Select></div>
            <div class="field"><label>From</label>
                <InputText v-model="from" type="date" />
            </div>
            <div class="field"><label>To</label>
                <InputText v-model="to" type="date" />
            </div>
            <Button label="Apply" icon="pi pi-search" :loading="loading" @click="loadAnalytics" />
        </div>
        <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>
        <div v-if="loading" class="loading">
            <ProgressSpinner />
        </div>
        <template v-else>
            <section class="kpis">
                <article><span>Seats
                        available</span><strong>{{ data.summary.seats?.toLocaleString() }}</strong><small><i
                            class="pi pi-users" /> Selected period</small></article>
                <article><span>Passengers
                        booked</span><strong>{{ data.summary.passengers?.toLocaleString() }}</strong><small><i
                            class="pi pi-ticket" /> Confirmed bookings</small></article>
                <article><span>Load
                        factor</span><strong>{{ data.summary.loadFactor == null ? '—' : `${data.summary.loadFactor}%` }}</strong><small><i
                            class="pi pi-chart-line" /> Aggregate</small></article>
                <article>
                    <span>Revenue</span><strong>${{ Number(data.summary.revenue || 0).toLocaleString() }}</strong><small><i
                            class="pi pi-dollar" /> Period total</small></article>
            </section>
            <section class="schedule-section">
                <Card>
                    <template #title>Upcoming Flight Schedules &amp; Seat Inventory</template>
                    <template #subtitle>Selected route schedule and remaining seat inventory</template>
                    <template #content>
                        <div v-if="auth.isRevenueManager" class="schedule-actions"
                            style="display:flex;justify-content:flex-end;margin-bottom:.75rem">
                            <Button label="Restock Inventory" icon="pi pi-refresh" severity="secondary"
                                :loading="scheduleLoading" @click="restockInventory" />
                        </div>
                        <div class="schedule-actions"
                            style="display:flex;justify-content:flex-end;margin-bottom:.75rem">
                            <Button label="Export CSV" icon="pi pi-download" severity="secondary" outlined
                                :disabled="!schedules.length || !selectedRoute" @click="exportFlightCsv" />
                        </div>
                        <div class="schedule-kpis">
                            <article>
                                <span>Total Upcoming Departures</span>
                                <strong>{{ totalUpcomingDepartures.toLocaleString() }}</strong>
                                <small><i class="pi pi-calendar" /> Selected route</small>
                            </article>
                            <article>
                                <span>Total Open Seats</span>
                                <strong>{{ totalOpenSeats.toLocaleString() }}</strong>
                                <small><i class="pi pi-ticket" /> Remaining inventory</small>
                            </article>
                        </div>
                        <div v-if="scheduleLoading" class="schedule-loading">
                            <ProgressSpinner />
                        </div>
                        <DataTable v-else :value="schedules" paginator :rows="8" size="small" class="dense"
                            :emptyMessage="'No upcoming flight schedules for this route'">
                            <Column field="flightNumber" header="Flight" sortable />
                            <Column field="departureUtc" header="Departure (UTC)" sortable>
                                <template #body="{ data: schedule }">{{ formatUtc(schedule.departureUtc) }}</template>
                            </Column>
                            <Column field="arrivalUtc" header="Arrival (UTC)" sortable>
                                <template #body="{ data: schedule }">{{ formatUtc(schedule.arrivalUtc) }}</template>
                            </Column>
                            <Column field="durationMinutes" header="Block Duration" sortable>
                                <template
                                    #body="{ data: schedule }">{{ formatBlockDuration(schedule.durationMinutes) }}</template>
                            </Column>
                            <Column field="seatsAvailable" header="Remaining Seats" sortable>
                                <template
                                    #body="{ data: schedule }">{{ schedule.seatsAvailable.toLocaleString() }}</template>
                            </Column>
                            <Column field="inventoryStatus" header="Inventory" sortable>
                                <template #body="{ data: schedule }">
                                    <Tag :value="schedule.inventoryStatus"
                                        :severity="inventorySeverity(schedule.inventoryStatus)" />
                                </template>
                            </Column>
                            <Column field="scarcityTier" header="Scarcity" sortable>
                                <template #body="{ data: schedule }">
                                    <Tag v-if="schedule.scarcityTier && schedule.scarcityTier !== 'NORMAL'"
                                        :value="schedule.scarcityTier"
                                        :severity="schedule.scarcityTier === 'CRITICAL' ? 'danger' : 'warn'" />
                                    <span v-else>—</span>
                                </template>
                            </Column>
                        </DataTable>
                    </template>
                </Card>
            </section>
            <section class="grid-2">
                <Card><template #title>Load factor trend</template><template #subtitle>Daily passenger / seat
                        utilization</template><template #content>
                        <div v-if="!data.rows.length" class="empty"><i class="pi pi-chart-line" /><b>No metrics for this
                                range</b></div>
                        <div v-else class="chart">
                            <Chart type="line" :data="chartData" :options="chartOptions" />
                        </div>
                    </template></Card>
                <Card><template #title>Period detail</template><template #subtitle>Source: SEED_DATA</template><template
                        #content>
                        <DataTable :value="data.rows" paginator :rows="8" size="small" class="dense">
                            <Column field="periodStart" header="Date" sortable />
                            <Column field="seats" header="Seats" sortable><template
                                    #body="{ data }">{{ data.seats.toLocaleString() }}</template></Column>
                            <Column field="passengers" header="Booked" sortable />
                            <Column field="loadFactor" header="Load"><template
                                    #body="{ data }">{{ data.loadFactor == null ? '—' : `${data.loadFactor}%` }}</template>
                            </Column>
                        </DataTable>
                    </template></Card>
            </section>
        </template>
    </div>
</template>
