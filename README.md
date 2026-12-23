<p align="center">
  <img src="frontend/logo.png" alt="Logo GreenERP" width="220">
</p>

# GreenERP

ERP durable destiné aux petites et moyennes entreprises : il réunit la gestion opérationnelle (stocks, achats, ventes) et le suivi des indicateurs environnementaux (électricité, eau, déchets, CO₂e) dans une architecture microservices.

> Projet de démonstration et de portfolio, non prêt pour la production. Les facteurs d'émission fournis sont fictifs.

## Fonctionnalités

| Domaine | Contenu |
|---|---|
| Stock | Produits, catégories, entrepôts, emplacements, mouvements, seuils d'alerte |
| Ventes | Clients, commandes, factures (émission, paiement, annulation) |
| Approvisionnement | Fournisseurs, demandes d'achat, comparaison des offres, commandes, livraisons, réceptions, évaluation, provenance |
| Durabilité | Consommations, déchets, facteurs d'émission, calcul CO₂e traçable, alertes |
| Analytics | Tableau de bord, historique, alertes consolidées, rapports CSV et PDF avec logo |
| Sécurité | Connexion Keycloak (OIDC avec PKCE), droits par rôle, HTTPS local |
| Interface | Thème aux couleurs du logo, page de connexion animée en français |

## Architecture

```mermaid
flowchart LR
  UI[Frontend React] --> GW[API Gateway]
  UI -. connexion .-> KC[Keycloak]
  GW --> CORE[Core Management]
  GW --> PROC[Procurement]
  GW --> SUS[Sustainability]
  GW --> ANA[Analytics]
  CORE <--> MQ[(RabbitMQ)]
  PROC <--> MQ
  MQ --> SUS
  CORE --> DB[(PostgreSQL)]
  PROC --> DB
  SUS --> DB
  ANA --> DB
  ANA -. REST .-> CORE
  ANA -. REST .-> PROC
  ANA -. REST .-> SUS
```

| Composant | Dossier |
|---|---|
| Interface web | `frontend` |
| API Gateway | `api-gateway` |
| Core Management | `core-management` |
| Procurement Management | `procurement-management` |
| Sustainability Management | `sustainability-management` |
| Analytics & Reporting | `analytics-reporting` |
| Keycloak et thème de connexion | `deploy/helm/green-erp` |

Chaque service métier possède sa propre base logique PostgreSQL.

### Scénario principal

1. Un stock passe sous son seuil : le Core publie `LowStockDetected`.
2. Procurement crée une demande d'achat, puis compare les offres des fournisseurs.
3. À la réception, `GoodsReceived` met à jour le stock et alimente le calcul du CO₂e.
4. Analytics actualise les indicateurs.

## Technologies

Java 21, Spring Boot 4, Spring Cloud Gateway, PostgreSQL 16, RabbitMQ, Keycloak 26, React, TypeScript, Vite, Tailwind CSS, Docker, Kubernetes, Helm, Testcontainers.

## Prérequis

- Windows avec WSL 2 et Docker Desktop (Kubernetes activé, mode Kubeadm)
- `kubectl`, `helm` et [`mkcert`](https://github.com/FiloSottile/mkcert)
- Pour les tests et le développement : JDK 21 et Node.js 22

## Installation

```powershell
git clone https://github.com/Ray-tic/green-erp.git
cd green-erp
```

### 1. Configuration

Créez `deploy/helm/green-erp/values-light.yaml` (ignoré par Git) :

```yaml
postgres:
  password: <votre-mot-de-passe>
  resources:
    requests: { memory: 256Mi, cpu: 100m }
    limits: { memory: 512Mi, cpu: 500m }
rabbitmq:
  password: <votre-mot-de-passe>
  resources:
    requests: { memory: 256Mi, cpu: 100m }
    limits: { memory: 640Mi, cpu: 1000m }
keycloak:
  adminPassword: <mot-de-passe-admin>
  analyticsClientSecret: <secret-long-et-aleatoire>
```

### 2. Certificat HTTPS

À faire avant le premier déploiement :

```powershell
kubectl config use-context docker-desktop
kubectl create namespace green-erp
kubectl label namespace green-erp app.kubernetes.io/managed-by=Helm
kubectl annotate namespace green-erp meta.helm.sh/release-name=green-erp meta.helm.sh/release-namespace=default

mkcert -install
mkcert -cert-file "$env:TEMP\greenerp.crt" -key-file "$env:TEMP\greenerp.key" localhost
kubectl create secret tls greenerp-tls -n green-erp --cert="$env:TEMP\greenerp.crt" --key="$env:TEMP\greenerp.key"
Remove-Item "$env:TEMP\greenerp.crt", "$env:TEMP\greenerp.key"
```

### 3. Déploiement

```powershell
.\scripts\deploy-local.ps1
kubectl port-forward -n green-erp svc/frontend 3000:3000 3443:3443
```

L'application est sur https://localhost:3443.

### 4. Configuration de Keycloak (première installation)

Ouvrez https://localhost:3443/auth/admin avec `admin`, puis choisissez le realm **greenerp** (pas `master`) :

1. **Clients → greenerp-web** : ajoutez `https://localhost:3443/*` dans *Valid redirect URIs* et *Valid post logout redirect URIs*, et `https://localhost:3443` dans *Web origins*.
2. **Users → Add user** : créez un utilisateur, définissez son mot de passe (*Credentials*) et ses rôles (*Role mapping*).

Le thème `greenerp` et la langue française sont définis dans le fichier du realm. Keycloak n'importe ce fichier que si le realm n'existe pas : sur une installation existante, réglez **Realm settings → Themes** et **Localization** à la main.

### Rôles

Tout utilisateur connecté peut consulter.

| Rôle | Droit de modification |
|---|---|
| `ADMIN` | Tout |
| `STOCK` | Produits, entrepôts, stock |
| `SALES` | Clients, commandes, factures |
| `PURCHASING` | Approvisionnement |
| `ENVIRONMENT` | Données environnementales |
| `MANAGEMENT` | Rapports et collectes |

## Utilisation

1. Connectez-vous : votre nom d'utilisateur est enregistré avec les opérations.
2. **Stock** : créez une catégorie, un entrepôt et un produit avec un seuil, puis enregistrez une entrée.
3. **Stock** : faites une sortie qui passe sous le seuil.
4. **Approvisionnement** : validez la demande créée, saisissez des offres, commandez et réceptionnez.
5. **Environnement** : consultez les émissions, saisissez les consommations et les déchets.
6. **Ventes** : créez un client et une commande, livrez-la puis facturez.
7. **Tableau de bord** : consultez les indicateurs et téléchargez les rapports.

## Tests

```powershell
cd core-management
.\mvnw.cmd test        # Docker requis ; à répéter dans chaque service

cd ..\frontend
npm test
npm run build
```

Les scénarios de bout en bout sont dans `scripts/test-*.ps1`. Ceux qui passent par l'API demandent un client de test Keycloak `greenerp-tests` (compte de service avec le rôle `ADMIN`), à créer dans la console, et son secret :

```powershell
$env:GREENERP_TEST_SECRET = "<secret-du-client>"
.\scripts\test-platform.ps1 -Persistence -Upgrade
```

## Exploitation

```powershell
kubectl get pods -n green-erp
kubectl logs deploy/core-management -n green-erp
helm history green-erp
.\scripts\backup-databases.ps1
```

Voir la [documentation de sécurité](docs/securite.md), le [guide de déploiement](docs/deploiement-kubernetes.md) pour le diagnostic et la restauration, et le [suivi d'avancement](AVANCEMENT.md) pour le détail des réalisations.

## Limites actuelles

- Keycloak tourne en mode `start-dev`.
- Le trafic interne au cluster reste en HTTP, sans limitation de débit.
- Le certificat HTTPS est local : n'exposez pas l'application.
- La connexion à l'interface n'est prévue que via le déploiement Kubernetes, pas avec `npm run dev`.
- Cluster à un seul nœud : aucune haute disponibilité.
