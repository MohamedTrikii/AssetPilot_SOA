# Sprint 2 — Ibrahim Ben Abdallah (Warranty Service, SOAP)

**Période :** 23/11 → 29/11/2026 · **Suivi 2 :** 29/11

## 1. Suivi 2 : ce que tu présentes

| Point du Suivi 2 | À montrer | Éléments |
|---|---|---|
| Contract-first | `warranty.xsd` écrit avant le code ; classes JAXB générées ; WSDL généré : `http://localhost:8083/ws/warranties.wsdl` | US-006 ✅ |
| Deux opérations | `CheckWarranty` et `GetWarrantyDetails` (Postman, dossier 6) | US-017, US-018 ✅ |
| **SOAP Fault** | Garantie inexistante (AST-005) → Fault `WARRANTY_NOT_FOUND` avec l'élément `ServiceFault` dans `<detail>` ; requête invalide → `INVALID_WARRANTY_REQUEST` | US-019 ✅ |
| Appel réel REST → SOAP | `GET /api/v1/equipments/1/warranty` → l'Asset Service appelle le Warranty Service via `WebServiceTemplate` | US-020 ✅ |

**Questions à préparer :** pourquoi SOAP ici (interopérabilité avec un partenaire ou un système hérité, contrat strict) ; contract-first et code-first ; rôle du XSD et du WSDL ; structure d'un SOAP Fault (`faultcode`, `faultstring`, `detail`) ; comment l'Asset Service traduit un Fault en HTTP 404/400.

## 2. Cette semaine

- [ ] Relire la PR #10 (`feature/resilience4j`) : elle modifie le client SOAP de l'Asset Service
- [ ] Vérifier que le Fault `WARRANTY_NOT_FOUND` s'affiche correctement dans Postman via la Gateway

## 3. Sprints suivants

| Sprint | ID | Tâche | Pts | Complexité | Branche suggérée |
|---|---|---|---:|---|---|
| S3 | **US-052** | Opération SOAP `RegisterWarranty` (XSD d'abord) — 🔴 bloque US-055 | 5 | ⭐⭐⭐ | `feature/soap-register-warranty` |
| S3 | **US-053** | Opération SOAP `ListExpiringWarranties` — 🔴 bloque US-060 (Yessine) | 3 | ⭐⭐ | `feature/soap-expiring-warranties` |
| S3 | US-027 | Collection Postman et scripts curl / grpcurl | 2 | ⭐ | `feature/postman` |
| S3 | US-025 | Tests unitaires : partie Warranty | — | ⭐ | `feature/unit-tests-warranty` |
| S4 | US-055 | Appel Asset → Warranty `RegisterWarranty` | 5 | ⭐⭐⭐ | `feature/asset-register-warranty` |
| S4 | US-050 | Exécution automatique de la collection Postman (Newman) | 3 | ⭐⭐ | `feature/newman` |
| S4 | US-030 | Configuration et Actuator : partie Warranty | — | ⭐ | — |
| S5 | US-056 | Schéma d'architecture final | 2 | ⭐ | `docs/architecture-diagram` |
| S5 | US-033 / 034 / 035 | README, rapport et démo, en équipe | — | — | — |

À chaque modification du XSD, pense à **resynchroniser la copie** dans `asset-service/src/main/resources/contracts/warranty.xsd`.
Mohamed fera US-054 (intercepteurs SOAP) sur ton service : relis cette PR.

## 4. Innovation et créativité (en plus du minimum)

Les tâches ci-dessus sont ton **travail minimum**. Chaque innovation que tu réalises s’ajoute en plus à ta contribution : attribue-la-toi avant de commencer (`node scripts/backlog/backlog.mjs set <ID> --assignee <toi> --status in-progress`).

À choisir dans le backlog quand l'essentiel avance bien (par exemple US-041 Testcontainers ou US-039 CI).
