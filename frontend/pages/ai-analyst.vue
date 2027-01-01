<script setup lang="ts">
definePageMeta({ middleware: 'auth' })

import { useCommercialStore } from '~/stores/commercial'

interface RouteRow {
  id: number
  origin: string
  destination: string
  active: boolean
}

interface PagedRoutes {
  content: RouteRow[]
}

interface AnalyzeResponse {
  answer?: string
  groundedMetrics?: unknown
  modelUsed?: string
  fallbackUsed?: boolean
  executiveBriefing?: string
  briefing?: string
  response?: string
  analysis?: string
  model?: string
  provider?: string
  fallback?: boolean
  deterministicFallback?: boolean
  metrics?: unknown
  data?: {
    answer?: string
    groundedMetrics?: unknown
    modelUsed?: string
    fallbackUsed?: boolean
    executiveBriefing?: string
    briefing?: string
    response?: string
    analysis?: string
    model?: string
    provider?: string
    fallback?: boolean
    deterministicFallback?: boolean
    metrics?: unknown
  }
}

interface MetricRow {
  key: string
  value: string
}

interface CarrierRow {
  carrier: string
  seats: number
}

const api = useApi()
const commercial = useCommercialStore()
const routes = ref<RouteRow[]>([])
const loadingRoutes = ref(false)
const analyzing = ref(false)
const error = ref('')
const prompt = ref('')
const response = ref<AnalyzeResponse | null>(null)
const activePanel = ref<string | string[]>([])

const quickPrompts = [
  'Why has revenue changed on this route?',
  'What are the primary drivers behind our current load factor?',
  'Should we adjust fare buckets based on upcoming flight seat inventory?',
  'How does our capacity compare against competitors on this corridor?'
]

const routeId = computed({
  get: () => commercial.selectedRouteId,
  set: (value: number | undefined) => commercial.setRouteId(value)
})

const selectedRoute = computed(() =>
  routes.value.find((route: RouteRow) => route.id === routeId.value)
)

const briefing = computed(() => {
  const data = response.value
  if (!data) return ''
  return data.answer || data.executiveBriefing || data.briefing || data.response || data.analysis ||
    data.data?.answer || data.data?.executiveBriefing || data.data?.briefing ||
    data.data?.response || data.data?.analysis || ''
})

const groundedMetrics = computed(() => {
  const data = response.value
  if (!data) return null
  return data.groundedMetrics ?? data.metrics ?? data.data?.groundedMetrics ?? data.data?.metrics ?? null
})

const modelTag = computed(() => {
  const data = response.value
  if (!data) return ''
  const fallback = data.fallbackUsed === true || data.fallback === true || data.deterministicFallback === true ||
    data.data?.fallbackUsed === true || data.data?.fallback === true || data.data?.deterministicFallback === true
  if (fallback) return 'Deterministic Fallback'
  const model = data.modelUsed || data.model || data.provider ||
    data.data?.modelUsed || data.data?.model || data.data?.provider
  if (model === 'gemini-2.5-flash') return 'Gemini 2.5 Flash'
  return model || 'Gemini 2.5 Flash'
})

const metricsRows = computed<MetricRow[]>(() => {
  const metrics = groundedMetrics.value
  if (!metrics || typeof metrics !== 'object') return []
  return Object.entries(metrics as Record<string, unknown>).map(([key, value]) => ({
    key,
    value: typeof value === 'object' ? JSON.stringify(value, null, 2) : String(value ?? '')
  }))
})

const metricsJson = computed(() =>
  groundedMetrics.value ? JSON.stringify(groundedMetrics.value, null, 2) : ''
)

const carrierRows = computed<CarrierRow[]>(() => {
  const metrics = groundedMetrics.value
  if (!metrics || typeof metrics !== 'object') return []
  const competitorCapacity = (metrics as Record<string, unknown>).competitorCapacity
  if (!competitorCapacity || typeof competitorCapacity !== 'object') return []
  const byCarrier = (competitorCapacity as Record<string, unknown>).byCarrier
  if (!byCarrier || typeof byCarrier !== 'object') return []
  return Object.entries(byCarrier as Record<string, unknown>).map(([carrier, seats]) => ({
    carrier,
    seats: typeof seats === 'number' ? seats : Number(seats) || 0
  }))
})

async function loadRoutes() {
  loadingRoutes.value = true
  error.value = ''
  try {
    routes.value = await commercial.loadRoutes()
    if (!routeId.value && routes.value.length) {
      commercial.setRouteId(routes.value[0]?.id)
    }
  } catch (e: unknown) {
    error.value = e instanceof Error ? e.message : 'Unable to load routes'
  } finally {
    loadingRoutes.value = false
  }
}

function useQuickPrompt(value: string) {
  prompt.value = value
}

async function analyze() {
  if (!routeId.value || !prompt.value.trim()) {
    error.value = !routeId.value ? 'Select a route before analyzing.' : 'Enter a prompt before analyzing.'
    return
  }

  function exportPdfBriefing(): void {
    window.print()
  }

  analyzing.value = true
  error.value = ''
  response.value = null
  try {
    response.value = await api.request<AnalyzeResponse>('/ai/analyze', {
      method: 'POST',
      body: JSON.stringify({
        routeId: routeId.value,
        from: commercial.dateRange.from,
        to: commercial.dateRange.to,
        prompt: prompt.value.trim()
      })
    })
  } catch (e: unknown) {
    error.value = e instanceof Error ? e.message : 'Unable to analyze this route'
  } finally {
    analyzing.value = false
  }
}

onMounted(loadRoutes)
</script>

<template>
  <div class="page ai-page">
    <div class="filterbar analyst-filterbar">
      <div class="field route-field">
        <label>Route</label>
        <Select v-model="routeId" :options="routes" optionLabel="origin" optionValue="id" :loading="loadingRoutes">
          <template #value="{ value }">
            <span v-if="value">{{ routes.find((r: RouteRow) => r.id === value)?.origin }} — {{ routes.find((r: RouteRow) => r.id === value)?.destination }}</span>
          </template>
          <template #option="{ option }">{{ option.origin }} — {{ option.destination }}</template>
        </Select>
      </div>
      <div class="field"><label>From</label><InputText v-model="commercial.dateRange.from" type="date" /></div>
      <div class="field"><label>To</label><InputText v-model="commercial.dateRange.to" type="date" /></div>
      <div class="context-summary">
        <i class="pi pi-sparkles" />
        <span>{{ selectedRoute ? `${selectedRoute.origin} → ${selectedRoute.destination}` : 'Select a route' }}</span>
        <small>{{ commercial.dateRange.from }} to {{ commercial.dateRange.to }}</small>
      </div>
    </div>

    <Message v-if="error" severity="error" :closable="false">{{ error }}</Message>

    <section class="analyst-grid">
      <Card class="prompt-card">
        <template #title>Ask the commercial analyst</template>
        <template #subtitle>Grounded in the selected route and date range</template>
        <template #content>
          <div class="quick-prompts">
            <Button v-for="quickPrompt in quickPrompts" :key="quickPrompt" :label="quickPrompt" text rounded size="small" @click="useQuickPrompt(quickPrompt)" />
          </div>
          <div class="field prompt-field">
            <label for="analyst-prompt">Your prompt</label>
            <Textarea id="analyst-prompt" v-model="prompt" rows="6" autoResize placeholder="Ask about performance, risks, anomalies, yield, load factor..." />
          </div>
          <Button label="Analyze with Gemini" icon="pi pi-sparkles" :loading="analyzing" :disabled="!routeId || !prompt.trim()" @click="analyze" />
          <div v-if="analyzing" class="spinner-row"><ProgressSpinner style="width:32px;height:32px" /><span>Analyzing grounded commercial metrics...</span></div>
        </template>
      </Card>

      <Card class="briefing-card">
        <template #title>
          <div class="briefing-title">
            <span>Executive briefing</span>
            <Button label="Export PDF Briefing" icon="pi pi-file-pdf" severity="secondary" outlined
              :disabled="!response" @click="exportPdfBriefing" />
          </div>
        </template>
        <template #subtitle>
          <Tag v-if="response" :value="modelTag" :severity="modelTag === 'Deterministic Fallback' ? 'warn' : 'info'" />
          <span v-else>AI response will appear here</span>
        </template>
        <template #content>
          <div v-if="briefing" class="briefing">{{ briefing }}</div>
          <div v-else-if="!analyzing" class="empty analyst-empty">
            <i class="pi pi-sparkles" />
            <b>Ready for a commercial question</b>
            <span>Choose a quick prompt or enter your own analysis request.</span>
          </div>
        </template>
      </Card>
    </section>

    <Panel v-if="response && groundedMetrics !== null" toggleable collapsed class="metrics-panel">
      <template #header>
        <span><i class="pi pi-table" /> Grounded Metrics</span>
      </template>
      <Accordion v-model="activePanel" multiple>
          <AccordionPanel value="json">
            <AccordionHeader>Grounded Metrics JSON</AccordionHeader>
            <AccordionContent>
              <pre class="metrics-json">{{ metricsJson }}</pre>
            </AccordionContent>
          </AccordionPanel>
          <AccordionPanel value="table">
            <AccordionHeader>Grounded Metrics table</AccordionHeader>
            <AccordionContent>
              <DataTable :value="metricsRows" size="small" paginator :rows="10" class="dense">
                <Column field="key" header="Metric" />
                <Column field="value" header="Value">
                  <template #body="{ data }"><pre class="metric-value">{{ data.value }}</pre></template>
                </Column>
              </DataTable>
            </AccordionContent>
          </AccordionPanel>
      </Accordion>
    </Panel>

    <section class="print-report">
      <header class="print-report-header">
        <span class="eyebrow">Executive Commercial Briefing</span>
        <h1>{{ selectedRoute ? `${selectedRoute.origin} → ${selectedRoute.destination}` : 'Selected route' }}</h1>
        <p>{{ commercial.dateRange.from }} to {{ commercial.dateRange.to }}</p>
      </header>

      <section class="print-kpis">
        <article v-for="row in metricsRows" :key="row.key">
          <span>{{ row.key }}</span>
          <strong>{{ row.value }}</strong>
        </article>
      </section>

      <section class="print-carriers">
        <h2>Carrier Capacity</h2>
        <table>
          <thead><tr><th>Carrier</th><th>Seats</th></tr></thead>
          <tbody>
            <tr v-for="row in carrierRows" :key="row.carrier">
              <td>{{ row.carrier }}</td><td>{{ row.seats.toLocaleString() }}</td>
            </tr>
            <tr v-if="!carrierRows.length"><td colspan="2">No carrier breakdown available.</td></tr>
          </tbody>
        </table>
      </section>

      <section class="print-narrative">
        <h2>Gemini AI Briefing</h2>
        <div>{{ briefing || 'No briefing narrative available.' }}</div>
      </section>
    </section>
  </div>
</template>

<style scoped>
.ai-page { max-width: 1280px; }
.analyst-filterbar { align-items: end; }
.route-field { min-width: 280px; }
.context-summary { display:flex; align-items:center; gap:.45rem; margin-left:auto; padding:.7rem 1rem; background:#eef4ff; color:#2f6fed; border-radius:8px; }
.context-summary span { font-weight:700; }
.context-summary small { color:#667085; }
.analyst-grid { display:grid; grid-template-columns:minmax(320px,.85fr) minmax(420px,1.15fr); gap:1rem; margin-top:1rem; }
.quick-prompts { display:flex; flex-wrap:wrap; gap:.35rem; margin-bottom:1rem; }
.quick-prompts :deep(.p-button) { border:1px solid #d8e0ec; background:#f8fafc; color:#344054; }
.prompt-field { margin-bottom:1rem; }
.spinner-row { display:flex; align-items:center; gap:.65rem; margin-top:.75rem; color:#667085; font-size:.85rem; }
.briefing { white-space:pre-wrap; line-height:1.65; font-size:.94rem; }
.briefing-title { display:flex; align-items:center; justify-content:space-between; gap:1rem; }
.print-report { display:none; }
.analyst-empty { min-height:250px; }
.metrics-panel { margin-top:1rem; }
.metrics-json { margin:0; white-space:pre-wrap; overflow-wrap:anywhere; background:#101828; color:#dfe5ef; padding:1rem; border-radius:8px; font-size:.82rem; }
.metric-value { margin:0; white-space:pre-wrap; overflow-wrap:anywhere; font-family:inherit; }
@media (max-width: 900px) {
  .analyst-grid { grid-template-columns:1fr; }
  .context-summary { width:100%; margin-left:0; flex-wrap:wrap; }
}

@media print {
  .analyst-filterbar,
  .analyst-grid,
  .metrics-panel,
  .p-button,
  .quick-prompts,
  .prompt-card,
  .briefing-card {
    display:none !important;
  }
  .print-report { display:block !important; color:#172033; }
  .print-report-header { border-bottom:2px solid #172033; padding-bottom:.75rem; margin-bottom:1rem; }
  .print-report-header h1 { margin:.35rem 0; font-size:24px; }
  .print-report-header p { margin:0; color:#667085; }
  .print-kpis { display:grid; grid-template-columns:repeat(3,1fr); gap:.5rem; margin-bottom:1rem; }
  .print-kpis article { border:1px solid #d0d5dd; padding:.55rem; break-inside:avoid; }
  .print-kpis span,.print-kpis strong { display:block; }
  .print-kpis span { color:#667085; font-size:10px; text-transform:uppercase; }
  .print-kpis strong { margin-top:.25rem; font-size:12px; overflow-wrap:anywhere; }
  .print-carriers,.print-narrative { margin-top:1rem; break-inside:avoid; }
  .print-carriers h2,.print-narrative h2 { font-size:16px; margin-bottom:.5rem; }
  .print-carriers table { width:100%; border-collapse:collapse; font-size:12px; }
  .print-carriers th,.print-carriers td { border:1px solid #d0d5dd; padding:.35rem .5rem; text-align:left; }
  .print-narrative div { white-space:pre-wrap; line-height:1.55; font-size:12px; }
}
</style>
