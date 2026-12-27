import { defineStore } from "pinia";
import {
  createAuth0Client,
  type Auth0Client,
  type User,
} from "@auth0/auth0-spa-js";

export const useAuthStore = defineStore("auth", {
  state: () => ({
    client: null as Auth0Client | null,
    user: null as User | null,
    roles: [] as string[],
    ready: false,
    initializing: false,
    initPromise: null as Promise<void> | null,
  }),
  getters: {
    isAuthenticated: (state) => !!state.user,
    isRevenueManager: (state) => state.roles.includes("ROLE_REVENUE_MANAGER"),
    isAnalyst: (state) =>
      state.roles.includes("ROLE_ANALYST") ||
      state.roles.includes("ROLE_REVENUE_MANAGER"),
    displayName: (state) => state.user?.name || state.user?.email || "Operator",
  },
  actions: {
    async initialize() {
      if (this.ready) return;
      if (this.initPromise) return this.initPromise;

      this.initializing = true;
      this.initPromise = (async () => {
        try {
          const config = useRuntimeConfig().public;
          if (!config.auth0Domain || !config.auth0ClientId) {
            return;
          }
          if (!this.client) {
            this.client = await createAuth0Client({
              domain: String(config.auth0Domain),
              clientId: String(config.auth0ClientId),
              authorizationParams: {
                redirect_uri: String(config.auth0RedirectUri),
                audience: String(config.auth0Audience),
                scope: "openid profile email",
              },
              cacheLocation: "localstorage",
              useRefreshTokens: false,
            });
          }
          if (
            typeof window !== "undefined" &&
            window.location.search.includes("code=")
          ) {
            await this.client.handleRedirectCallback();
            window.history.replaceState(
              {},
              document.title,
              window.location.pathname,
            );
          }
          this.user = (await this.client.getUser()) || null;
          if (this.user) {
            const claims = this.user as User & Record<string, unknown>;
            const rolesClaim = String(config.auth0RolesClaim);
            const namespaced = claims[rolesClaim];
            const standard = claims.roles;
            const rawRoles = [namespaced, standard].flatMap((claim) =>
              Array.isArray(claim)
                ? claim
                : typeof claim === "string"
                  ? claim.split(/[ ,]+/)
                  : [],
            );
            const normalizeRole = (value: unknown) => {
              const role = String(value).trim();
              return role
                ? role.startsWith("ROLE_")
                  ? role
                  : `ROLE_${role}`
                : "";
            };
            this.roles = [
              ...new Set(rawRoles.map(normalizeRole).filter(Boolean)),
            ];
            // Auth0 access tokens commonly carry application roles; include them when configured in the ID token.
            try {
              const accessToken = await this.client.getTokenSilently({
                authorizationParams: { audience: String(config.auth0Audience) },
              });
              if (accessToken) {
                const payload = JSON.parse(
                  atob(
                    accessToken
                      .split(".")[1]
                      .replace(/-/g, "+")
                      .replace(/_/g, "/"),
                  ),
                );
                const tokenClaims = payload as Record<string, unknown>;
                const tokenRoles =
                  tokenClaims[String(config.auth0RolesClaim)] ??
                  tokenClaims.roles ??
                  tokenClaims.permissions;
                if (Array.isArray(tokenRoles)) {
                  const mapped = tokenRoles.flatMap((value) => {
                    const permission = String(value);
                    if (permission === "read:analytics")
                      return ["ROLE_ANALYST"];
                    if (permission === "manage:revenue")
                      return ["ROLE_REVENUE_MANAGER"];
                    const role = permission.trim();
                    return [
                      role
                        ? role.startsWith("ROLE_")
                          ? role
                          : `ROLE_${role}`
                        : "",
                    ];
                  });
                  this.roles = [
                    ...new Set([...this.roles, ...mapped].filter(Boolean)),
                  ];
                }
              }
            } catch {
              // Identity is still usable; the backend remains the final authorization authority.
            }
            // Revenue managers inherit analyst read access.
            if (this.isRevenueManager && !this.roles.includes("ROLE_ANALYST"))
              this.roles.push("ROLE_ANALYST");
          }
        } catch (err) {
          console.error("Auth0 initialization failed:", err);
        } finally {
          this.ready = true;
          this.initializing = false;
          this.initPromise = null;
        }
      })();

      return this.initPromise;
    },
    async login() {
      await this.initialize();
      if (!this.client) throw new Error("Auth0 is not configured");
      const config = useRuntimeConfig().public;
      await this.client.loginWithRedirect({
        authorizationParams: {
          audience: String(config.auth0Audience),
          redirect_uri: String(config.auth0RedirectUri),
        },
      });
    },
    async logout() {
      if (!this.client) return;
      await this.client.logout({
        logoutParams: { returnTo: window.location.origin },
      });
    },
    async token() {
      if (!this.client) return null;
      return this.client.getTokenSilently({
        authorizationParams: {
          audience: String(useRuntimeConfig().public.auth0Audience),
        },
      });
    },
  },
});
