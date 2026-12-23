import { UserManager, type User } from "oidc-client-ts";

const manager = new UserManager({
  authority: `${window.location.origin}/auth/realms/greenerp`,
  client_id: "greenerp-web",
  redirect_uri: `${window.location.origin}/`,
  post_logout_redirect_uri: `${window.location.origin}/`,
});

let roles: string[] = [];

function readRoles(accessToken: string): string[] {
  const payload = accessToken.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
  return JSON.parse(atob(payload)).realm_access?.roles ?? [];
}

// Confort d'affichage uniquement : les droits sont contrôlés par les services.
export const hasRole = (role: string) => roles.includes("ADMIN") || roles.includes(role);

export async function signIn(): Promise<User | null> {
  if (new URLSearchParams(window.location.search).has("code")) {
    const user = await manager.signinRedirectCallback();
    window.history.replaceState({}, "", window.location.pathname);
    roles = readRoles(user.access_token);
    return user;
  }
  const user = await manager.getUser();
  if (user && !user.expired) {
    roles = readRoles(user.access_token);
    return user;
  }
  await manager.signinRedirect();
  return null;
}

export async function accessToken(): Promise<string | undefined> {
  return (await manager.getUser())?.access_token;
}

export const signOut = () => manager.signoutRedirect();
