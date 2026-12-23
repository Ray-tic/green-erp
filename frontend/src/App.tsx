import { useState } from "react";
import { NavLink, Route, Routes, useLocation } from "react-router-dom";
import { signOut } from "./auth";
import AlertsPage from "./pages/AlertsPage";
import DashboardPage from "./pages/DashboardPage";
import EnvironmentPage from "./pages/EnvironmentPage";
import ProcurementPage from "./pages/ProcurementPage";
import SalesPage from "./pages/SalesPage";
import StockPage from "./pages/StockPage";
import logo from "../logo.png";   // en haut du fichier                       // à la place de src="../logo.png"

export default function App({ username }: { username: string }) {
  const { pathname, key } = useLocation();
  const [firstKey] = useState(key);
  const [hasNavigated, setHasNavigated] = useState(false);
  if (!hasNavigated && key !== firstKey) {
    setHasNavigated(true);
  }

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
        <div className="user">
          <span>{username}</span>
          <button type="button" onClick={() => void signOut()}>
            Se déconnecter
          </button>
        </div>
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
