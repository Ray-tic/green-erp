# GreenERP : suivi d'avancement

**Date de mise à jour :** 24 décembre 2026
**Référence :** Cahier des charges v1.0 (29 novembre 2026)
**Branches :** une branche par lot (`feature/core-management`, `feature/analytics`, `feature/gateway`, `feature/containerization`, `feature/sales`), fusionnées dans `main` après validation du scénario du lot

---

## 1. Résumé

| Élément | État |
|---|---|
| Environnement Windows (WSL 2, Docker Desktop, kubectl, Helm, JDK, Node) | Fait |
| PostgreSQL et RabbitMQ sur Kubernetes via Helm | Fait, validé (persistance comprise) |
| Core Management (produits, entrepôts, stock, `LowStockDetected`) | Validé par scénario |
| Procurement (fournisseurs, demandes, offres, comparaison, commandes, réceptions) | Validé par scénario |
| Procurement lot 2 (suivi des livraisons, évaluation des fournisseurs, provenance des produits) | **Généré, tests unitaires écrits ; à valider** (`test-delivery-scenario.ps1`) |
| Sustainability (consommations, déchets, facteurs, CO₂e traçable, alertes, indicateurs) | Validé par scénario |
| Lien achats → CO₂e (`GoodsReceived` v2) | Validé par scénario |
| Analytics (instantanés, tableau de bord, historique, rapports CSV) | Validé (20 tests, résilience) |
| Tests d'intégration Testcontainers (schéma et requêtes contre un vrai PostgreSQL, 4 services) | **Générés ; à valider** (`mvnw test`, Docker requis) |
| Emplacements de stockage (Core V4 : emplacements, rangement, répartition du stock) | **Générés, tests unitaires écrits ; à valider** (`test-locations-scenario.ps1`) |
| Analytics lot 2 (rapport PDF, alertes consolidées, courbes d'évolution, comparaison des fournisseurs) | **Généré, tests unitaires écrits ; à valider** (`test-reporting-scenario.ps1`) |
| API Gateway (routes, CORS, identifiant de requête, erreurs homogènes) | Validé |
| Frontend React/TypeScript | Validé sur `http://localhost:3000` (sauf section Commercial, désormais alimentée par le module de ventes) |
| Conteneurisation et déploiement Helm des six applications | Validé, fusionné dans `main` |
| Clients et commandes clients (module de ventes) | Validé par scénario (`test-sales-scenario.ps1`), tests unitaires et validation de la plateforme |
| Factures (émission, paiement, annulation, indicateurs) | Validées par scénario (`test-invoicing-scenario.ps1`) |

---

## 2. Avancement par phase du cahier des charges

| Phase | Description | État |
|---|---|---|
| 1 | Cadrage | Fait |
| 2 | Socle technique | Fait |
| 3 | Gestion centrale (Core Management) | Stock, clients, commandes clients et factures validés ; emplacements de stockage générés, à valider |
| 4 | Approvisionnement | Lot 1 validé ; lot 2 (livraisons, évaluation des fournisseurs, provenance) généré, à valider |
| 5 | Durabilité | Validé, y compris le lien avec les achats |
| 6 | Analytics | Lot 1 validé ; lot 2 (PDF, alertes, évolution, comparaison fournisseurs) généré, à valider |
| 7 | Frontend | Généré, validation avec la plateforme à faire |
| 8 | Conteneurisation | Générée, construction des images à valider |
| 9 | Orchestration Kubernetes et Helm | Infrastructure validée ; applications générées, déploiement à valider |
| 10 | Validation | Scénarios validés service par service ; validation de la plateforme à faire |

---

## 3. Critères d'acceptation de la première version

| N° | Critère | État |
|---|---|---|
| 1 | L'utilisateur accède à l'interface web | Généré, à valider |
| 2 | Le frontend communique avec l'API Gateway | Généré (proxy nginx), à valider |
| 3 | Les quatre microservices démarrent et exposent leurs API | Validé en local |
| 4 | Les données sont persistées dans les bases prévues | Validé |
| 5 | RabbitMQ transmet les événements du scénario principal | Validé |
| 6 | Une alerte de stock faible déclenche une demande d'achat | Validé |
| 7 | Une réception met à jour le stock de façon cohérente | Validé (idempotence comprise) |
| 8 | Données environnementales enregistrées, émissions estimées avec facteurs documentés | Validé |
| 9 | Indicateurs principaux consultables dans Analytics | Validé |
| 10 | Déploiement et mise à jour avec Helm sur le cluster local | Infrastructure validée ; applications à valider (`test-platform.ps1 -Upgrade`) |
| 11 | Contrôles de santé, journaux et procédures de diagnostic documentés | Sondes configurées, procédures dans `docs/deploiement-kubernetes.md` ; à valider |

---

## 4. Journal

| Période | Travaux |
|---|---|
| 29-30 nov. | Cahier des charges, préparation de l'environnement Windows, dépôt Git, chart Helm PostgreSQL et RabbitMQ ; correction des sondes RabbitMQ (`tcpSocket`) ; génération des cinq projets Spring Boot 4 |
| 14-15 déc. | Reprise du projet, JDK 21, Actuator ; Core Management complet ; Procurement ; scénario de réapprovisionnement de bout en bout |
| 16-17 déc. | Sustainability ; lien achats → CO₂e (`GoodsReceived` v2) ; Analytics avec test de résilience |
| 17-18 déc. | API Gateway (routage, CORS, identifiant de requête, erreurs homogènes) ; frontend ; conteneurisation et chart Helm complet |
| 19 déc. | Frontend et conteneurisation validés, fusionnés dans `main` ; module de ventes (Core V2, section Commercial d'Analytics, page Ventes), validé par scénario |
| 20 déc. | Factures (Core V3), indicateurs de facturation dans Analytics, carte « Factures » dans la page Ventes ; dates d'événements des commandes et factures tronquées à la microseconde (cohérence entre réponse initiale et rejeu), validé par scénario |
| 21 déc. | Phase 4, lot 2 : livraisons (Procurement V3), évaluation des fournisseurs, provenance des produits, indicateurs Analytics, cartes dans la page Approvisionnement |
| 24 déc. | Tests d'intégration Testcontainers : migrations rejouées sur une base vide et schéma validé contre les entités dans chaque service ; requêtes réelles testées (emplacements, factures, notes fournisseurs, sections Analytics) |
| 23 déc. | Emplacements de stockage (Core V4 : emplacements, rangement, répartition du stock par emplacement, page Stock) |
| 22 déc. | Phase 6, lot 2 : rapport PDF, alertes consolidées, courbes d'évolution, comparaison des fournisseurs ; correction du type `smallint` de la note fournisseur (phase 4) |

---

## 5. Réalisé

### 5.1 Infrastructure

- Docker Desktop avec Kubernetes (Kubeadm, nœud unique), Helm, kubectl.
- Chart Helm `green-erp` : Namespace, Secret, ConfigMap d'initialisation SQL (4 bases), StatefulSets PostgreSQL et RabbitMQ avec PVC.
- Correction des sondes RabbitMQ (`tcpSocket` + `startupProbe`) : le pod ne redémarre plus.
- Mots de passe hors dépôt (`.env`, `values-light.yaml` ignorés par Git).

### 5.2 Projets Spring Boot

- Spring Boot 4.2.0, Java 21, Maven, YAML.
- Spring Boot 4 : identifiant Initializr `rabbitmq` (et non `amqp`), starters découpés.
- Les 5 projets compilent.
- Core Management : démarre sur le port 8081, connecté à `green_core`, Actuator opérationnel.

### 5.3 Core Management

| Domaine | Contenu |
|---|---|
| Base | Migration Flyway `V1__init.sql` : category, warehouse, product, stock, stock_movement |
| Catégories, entrepôts, produits | CRUD, désactivation avec règles métier (pas de désactivation avec stock ou produits actifs) |
| Stock | Niveaux par produit et entrepôt, entrées, sorties, transferts, historique paginé |
| Concurrence | Verrou pessimiste sur la ligne de stock, verrouillage ordonné pour les transferts |
| Idempotence | Entrée rejouable via `externalReference` (index unique partiel) |
| Événement | `LowStockDetected` v1, publié sur l'exchange `green.stock` (clé `stock.low-stock-detected.v1`) au franchissement du seuil, après commit |
| Erreurs | `GlobalExceptionHandler` : 400 validation, 404, 409, 422 règle métier, 500 |
| Traçabilité | Utilisateur (en-tête `X-User`, défaut `system`) et date sur chaque mouvement |
| Tests | 4 tests unitaires sur `StockService` (stock insuffisant, franchissement du seuil, pas de republication, rejeu d'entrée) |

Correspondance avec le cahier des charges : Produit = `product`, Catégorie = `category`, Entrepôt = `warehouse`, Stock = `stock`, MouvementStock = `stock_movement`.

### 5.4 Procurement (lot 1)

| Domaine | Contenu |
|---|---|
| Fournisseurs | CRUD, désactivation refusée s'il reste des commandes en cours |
| Demande d'achat | Créée par `LowStockDetected` (idempotente sur `eventId`), quantité = 2 x seuil - stock actuel, validation manuelle ou automatique (`procurement.purchase-request.auto-validate`) |
| Offres | Prix, délai, origine, transport, CO2e par unité avec fiabilité (déclarée, estimée, vérifiée) ; les deux champs environnementaux vont ensemble |
| Comparaison | Score pondéré configurable (prix, délai, environnement) ; une donnée CO2e absente n'est pas comptée comme zéro, elle est signalée dans `missingCriteria` |
| Commandes | Statuts CREATED, SENT, PARTIALLY_RECEIVED, RECEIVED, CANCELLED avec transitions contrôlées |
| Réceptions | Verrou sur la commande, rejeu idempotent via `clientReference`, refus au-delà du reste à recevoir |
| Messagerie | File durable `procurement.low-stock` avec file de messages non traités ; événement `GoodsReceived` v1 publié par un relais outbox (réceptions non publiées, toutes les 5 s) |
| Core | Consommateur `GoodsReceived` : entrée de stock avec référence externe `RECEPTION-<id>` |
| Tests | Comparateur d'offres, création de demande depuis l'événement, réceptions |

### 5.5 Sustainability (lot 1)

| Domaine | Contenu |
|---|---|
| Ressources | Types de ressource configurables (électricité en kWh et eau en m3 fournis) |
| Données | Consommations, déchets, recyclage ou valorisation, avec période, site, activité, source et fiabilité (déclarée, estimée, vérifiée) |
| Facteurs d'émission | Source obligatoire, unité, période de validité, date de mise à jour ; valeurs de démonstration marquées `demoData` |
| Calcul CO₂e | Quantité x facteur ; chaque résultat conserve la donnée d'entrée, l'unité, une copie du facteur, la méthode et l'historique des recalculs |
| Données manquantes | Sans facteur applicable, aucun résultat n'est inventé : statut `NOT_CALCULATED`, recalcul possible après ajout du facteur |
| Seuils et alertes | Seuils mensuels (consommation, déchets, émissions), une alerte par seuil et par mois, acquittement |
| Indicateurs | Synthèse et courbe mensuelle par période, site ou activité, avec unités, sources des facteurs et avertissements |
| Tests | Calcul traçable, règles de période, déclenchement des alertes |

### 5.6 Lien achats → CO₂e (étape 8 du scénario)

| Domaine | Contenu |
|---|---|
| Procurement | Migration V2 : la commande conserve le CO₂e, la fiabilité, l'origine et le transport de l'offre retenue (les commandes existantes sont complétées depuis leur offre) |
| Événement | `GoodsReceived` passe en version 2 (fournisseur, origine, transport, CO₂e par unité, fiabilité) ; le Core accepte les versions 1 et 2 |
| Sustainability | Consommateur `sustainability.goods-received` : émissions d'achat = quantité reçue x CO₂e par unité, idempotent sur la réception, avec méthode et source |
| Données manquantes | Sans donnée fournisseur : statut `NO_ENVIRONMENTAL_DATA`, aucun résultat inventé |
| Indicateurs | Émissions d'achats présentées à part (`purchaseEmissionsKgCo2e`), exclues des vues filtrées par site ou activité, avec avertissement |

### 5.7 Analytics

| Domaine | Contenu |
|---|---|
| Collecte | Appels REST vers Core, Procurement et Sustainability (toutes les heures, réglable, ou `POST /snapshots/refresh`), sans transaction pendant les appels HTTP |
| Instantanés | Chaque collecte est datée ; chaque indicateur porte sa période, son unité, sa source et une note |
| Sections | Stock, approvisionnement, fournisseurs (offres, délais, couverture des données CO₂e), environnement ; commercial marqué indisponible |
| Données manquantes | Source injoignable : section `UNAVAILABLE` avec les dernières valeurs connues marquées `stale` ; valeur absente : valeur nulle avec note, jamais zéro |
| Historique | `GET /kpis/history` pour les courbes d'évolution |
| Rapports | CSV (séparateur `;`, UTF-8 avec BOM) avec en-tête de période et de sources, neutralisation des formules de tableur, génération mensuelle planifiée |
| Tests | Collecteurs, résilience de la collecte, tableau de bord, CSV |

### 5.8 API Gateway

| Domaine | Contenu |
|---|---|
| Routage | `/api/core`, `/api/procurement`, `/api/sustainability`, `/api/analytics` vers les ports 8081 à 8084 (adresses surchargeables par variables d'environnement, prêtes pour Kubernetes) |
| CORS | Origines autorisées configurables (`GATEWAY_ALLOWED_ORIGINS`), `Content-Disposition` exposé pour le téléchargement des rapports |
| Traçabilité | `X-Request-Id` généré ou conservé s'il est sûr, transmis aux services et renvoyé au client |
| Erreurs | Service arrêté 503, délai dépassé 504, réponse invalide 502, route inconnue 404, au format des services ; aucun détail technique renvoyé |
| Délais | Connexion 3 s, réponse 15 s, 60 s pour Analytics (génération de rapports) |
| Tests | Filtre d'identifiant et gestionnaire d'erreurs ; scénario de bout en bout avec contrôles |

### 5.9 Frontend React/TypeScript

| Domaine | Contenu |
|---|---|
| Pages | Tableau de bord Analytics (sections, indicateurs, source, période, avertissements, rapport CSV), Stock (niveaux, mouvements, référentiel), Approvisionnement (demandes, comparaison pondérée des offres, commandes, réceptions, fournisseurs), Environnement (synthèse, saisies, seuils et alertes, émissions des achats, facteurs d'émission) |
| Données manquantes | Une valeur absente s'affiche « Non disponible » avec son explication, jamais « 0 » ; les facteurs de démonstration portent le badge « Valeur fictive » |
| Erreurs | Messages et champs de validation des services affichés tels quels, avec la référence de requête |
| Traçabilité | Nom d'utilisateur envoyé en `X-User` (aucune authentification) |
| Tests | Build TypeScript strict et 13 tests unitaires (formats, client d'API, erreurs) exécutés à la génération |
| Image | Build Node puis nginx non privilégié : fichiers statiques, proxy `/api` vers la passerelle, en-têtes de sécurité, route `/healthz` |

### 5.10 Module de ventes (Core Management V2)

| Domaine | Contenu |
|---|---|
| Base | Migration Flyway `V2__sales.sql` : `customer`, `customer_order`, `order_line`, séquence de numérotation `CMD-000001` |
| Clients | CRUD, code unique, désactivation refusée s'il reste des commandes en cours (brouillon ou confirmée) |
| Commandes | Statuts DRAFT, CONFIRMED, DELIVERED, CANCELLED ; transitions contrôlées (`OrderStatus.canTransitionTo`) ; modification possible en brouillon seulement ; une ligne par produit ; devise par commande (EUR par défaut) |
| Stock | Sortie à la **livraison** depuis l'entrepôt de la commande, une sortie par ligne avec la référence externe `ORDER-<numéro>` ; atomique (un stock insuffisant annule toute la livraison) ; rejouer la livraison ne touche pas au stock |
| Événement | Une livraison qui passe un produit sous son seuil publie `LowStockDetected` : la vente alimente le scénario de réapprovisionnement |
| Synthèse | `GET /sales/summary` : chiffre d'affaires par devise (commandes livrées, par date de livraison), commandes créées par statut, commandes en cours, 5 meilleurs produits par devise |
| Analytics | `SalesCollector` et section `COMMERCIAL` (migration Analytics `V2`) ; période sans livraison : valeurs nulles avec note, jamais zéro ; plus de section « Non disponible » ; rapport CSV inclus |
| Frontend | Page « Ventes » : commandes (filtre, création, modification, confirmation, livraison, annulation), clients |
| Tests | `OrderServiceTest`, `OrderStatusTest`, `SalesSummaryServiceTest`, rejeu de sortie dans `StockServiceTest`, `SalesCollectorTest`, tests du tableau de bord et du CSV ; 2 tests frontend ; scénario `scripts/test-sales-scenario.ps1` |

Choix retenus : la sortie de stock se fait à la livraison (pas de réservation à la confirmation) et le prix unitaire est saisi sur chaque ligne (le produit n'a pas de prix catalogue). Une commande livrée correspond à la « Vente » du cahier des charges.

### 5.11 Factures (Core Management V3)

| Domaine | Contenu |
|---|---|
| Base | Migration Flyway `V3__invoices.sql` : `invoice`, `invoice_line`, séquence `FAC-000001` ; index unique partiel : une seule facture non annulée par commande |
| Émission | `POST /invoices` depuis une commande **livrée** uniquement ; copie figée du client, du montant et des lignes (un changement de produit ou de client ne modifie pas une facture émise) ; échéance à 30 jours par défaut ou `paymentTermsDays` (0 à 365) |
| Idempotence | Refacturer une commande déjà facturée renvoie la facture existante (HTTP 200 au lieu de 201) ; la commande est verrouillée pendant l'émission |
| Cycle de vie | ISSUED, PAID, CANCELLED ; paiement rejouable sans changer la date de paiement ; une facture payée ne s'annule pas ; annuler une facture permet d'en émettre une nouvelle pour la même commande |
| Retard | Indicateur `overdue` calculé (facture émise dont l'échéance est dépassée), jamais stocké |
| Clients | Désactivation refusée s'il reste des factures émises non payées |
| Synthèse | `GET /sales/summary` complété : montants facturés (période, hors annulées), encaissés (période), reste à encaisser et factures en retard (à la date de collecte), par devise |
| Analytics | `sales.invoiced_amount`, `sales.paid_amount`, `sales.outstanding_amount`, `sales.overdue_invoices` ; sans facture : valeur nulle avec note, jamais zéro ; aucun changement de migration Analytics |
| Frontend | Bouton « Facturer » sur les commandes livrées, carte « Factures » (statut, retard, paiement, annulation) |
| Tests | `InvoiceServiceTest`, `InvoiceStatusTest`, `SalesSummaryServiceTest` complété, `SalesCollectorTest` complété, 1 test frontend ; scénario `scripts/test-invoicing-scenario.ps1` |

Hors périmètre : avoirs, TVA et mentions légales, numérotation sans trou, export PDF des factures, paiements partiels.

### 5.12 Procurement lot 2 : livraisons, évaluation, provenance

| Domaine | Contenu |
|---|---|
| Base | Migration Flyway `V3__deliveries_evaluations.sql` : `delivery`, `supplier_rating`, colonnes `lead_time_days`, `sent_at`, `expected_delivery_on` sur la commande, `delivery_id` et `lot_reference` sur la réception. Les commandes existantes reçoivent leur délai depuis l'offre ; leur date prévue reste vide (elle n'est pas inventée) |
| Date prévue | À l'envoi de la commande : date d'envoi + délai de l'offre retenue |
| Livraisons | Une commande peut avoir plusieurs livraisons (PLANNED, IN_TRANSIT, DELIVERED, CANCELLED) avec transporteur, numéro de suivi et date prévue (celle de la commande par défaut, modifiable) ; la somme des livraisons actives ne dépasse jamais le reste à recevoir ; expédition rejouable ; annuler une commande annule ses livraisons actives |
| Retard | `late` et `delayDays` calculés (livraison active dont la date prévue est dépassée, ou retard final d'une livraison reçue), jamais stockés |
| Réception | `deliveryId` et `lotReference` facultatifs ; recevoir une livraison la passe à DELIVERED ; une livraison d'une autre commande ou annulée est refusée |
| Évaluation | `GET /suppliers/{id}/evaluation` et `/suppliers/evaluations` : ponctualité (dernière réception comparée à la date prévue ; une commande ouverte en retard compte comme en retard), qualité (notes 1 à 5 des acheteurs, `POST /suppliers/{id}/ratings`, une note par commande) et fiabilité des données CO₂e (vérifiée 1,0, estimée 0,6, déclarée 0,3). Poids réglables (`procurement.evaluation.*`, 0,4 / 0,4 / 0,2 par défaut ; un poids à 0 désactive le critère) ; un critère sans donnée n'est jamais noté 0 : il est ignoré, les poids sont renormalisés et il apparaît dans `missingCriteria` |
| Provenance | `GET /products/{id}/provenance` : pays d'origine, parts de quantité reçue, fournisseur, transport, CO₂e et fiabilité, lots, d'après les quantités réellement reçues |
| Analytics | `procurement.deliveries_by_status`, `procurement.deliveries_late`, `suppliers.evaluation_score`, `suppliers.orders_late`, `suppliers.average_rating` (valeur nulle avec note quand la donnée manque) |
| Frontend | Page Approvisionnement : date prévue sur les commandes, carte « Suivi des livraisons » (planification, expédition, replanification, annulation), réception liée à une livraison avec numéro de lot, cartes « Évaluation des fournisseurs » et « Provenance des produits » |
| Tests | `DeliveryServiceTest`, `DeliveryStatusTest`, `SupplierScorerTest`, `ProvenanceServiceTest`, `OrderServiceTest` complété, collecteurs Analytics complétés, 1 test frontend ; scénario `scripts/test-delivery-scenario.ps1` |

Limites : la fiabilité CO₂e mesure la qualité des données fournies et non le niveau d'émissions (comparer des émissions entre produits différents n'aurait pas de sens) ; l'évaluation est calculée à la demande, sans historique des scores.

### 5.13 Analytics lot 2 : PDF, alertes, évolution, comparaison des fournisseurs

| Domaine | Contenu |
|---|---|
| Export PDF | `GET /reports/{id}/download?format=pdf` (CSV par défaut, autre format : 422) ; le PDF est reconstruit à la demande depuis l'instantané du rapport, avec libellés français, statut et source de chaque section, valeurs absentes en « Non disponible » (jamais zéro) ; rédacteur PDF maison sans dépendance externe (texte, tableaux, pagination, pied de page), contrôlé avec `qpdf` et `pdftotext` |
| Alertes | `GET /alerts?type=` : stock sous le seuil (critique si stock vide), livraisons en retard (critique à partir de 7 jours), factures échues, alertes environnementales ouvertes ; lecture en direct auprès des services, une source indisponible est signalée dans `unavailableSources` sans masquer les autres |
| Évolution | Courbe des indicateurs sur 7, 30 ou 90 jours à partir de l'historique des collectes ; une collecte sans valeur n'est pas tracée (jamais un zéro) ; au moins deux points nécessaires |
| Comparaison | Tableau des fournisseurs classé par note d'évaluation (note, retards, avis, délai, offres, CO₂e renseigné et vérifié) ; les critères manquants restent « Non disponible » |
| Frontend | Page « Alertes » (filtre par type, gravité), bouton « Rapport PDF du mois », cartes « Comparaison des fournisseurs » et « Évolution des indicateurs » sur le tableau de bord |
| Tests | `PdfDocumentTest`, `ReportPdfBuilderTest`, `AlertServiceTest`, 6 tests frontend (courbes, comparaison) ; scénario `scripts/test-reporting-scenario.ps1` |

Limites : le PDF utilise les polices standard (caractères hors jeu WinAnsi remplacés, ex. « CO₂e » devient « CO2e ») ; les alertes ne sont pas historisées ; le rapport mensuel planifié reste généré en CSV (le PDF se télécharge depuis le même rapport).

### 5.14 Emplacements de stockage (Core Management V4)

| Domaine | Contenu |
|---|---|
| Principe | Le stock par entrepôt reste la référence (ventes, réceptions, seuils, événements `LowStockDetected` inchangés). Les emplacements le **ventilent** : ce qui n'est pas rangé est « non affecté » (zone de réception). Invariant : somme des emplacements <= stock de l'entrepôt, tenu sous le verrou de la ligne de stock (produit, entrepôt) |
| Base | Migration Flyway `V4__storage_locations.sql` : `storage_location` (code unique par entrepôt), `location_stock`, `location_movement` (journal lié au mouvement de stock) ; aucune donnée existante à migrer : tout le stock actuel est « non affecté » |
| Emplacements | `GET/POST /warehouses/{id}/locations`, `PUT /locations/{id}`, `PATCH /locations/{id}/deactivate` (refusé s'il reste du stock) ; même code permis dans deux entrepôts |
| Rangement | `POST /stock/placements/moves` : de non affecté vers un emplacement, entre emplacements ou retour en non affecté ; refus si la quantité source est insuffisante, si source et destination sont identiques ou si un emplacement est d'un autre entrepôt ou désactivé |
| Entrées et sorties | `locationId` facultatif : entrée directement en emplacement ; sortie prise dans l'emplacement indiqué. Sans emplacement, la sortie (livraison de commande, transfert) prend d'abord le non affecté puis les emplacements par code croissant, de sorte que les flux existants n'ont pas à connaître les emplacements ; la destination d'un transfert et les réceptions achat arrivent en « non affecté » |
| Consultation | `GET /stock/placements` (total, non affecté et quantité par emplacement), `GET /stock/placements/movements` (journal paginé) |
| Frontend | Page Stock : champ « Emplacement » (facultatif) des entrées et sorties, carte « Emplacements de stockage » (création, désactivation, répartition, rangement) |
| Tests | `LocationStockAllocatorTest`, `PlacementServiceTest`, `LocationServiceTest`, `StockServiceTest` complété ; scénario `scripts/test-locations-scenario.ps1` |

Limites : pas de réservation par emplacement, pas de capacité ni de dimensions d'emplacement, pas de choix d'emplacement à la livraison d'une commande (prélèvement automatique), pas de transfert vers un emplacement précis d'un autre entrepôt (la destination est non affectée, puis on range).

### 5.15 Tests d'intégration (Testcontainers)

| Domaine | Contenu |
|---|---|
| Principe | Chaque service avec base de données démarre **un** conteneur `postgres:16-alpine` (même version que le cluster) pour toute l'exécution de ses tests ; Flyway rejoue toutes les migrations sur une base vide et Hibernate (`ddl-auto: validate`) contrôle le schéma obtenu contre les entités. Un écart comme le `smallint` de la note fournisseur échoue désormais à `mvnw test`, avant tout déploiement |
| Mise en œuvre | Dépendance `org.testcontainers:testcontainers` (version gérée par Spring Boot) ; classe de base `AbstractIntegrationTest` par service (conteneur générique, propriétés de connexion injectées dynamiquement, écouteurs RabbitMQ désactivés) ; aucun mot de passe ni port-forward nécessaire |
| Schéma | `*ApplicationTests` : le contexte démarre sur la base migrée et aucune migration n'est en attente |
| Requêtes réelles | Core : emplacements (rangement, sorties automatiques, transfert, journal, contraintes) et factures (numérotation, agrégats de la synthèse, annulation, index unique partiel) ; Procurement : notes et évaluation des fournisseurs (colonne `smallint`, contrainte 1 à 5) ; Analytics : contrainte des sections (dont COMMERCIAL) |
| Isolation | Tests `@Transactional` annulés en fin de test : aucune donnée ne persiste entre tests |
| Prérequis | Docker démarré. Sans Docker : `mvnw test "-Dtest=!*IntegrationTest,!*ApplicationTests"` |

Limites : RabbitMQ n'est pas démarré dans les tests (les consommateurs sont désactivés : les échanges d'événements restent couverts par les scénarios PowerShell) ; sustainability-management n'a pas encore de test de requête propre, seulement le contrôle de schéma ; chaque service démarre son propre PostgreSQL (quelques secondes de plus par service).

### 5.16 Conteneurisation et Helm

| Domaine | Contenu |
|---|---|
| Images | Un Dockerfile partagé pour les cinq applications Java (build Maven JDK 21 puis JRE alpine, utilisateur non administrateur, JVM bridée) et un Dockerfile pour l'interface |
| Chart `green-erp` 0.2.0 | Déploiement générique piloté par `values.yaml` (6 applications), ConfigMap des adresses, Secret des mots de passe, conteneur d'attente des dépendances, sondes de démarrage, de disponibilité et de vivacité |
| Ressources | Limites par composant dimensionnées pour 5,65 Go de RAM et 4 CPU (environ 3,6 Go de limites cumulées, 1,8 Go de demandes), pools de connexions réduits |
| Mise à jour | Rolling Update sans pod supplémentaire par défaut (`maxSurge: 0`), retour arrière avec `helm rollback` |
| Scripts | `build-images`, `deploy-local`, `test-platform` (options `-Persistence` et `-Upgrade`), `backup-databases` |
| Documentation | `docs/deploiement-kubernetes.md` : installation, accès, diagnostic, sauvegarde et restauration, mises à jour |

---

## 6. Points ouverts

### 6.1 Fonctionnel

- Avoirs, TVA, paiements partiels, export PDF des factures et numérotation sans trou ; retours de marchandises ; réservation de stock à la confirmation d'une commande ; prix catalogue des produits.
- Emplacements : capacité et dimensions, réservation par emplacement, choix de l'emplacement de prélèvement à la livraison, inventaire par emplacement.
- Évaluation : historique des scores, critère de prix, notifications de retard ; livraisons : suivi automatique par API de transporteur, alertes de retard.
- Annulation d'une commande d'achat : la demande reste au statut ORDERED ; une commande par demande, un produit par commande.
- Export PDF des rapports (CSV seul pour l'instant).

### 6.2 Technique

- Authentification (Keycloak) : l'utilisateur provient d'un en-tête `X-User` non vérifié ; la passerelle devra le remplacer par l'identité authentifiée.
- `LowStockDetected` est publié après commit sans outbox ; `GoodsReceived` utilise une outbox.
- Pas de reprise automatique sur les consommateurs RabbitMQ : un message en échec va dans la file `*.dlq`.
- HTTPS, limitation de débit, Ingress : à prévoir avant toute exposition hors poste local.
- Documentation OpenAPI (Springdoc, version compatible Spring Boot 4 à vérifier) ; tests d'intégration avec RabbitMQ réel et pour sustainability-management.
- Cluster à un seul nœud, une instance PostgreSQL et RabbitMQ : aucune haute disponibilité.

### 6.3 Données

- Les facteurs d'émission fournis sont fictifs (badge « Valeur fictive ») : à remplacer par des valeurs documentées avant toute présentation de résultats.
- Les sites et activités sont du texte libre ; les agrégations parcourent les données en mémoire (suffisant pour une PME).

---

## 7. Prochaines étapes

1. Compiler et tester (**Docker démarré**, les tests d'intégration lancent PostgreSQL) : `.\mvnw test` dans chaque service Maven, puis `npm test` dans `frontend` (23).
2. Valider la plateforme : `.\scripts\test-platform.ps1 -Upgrade`, puis contrôler la carte « Factures » et le tableau de bord dans l'interface.
3. Fusionner `feature/invoicing` dans `main` (Pull Request).
4. Valider le lot 2 de la phase 4 : `.\scripts\test-delivery-scenario.ps1`.
5. Valider le lot 2 d'Analytics : `.\scripts\test-reporting-scenario.ps1`.
6. Valider les emplacements de stockage : `.\scripts\test-locations-scenario.ps1`.
7. Valider les tests d'intégration : `.\mvnw test` dans les quatre services avec base de données.
8. Compléments : OpenAPI, CI avec GitHub Actions (les runners GitHub fournissent Docker), authentification Keycloak.

---

## 8. Commandes utiles

```powershell
kubectl get pods -n green-erp
kubectl logs deploy/core-management -n green-erp
kubectl port-forward -n green-erp svc/frontend 3000:3000
helm history green-erp
.\scripts\backup-databases.ps1
```

Développement local (sans Kubernetes) : `mvnw spring-boot:run` dans chaque service, avec les port-forwards PostgreSQL et RabbitMQ, et `npm run dev` dans `frontend` (proxy vers la passerelle sur le port 8080).
