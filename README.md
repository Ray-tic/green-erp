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
| Analytics | Tableau de bord, historique, alertes consolidées, rapports CSV et PDF |

## Architecture

```mermaid
flowchart LR
  UI[Frontend React] --> GW[API Gateway]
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

| Composant | Dossier | Port local |
|---|---|---|
| Interface web | `frontend` | 3000 |
| API Gateway | `api-gateway` | 8080 |
| Core Management | `core-management` | 8081 |
| Procurement Management | `procurement-management` | 8082 |
| Sustainability Management | `sustainability-management` | 8083 |
| Analytics & Reporting | `analytics-reporting` | 8084 |

Chaque service métier possède sa propre base logique PostgreSQL.

### Scénario principal

1. Un stock passe sous son seuil : le Core publie `LowStockDetected`.
2. Procurement crée une demande d'achat, puis compare les offres des fournisseurs.
3. À la réception, `GoodsReceived` met à jour le stock et alimente le calcul du CO₂e.
4. Analytics actualise les indicateurs.

## Technologies

Java 21, Spring Boot 4, Spring Cloud Gateway, PostgreSQL 16, RabbitMQ, React, TypeScript, Vite, Tailwind CSS, Docker, Kubernetes, Helm, Testcontainers.

## Prérequis

- Windows avec WSL 2 et Docker Desktop (Kubernetes activé, mode Kubeadm)
- `kubectl` et `helm`
- Pour le développement local : JDK 21 et Node.js 22
- Environ 8 Go de RAM

## Installation

```powershell
git clone https://github.com/Ray-tic/green-erp.git
cd green-erp
```

### Option A : Kubernetes (recommandé)

1. Créez `deploy/helm/green-erp/values-light.yaml` (ignoré par Git) :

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
```

2. Construisez les images et déployez :

```powershell
kubectl config use-context docker-desktop
.\scripts\deploy-local.ps1
```

3. Ouvrez l'interface sur http://localhost:3000 après :

```powershell
kubectl port-forward -n green-erp svc/frontend 3000:3000
```

### Option B : développement local

1. Créez un fichier `.env` à la racine (ignoré par Git) :

```
POSTGRES_PASSWORD=<votre-mot-de-passe>
RABBITMQ_PASSWORD=<votre-mot-de-passe>
```

2. Démarrez PostgreSQL et RabbitMQ :

```powershell
docker compose up -d
```

3. Dans **chaque** terminal d'un service Java, depuis la racine, chargez les variables puis lancez le service :

```powershell
Get-Content .env | Where-Object { $_ -match '=' } | ForEach-Object {
  $name, $value = $_ -split '=', 2
  Set-Item "env:$name" $value
}
cd core-management
.\mvnw.cmd spring-boot:run
```

Répétez pour `procurement-management`, `sustainability-management`, `analytics-reporting` et `api-gateway`.

4. Lancez l'interface :

```powershell
cd frontend
npm ci
npm run dev
```

## Utilisation

1. Saisissez votre nom dans le champ **Utilisateur** (traçabilité).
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

Les scénarios de bout en bout sont dans `scripts/test-*.ps1`. Pour valider la plateforme déployée :

```powershell
.\scripts\test-platform.ps1 -Persistence -Upgrade
```

## Exploitation

```powershell
kubectl get pods -n green-erp
kubectl logs deploy/core-management -n green-erp
helm history green-erp
.\scripts\backup-databases.ps1
```

Voir le [guide de déploiement](docs/deploiement-kubernetes.md) pour le diagnostic et la restauration, et le [suivi d'avancement](AVANCEMENT.md) pour le détail des réalisations.

## Limites actuelles

- Aucune authentification : l'en-tête `X-User` n'est pas vérifié. N'exposez pas l'application.
- Pas de gestion des rôles, pas de HTTPS.
- Cluster à un seul nœud : aucune haute disponibilité.
