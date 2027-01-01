<script setup lang="ts">
const auth = useAuthStore()
const commercial = useCommercialStore()
const route = useRoute()
const nav = [
    { label: 'Overview', icon: 'pi pi-chart-line', to: '/dashboard' },
    { label: 'Fare / Yield', icon: 'pi pi-dollar', to: '/dashboard/fare-yield' },
    { label: 'Benchmarks', icon: 'pi pi-compass', to: '/dashboard/benchmarks' },
    { label: 'Ask AI Analyst', icon: 'pi pi-sparkles', to: '/ai-analyst' }
]

onMounted(() => auth.initialize())
</script>

<template>
    <div class="app-shell">
        <aside class="sidebar">
            <div class="brand">
                <span class="brand-mark"><i class="pi pi-send" /></span>
                <div><strong>CI Platform</strong><small>Commercial Intelligence</small></div>
            </div>
            <nav>
                <NuxtLink v-for="item in nav" :key="item.to" :to="item.to" :class="{ active: route.path === item.to }">
                    <i :class="item.icon" /><span>{{ item.label }}</span>
                </NuxtLink>
            </nav>
            <div class="sidebar-foot">
                <span class="connection"><i class="pi pi-circle-fill" /> API connected</span>
            </div>
        </aside>
        <div class="main">
            <header class="topbar">
                <div>
                    <p>Commercial Intelligence</p>
                    <h1>{{ route.path === '/dashboard/fare-yield' ? 'Fare & Yield' : route.path === '/dashboard/benchmarks' ? 'Competitor Benchmarks' : route.path === '/ai-analyst' ? 'Ask AI Analyst' : 'Network Overview' }}
                    </h1>
                </div>
                <ClientOnly>
                    <div class="user-area">
                        <span v-if="auth.isRevenueManager" class="role-badge manager">Revenue Manager</span>
                        <span v-else class="role-badge">Analyst</span>
                        <Avatar :label="auth.displayName.slice(0, 1).toUpperCase()" shape="circle" />
                        <span class="user-name">{{ auth.displayName }}</span>
                        <Button icon="pi pi-sign-out" text rounded severity="secondary" aria-label="Logout"
                            @click="auth.logout()" />
                    </div>
                </ClientOnly>
            </header>
            <main class="content">
                <Message v-if="commercial.wakingUpBackend" severity="info" :closable="false"
                    class="wake-banner">
                    Waking up cloud API server on Render (~30s on free tier)... retrying automatically.
                </Message>
                <slot />
            </main>
        </div>
    </div>
</template>

<style>
@media print {
    .sidebar,
    .topbar,
    .wake-banner {
        display: none !important;
    }
    .app-shell {
        display: block;
    }
    .main {
        width: 100%;
    }
    .content {
        padding: 0;
    }
}
</style>
