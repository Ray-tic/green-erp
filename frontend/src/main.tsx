import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter } from "react-router-dom";
import { setCurrentUser, setTokenProvider } from "./api";
import App from "./App";
import { accessToken, signIn } from "./auth";
import "./styles.css";

const root = createRoot(document.getElementById("root")!);

signIn()
  .then((user) => {
    if (!user) {
      return;
    }
    const username = user.profile.preferred_username ?? user.profile.sub;
    setTokenProvider(accessToken);
    setCurrentUser(username);
    root.render(
      <StrictMode>
        <BrowserRouter>
          <App username={username} />
        </BrowserRouter>
      </StrictMode>,
    );
  })
  .catch(() => root.render(<p>Connexion impossible. Rechargez la page.</p>));
