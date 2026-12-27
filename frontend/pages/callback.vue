<script setup lang="ts">
import { onMounted } from 'vue'
import { useAuthStore } from '~/stores/auth'

definePageMeta({ layout: false })

onMounted(async () => {
  const auth = useAuthStore()
  // Wait if the client plugin already started initialize()
  await auth.initialize()
  await navigateTo(auth.isAuthenticated ? '/dashboard' : '/', { replace: true })
})
</script>
<template><main class="login-screen"><ProgressSpinner /></main></template>