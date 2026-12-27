export default defineNuxtRouteMiddleware(() => {
  if (process.server) return
  const auth = useAuthStore()
  if (!auth.isRevenueManager) return navigateTo('/dashboard')
})
