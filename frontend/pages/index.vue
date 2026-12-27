<script setup lang="ts">
import { onMounted } from 'vue'
import { useAuthStore } from '~/stores/auth'

definePageMeta({ layout: false })
const auth = useAuthStore()
const route = useRoute()
const runtimeConfig = useRuntimeConfig()

onMounted(async () => {
    await auth.initialize()
    if (auth.isAuthenticated) navigateTo(route.query.redirect?.toString() || '/dashboard')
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

            <p v-if="auth.ready && !runtimeConfig.public.auth0ClientId" class="config-warning">
                <i class="pi pi-exclamation-triangle" /> Auth0 environment variables are not configured.
            </p>
        </section>
    </main>
</template>
