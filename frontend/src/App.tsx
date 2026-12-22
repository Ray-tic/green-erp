import { useEffect, useState } from "react";
import { NavLink, Route, Routes, useLocation } from "react-router-dom";
import { setCurrentUser } from "./api";
import AlertsPage from "./pages/AlertsPage";
import DashboardPage from "./pages/DashboardPage";
import EnvironmentPage from "./pages/EnvironmentPage";
import ProcurementPage from "./pages/ProcurementPage";
import SalesPage from "./pages/SalesPage";
import StockPage from "./pages/StockPage";
import logo from "../logo.png";   // en haut du fichier                       // à la place de src="../logo.png"

const USER_KEY = "greenerp.user";

export default function App() {
  const [user, setUser] = useState(() => localStorage.getItem(USER_KEY) ?? "");

  const { pathname, key } = useLocation();
  const [firstKey] = useState(key);
  const [hasNavigated, setHasNavigated] = useState(false);
  if (!hasNavigated && key !== firstKey) {
    setHasNavigated(true);
  }

  useEffect(() => {
    setCurrentUser(user);
    localStorage.setItem(USER_KEY, user);
  }, [user]);

  return (
    <div className="layout">
      <header className="topbar">
        <img 
          src={logo} 
          alt="GreenERP" 
          className="logo-img" 
          style={{ height: "60px", width: "auto" }} // Solution rapide sans toucher au CSS
        />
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
      <div key={`ring-${pathname}`} className={hasNavigated ? "pulse-ring" : "pulse-ring pulse-ring-full"} aria-hidden="true">
        <span />
        <span />
        <span />
      </div>
      <main key={pathname} className="page-enter">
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
