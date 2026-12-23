# Sécurité de GreenERP

## Authentification
Keycloak (realm `greenerp`), flux Authorization Code avec PKCE. La passerelle transmet le jeton ; chaque service le valide.

## Rôles
Tout utilisateur connecté peut consulter. `ADMIN` peut tout modifier.

| Rôle | Modification |
|---|---|
| `STOCK` | produits, catégories, entrepôts, emplacements, stock |
| `SALES` | clients, commandes clients, factures |
| `PURCHASING` | approvisionnement |
| `ENVIRONMENT` | données environnementales |
| `MANAGEMENT` | rapports et collectes |

## Comptes techniques
- `greenerp-analytics` : lecture des services par Analytics (secret dans `values-light.yaml`).
- `greenerp-tests` (rôle `ADMIN`) et `greenerp-reader` : tests uniquement, à supprimer avant toute exposition.

## HTTPS
Accès : `https://localhost:3443`. Certificat local créé avec `mkcert`, fourni par le Secret `greenerp-tls`, jamais versionné.

## Limites
Keycloak tourne en mode `start-dev`. Le trafic interne au cluster reste en HTTP. Pas de limitation de débit.
