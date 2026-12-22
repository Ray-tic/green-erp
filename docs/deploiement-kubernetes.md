# Déploiement de GreenERP sur Kubernetes (Docker Desktop)

Cible : poste Windows avec Docker Desktop (Kubernetes en mode Kubeadm, un seul nœud), environ 5,6 Go de RAM et 4 CPU alloués.
Ce déploiement est destiné au développement et à la démonstration : il ne fournit pas de haute disponibilité.

## 1. Prérequis

- Docker Desktop démarré, Kubernetes activé, contexte `docker-desktop`.
- `kubectl` et `helm` installés.
- `deploy\helm\green-erp\values-light.yaml` (non versionné) contenant les mots de passe :

```yaml
postgres:
  password: <mot de passe de développement>
  resources:
    requests: { memory: 256Mi, cpu: 100m }
    limits: { memory: 512Mi, cpu: 500m }
rabbitmq:
  password: <mot de passe de développement>
  resources:
    requests: { memory: 256Mi, cpu: 100m }
    limits: { memory: 640Mi, cpu: 1000m }
```

- Les services lancés localement avec `mvnw spring-boot:run` doivent être arrêtés : ils partageraient les files RabbitMQ du cluster et consommeraient de la mémoire.

## 2. Construction et déploiement

```powershell
.\scripts\deploy-local.ps1
```

Le script construit les six images (`green-erp/<service>:0.1.0`, visibles directement par le cluster Docker Desktop avec `imagePullPolicy: IfNotPresent`), vérifie le chart (`helm lint`), puis lance `helm upgrade --install` et attend que tous les composants soient prêts. `-SkipBuild` réutilise les images existantes.

## 3. Accès

| Accès | Commande | Adresse |
|---|---|---|
| Interface | `kubectl port-forward -n green-erp svc/frontend 3000:3000` | http://localhost:3000 |
| Passerelle | `kubectl port-forward -n green-erp svc/api-gateway 8080:8080` | http://localhost:8080 |
| Console RabbitMQ | `kubectl port-forward -n green-erp svc/rabbitmq 15672:15672` | http://localhost:15672 |

Seuls l'interface et la passerelle ont vocation à être exposées ; les microservices ne sont joignables qu'à l'intérieur du cluster.

## 4. Validation de la plateforme

```powershell
.\scripts\test-platform.ps1 -Persistence -Upgrade
```

Contrôle l'état des pods, l'accès par l'interface et la passerelle, le scénario de réapprovisionnement complet, la collecte Analytics, la persistance après redémarrage de PostgreSQL et RabbitMQ (`-Persistence`), puis une mise à jour Helm de la passerelle avec retour arrière (`-Upgrade`).

## 5. Diagnostic

| Besoin | Commande |
|---|---|
| État des pods | `kubectl get pods -n green-erp` |
| Cause d'un pod qui ne démarre pas | `kubectl describe pod <nom> -n green-erp` (section Events) |
| Journaux d'un service | `kubectl logs deploy/core-management -n green-erp` (`--previous` après un redémarrage) |
| Santé d'un service | `kubectl exec -n green-erp deploy/api-gateway -- wget -qO- http://core-management:8081/actuator/health` |
| Historique des mises à jour | `helm history green-erp` |
| Messages en échec | console RabbitMQ, files `*.dlq` |

Les sondes de santé utilisent `/actuator/health/liveness` et `/actuator/health/readiness` pour les services Java et `/healthz` pour l'interface.

| Symptôme | Cause probable et action |
|---|---|
| `ErrImageNeverPull` ou `ImagePullBackOff` sur `green-erp/...` | L'image n'existe pas : relancer `.\scripts\build-images.ps1` |
| `OOMKilled` | Limite mémoire dépassée : augmenter `limits.memory` du composant dans `values.yaml` ou `values-light.yaml`, puis `helm upgrade` |
| `CrashLoopBackOff` d'un service | Voir `kubectl logs --previous` : base ou broker injoignable, ou migration Flyway refusée |
| Pod bloqué en `Init:0/1` | Le conteneur d'attente patiente jusqu'à ce que PostgreSQL ou RabbitMQ soit prêt |
| Port déjà utilisé lors d'un `port-forward` | Un service local tourne encore : l'arrêter |

## 6. Sauvegarde et restauration PostgreSQL

Sauvegarde des quatre bases :

```powershell
.\scripts\backup-databases.ps1
```

Elle écrit un fichier `.dump` par base dans `backups\<date>`. Restauration d'une base (exemple `green_core`) :

```powershell
kubectl cp .\backups\<date>\green_core.dump green-erp/postgres-0:/tmp/green_core.dump
kubectl exec -n green-erp postgres-0 -- pg_restore -U greenerp -d green_core --clean --if-exists /tmp/green_core.dump
kubectl exec -n green-erp postgres-0 -- rm /tmp/green_core.dump
```

Pour contrôler une sauvegarde sans toucher aux données, la restaurer dans une base temporaire (`createdb`, `pg_restore`, comptage de lignes, `dropdb`).

## 7. Mises à jour et retour arrière

```powershell
helm upgrade green-erp deploy/helm/green-erp -f deploy/helm/green-erp/values-light.yaml --set applications.core-management.tag=0.1.1
helm rollback green-erp
```

La stratégie par défaut est un Rolling Update sans pod supplémentaire (`maxSurge: 0`, `maxUnavailable: 1`) : l'ancien pod s'arrête avant le démarrage du nouveau, ce qui limite la mémoire utilisée au prix d'une courte interruption. Sur une machine disposant de plus de mémoire, passer `maxSurge: 1` et `maxUnavailable: 0` pour une mise à jour sans interruption.

## 7 bis. Valider le module de ventes

Après la mise à jour des images `core-management`, `analytics-reporting` et `frontend`, les migrations Flyway
(`V2` du Core et d'Analytics) s'exécutent au démarrage des pods. Le scénario de ventes passe par la passerelle
(port-forward `svc/api-gateway 8080:8080`) :

```powershell
.\scripts\test-sales-scenario.ps1 `
    -CoreUrl http://localhost:8080/api/core `
    -ProcurementUrl http://localhost:8080/api/procurement `
    -AnalyticsUrl http://localhost:8080/api/analytics
```

Le scénario de facturation s'exécute de la même façon (l'adresse de la passerelle est la valeur par défaut) :

```powershell
.\scripts\test-invoicing-scenario.ps1
```

Les migrations `V3` du Core (tables `invoice` et `invoice_line`) s'appliquent au démarrage du pod `core-management`.

Le scénario de livraison et d'évaluation des fournisseurs (phase 4) s'exécute de la même façon :

```powershell
.\scripts\test-delivery-scenario.ps1
```

La migration `V3` de Procurement s'applique au démarrage du pod `procurement-management`. Les pondérations de
l'évaluation des fournisseurs se règlent par variables d'environnement du déploiement (valeurs par défaut :
`PROCUREMENT_EVALUATION_PUNCTUALITYWEIGHT=0.4`, `PROCUREMENT_EVALUATION_QUALITYWEIGHT=0.4`,
`PROCUREMENT_EVALUATION_ENVIRONMENTWEIGHT=0.2` ; un poids à 0 désactive le critère).

Le scénario de reporting (alertes consolidées, historique, rapports CSV et PDF) s'exécute de la même façon :

```powershell
.\scripts\test-reporting-scenario.ps1
```

Aucune migration n'est nécessaire pour ce lot : seul le service `analytics-reporting` (et le frontend) est à reconstruire.

Le scénario d'emplacements de stockage (rangement, entrées et sorties par emplacement, prélèvement automatique) s'exécute de la même façon :

```powershell
.\scripts\test-locations-scenario.ps1
```

La migration `V4` du Core (tables `storage_location`, `location_stock`, `location_movement`) s'applique au démarrage du pod
`core-management`. Elle n'altère aucune table existante : le stock actuel apparaît « non affecté ».

Si un pod du Core ne démarre pas après la mise à jour, consulter `kubectl logs deploy/core-management -n green-erp` :
une erreur Flyway ou de validation Hibernate y apparaît en premier.

## 7 ter. Tests Maven et Docker

Les services avec base de données (`core-management`, `procurement-management`, `sustainability-management`,
`analytics-reporting`) ont des tests d'intégration qui démarrent PostgreSQL avec Testcontainers : **Docker Desktop doit être
lancé** pendant `mvnw test`. Plus besoin de port-forward ni de variables `POSTGRES_PASSWORD` pour ces tests.

Pour ne lancer que les tests unitaires (sans Docker) :

```powershell
.\mvnw.cmd test "-Dtest=!*IntegrationTest,!*ApplicationTests"
```

## 8. Désinstallation

```powershell
helm uninstall green-erp
kubectl delete pvc --all -n green-erp
```

La seconde commande supprime les données PostgreSQL et RabbitMQ.
