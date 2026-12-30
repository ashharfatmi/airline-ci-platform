import Aura from '@primevue/themes/aura'

export default defineNuxtConfig({
  ssr: false,
  experimental: {
    appManifest: false
  },
  compatibilityDate: '2025-07-01',
  devtools: { enabled: true },
  modules: ['@pinia/nuxt', '@primevue/nuxt-module'],
  css: ['primeicons/primeicons.css', '~/assets/main.css'],
  primevue: {
    usePrimeVue: true,
    options: {
      theme: {
        preset: Aura,
        options: { darkModeSelector: '.dark', cssLayer: false }
      }
    }
  },
  runtimeConfig: {
    public: {
      apiBase: process.env.NUXT_PUBLIC_API_BASE || 'http://localhost:8080/api/v1',
      auth0Domain: process.env.NUXT_PUBLIC_AUTH0_DOMAIN || '',
      auth0ClientId: process.env.NUXT_PUBLIC_AUTH0_CLIENT_ID || '',
      auth0Audience: process.env.NUXT_PUBLIC_AUTH0_AUDIENCE || 'airline-ci-api',
      auth0RolesClaim: process.env.NUXT_PUBLIC_AUTH0_ROLES_CLAIM || 'https://airline-ci.example.com/roles',
      auth0RedirectUri: process.env.NUXT_PUBLIC_AUTH0_REDIRECT_URI || 'http://localhost:3000/callback'
    }
  }
})
