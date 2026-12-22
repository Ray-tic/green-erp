import { UserManager, type User } from "oidc-client-ts";

const manager = new UserManager({
  authority: `${window.location.origin}/auth/realms/greenerp`,
  client_id: "greenerp-web",
  redirect_uri: `${window.location.origin}/`,
  post_logout_redirect_uri: `${window.location.origin}/`,
});

export async function signIn(): Promise<User | null> {
  if (new URLSearchParams(window.location.search).has("code")) {
    const user = await manager.signinRedirectCallback();
    window.history.replaceState({}, "", window.location.pathname);
    return user;
  }
  const user = await manager.getUser();
  if (user && !user.expired) {
    return user;
  }
  await manager.signinRedirect();
  return null;
}

export async function accessToken(): Promise<string | undefined> {
  return (await manager.getUser())?.access_token;
}

export const signOut = () => manager.signoutRedirect();
