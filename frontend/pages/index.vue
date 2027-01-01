<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useAuthStore } from '~/stores/auth'

definePageMeta({ layout: false })
const auth = useAuthStore()
const route = useRoute()
const runtimeConfig = useRuntimeConfig()
const toast = useToast()
const copiedRole = ref<'manager' | 'analyst' | null>(null)
let copyTimer: number | undefined

async function copyCredentials(role: 'manager' | 'analyst', label: string, email: string, password: string) {
    try {
        await navigator.clipboard.writeText(`Email: ${email}\nPassword: ${password}`)
        copiedRole.value = role
        toast.add({
            severity: 'success',
            summary: 'Credentials copied',
            detail: `${label} credentials are ready to paste.`,
            life: 2500
        })
        if (copyTimer !== undefined) window.clearTimeout(copyTimer)
        copyTimer = window.setTimeout(() => {
            copiedRole.value = null
            copyTimer = undefined
        }, 2500)
    } catch (error: unknown) {
        const detail = error instanceof Error ? error.message : 'Clipboard access is unavailable.'
        toast.add({
            severity: 'error',
            summary: 'Unable to copy credentials',
            detail,
            life: 4000
        })
    }
}

onMounted(async () => {
    await auth.initialize()
    if (auth.isAuthenticated) navigateTo(route.query.redirect?.toString() || '/dashboard')
})

onUnmounted(() => {
    if (copyTimer !== undefined) window.clearTimeout(copyTimer)
})
</script>

<template>
    <main class="login-screen">
        <section class="login-card">
            <div class="brand login-brand">
                <span class="brand-mark"><i class="pi pi-send" /></span>
                <div><strong>CI Platform</strong><small>Commercial Intelligence</small></div>
            </div>
            <div class="login-copy">
                <span class="eyebrow">Revenue operations</span>
                <h1>Route intelligence, in one view.</h1>
                <p>Analyze route performance, simulated fare activity, and configured competitor capacity.</p>
            </div>
            <Button label="Sign in with Auth0" icon="pi pi-sign-in" size="large" :disabled="auth.initializing"
                @click="auth.login()" />
            <!-- <Button label="Sign in with Auth0" icon="pi pi-sign-in" size="large" :disabled="!auth.ready"
                @click="auth.login()" /> -->
            <!-- <Button label="Sign in with Auth0" icon="pi pi-sign-in" size="large" :disabled="false"
                @click="handleLogin" /> -->

            <section class="demo-card" aria-labelledby="demo-accounts-heading">
                <div class="demo-card-heading">
                    <span class="eyebrow">Portfolio Demo Accounts</span>
                    <h2 id="demo-accounts-heading">Test RBAC with either role</h2>
                </div>
                <p class="demo-note">
                    Copy either credential set before clicking <strong>Sign in with Auth0</strong> to test
                    Role-Based Access Control (RBAC).
                </p>

                <article class="demo-account">
                    <div>
                        <h3>Revenue Manager</h3>
                        <span class="access-label">Full Write + AI Access</span>
                    </div>
                    <dl>
                        <div><dt>Email</dt><dd>manager.demo@airline-ci.app</dd></div>
                        <div><dt>Password</dt><dd>DemoManager@2026</dd></div>
                    </dl>
                    <Button size="small" severity="secondary"
                        :label="copiedRole === 'manager' ? 'Copied!' : 'Copy credentials'"
                        :icon="copiedRole === 'manager' ? 'pi pi-check' : 'pi pi-copy'"
                        aria-label="Copy Revenue Manager demo credentials"
                        @click="copyCredentials('manager', 'Revenue Manager', 'manager.demo@airline-ci.app', 'DemoManager@2026')" />
                </article>

                <article class="demo-account">
                    <div>
                        <h3>Commercial Analyst</h3>
                        <span class="access-label">Read + AI Access</span>
                    </div>
                    <dl>
                        <div><dt>Email</dt><dd>analyst.demo@airline-ci.app</dd></div>
                        <div><dt>Password</dt><dd>DemoAnalyst@2026</dd></div>
                    </dl>
                    <Button size="small" severity="secondary"
                        :label="copiedRole === 'analyst' ? 'Copied!' : 'Copy credentials'"
                        :icon="copiedRole === 'analyst' ? 'pi pi-check' : 'pi pi-copy'"
                        aria-label="Copy Commercial Analyst demo credentials"
                        @click="copyCredentials('analyst', 'Commercial Analyst', 'analyst.demo@airline-ci.app', 'DemoAnalyst@2026')" />
                </article>
            </section>

            <p v-if="auth.ready && !runtimeConfig.public.auth0ClientId" class="config-warning">
                <i class="pi pi-exclamation-triangle" /> Auth0 environment variables are not configured.
            </p>
        </section>
        <Toast />
    </main>
</template>

<style scoped>
.demo-card {
    margin-top: 22px;
    padding-top: 20px;
    border-top: 1px solid var(--line);
}

.demo-card-heading h2 {
    margin: 6px 0 0;
    font-size: 18px;
}

.demo-note {
    color: #667085;
    font-size: 12px;
    line-height: 1.55;
    margin: 10px 0 14px;
}

.demo-account {
    display: grid;
    gap: 10px;
    padding: 14px;
    margin-top: 10px;
    border: 1px solid var(--line);
    border-radius: 10px;
    background: #f9fbfe;
}

.demo-account h3 {
    margin: 0 0 3px;
    font-size: 13px;
}

.access-label {
    color: #2f6fed;
    font-size: 10px;
    font-weight: 700;
}

.demo-account dl {
    display: grid;
    gap: 5px;
    margin: 0;
}

.demo-account dl div {
    display: grid;
    grid-template-columns: 62px minmax(0, 1fr);
    align-items: baseline;
    gap: 8px;
}

.demo-account dt {
    color: #98a2b3;
    font-size: 10px;
    text-transform: uppercase;
}

.demo-account dd {
    margin: 0;
    color: #344054;
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
    font-size: 11px;
    overflow-wrap: anywhere;
}

.demo-account .p-button {
    justify-self: start;
}
</style>
