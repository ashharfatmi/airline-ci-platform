import { useAuthStore } from "~/stores/auth";

export default defineNuxtRouteMiddleware(async (to) => {
  if (import.meta.server) return;
  if (to.path === "/" || to.path === "/callback") return;

  const auth = useAuthStore();
  await auth.initialize();

  if (!auth.isAuthenticated) {
    return navigateTo({ path: "/", query: { redirect: to.fullPath } });
  }
});
