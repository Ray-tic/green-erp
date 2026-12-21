import { useEffect, useState } from "react";
import { NavLink, Route, Routes } from "react-router-dom";
import { setCurrentUser } from "./api";
import AlertsPage from "./pages/AlertsPage";
import DashboardPage from "./pages/DashboardPage";
import EnvironmentPage from "./pages/EnvironmentPage";
import ProcurementPage from "./pages/ProcurementPage";
import SalesPage from "./pages/SalesPage";
import StockPage from "./pages/StockPage";

const USER_KEY = "greenerp.user";

export default function App() {
  const [user, setUser] = useState(() => localStorage.getItem(USER_KEY) ?? "");

  useEffect(() => {
    setCurrentUser(user);
    localStorage.setItem(USER_KEY, user);
  }, [user]);

  return (
    <div className="layout">
      <header className="topbar">
        <span className="brand">GreenERP</span>
        <nav>
          <NavLink to="/" end>
            Tableau de bord
          </NavLink>
          <NavLink to="/alertes">Alertes</NavLink>
          <NavLink to="/stock">Stock</NavLink>
          <NavLink to="/ventes">Ventes</NavLink>
          <NavLink to="/approvisionnement">Approvisionnement</NavLink>
          <NavLink to="/environnement">Environnement</NavLink>
        </nav>
        <label className="user">
          <span>Utilisateur</span>
          <input
            value={user}
            onChange={(event) => setUser(event.target.value)}
            placeholder="nom (traçabilité)"
            maxLength={100}
            title="Ce nom est enregistré avec chaque opération. Ce n'est pas une authentification."
          />
        </label>
      </header>
      <main>
        <Routes>
          <Route path="/" element={<DashboardPage />} />
          <Route path="/stock" element={<StockPage />} />
          <Route path="/alertes" element={<AlertsPage />} />
          <Route path="/ventes" element={<SalesPage />} />
          <Route path="/approvisionnement" element={<ProcurementPage />} />
          <Route path="/environnement" element={<EnvironmentPage />} />
          <Route path="*" element={<p>Page introuvable.</p>} />
        </Routes>
      </main>
    </div>
  );
}
