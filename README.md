# Plateforme de Covoiturage

Une application backend robuste développée avec **Spring Boot 4 / Java 21** pour la gestion de covoiturage (trajets, conducteurs, passagers, réservations et véhicules).

---

## Sommaire

- [Fonctionnalités & Domaine](#fonctionnalités--domaine)
- [Technologies Utilisées](#technologies-utilisées)
- [Prérequis](#prérequis)
- [Configuration de l'Environnement](#configuration-de-lenvironnement)
- [Démarrage Rapide](#démarrage-rapide)
  - [Avec Docker & Docker Compose (Recommandé)](#avec-docker--docker-compose-recommandé)
  - [En Local (Maven)](#en-local-maven)
- [Modèle de Données](#modèle-de-données)
- [Structure du Projet](#structure-du-projet)

---

## Fonctionnalités & Domaine

L'application permet la gestion complète d'une plateforme de covoiturage :

- **Utilisateurs & Rôles** :
  - **Conducteurs (`Driver`)** : Informations personnelles et permis de conduire.
  - **Passagers (`Passenger`)** : Réservation et participation aux trajets.
  - **Comptes (`UserAccount`)** : Authentification par e-mail et mot de passe haché (BCrypt), avec un rôle `DRIVER` ou `PASSENGER` lié au profil correspondant.
- **Véhicules (`Vehicle`)** : Association avec un conducteur, gestion de la marque, modèle, plaque d'immatriculation et capacité de passagers.
- **Trajets (`Trip`)** :
  - Définition des villes de départ et d'arrivée, date et heure de départ, places disponibles.
  - Gestion des statuts : `PUBLISHED`, `FULL`, `COMPLETED`, `CANCELLED`.
  - Points d'arrêt intermédiaires (`StopPoint`) avec ordre de passage, horaire et tarification.
- **Réservations (`Reservation`)** :
  - Réservation par un passager pour un trajet spécifique.
  - Définition du point de montée et de dépose, nombre de places réservées et montant total.
  - Statuts : `CONFIRMED`, `CANCELLED`.

---

## Technologies Utilisées

- **Langage** : Java 21
- **Framework** : Spring Boot 4.1.2 (Spring Data JPA, Spring Web MVC, Spring Security, Bean Validation)
- **Base de données** : PostgreSQL 18 (production / docker), H2 Database (tests / local dev)
- **Mapping & Utilitaires** : MapStruct 1.5.5, Lombok
- **Conteneurisation** : Docker, Docker Compose

---

## Prérequis

- [Java 21 JDK](https://adoptium.net/) (si exécution locale)
- [Docker](https://docs.docker.com/get-docker/) & [Docker Compose](https://docs.docker.com/compose/)

---

## Configuration de l'Environnement

Un fichier exemple [.env.example](.env.example) est fourni à la racine. Créez un fichier `.env` si ce n'est pas déjà fait :

```bash
cp .env.example .env
```

Variables d'environnement disponibles :

| Variable | Description | Valeur par défaut |
|---|---|---|
| `POSTGRES_DB` | Nom de la base PostgreSQL | `covoiturage` |
| `POSTGRES_USER` | Utilisateur de la base de données | `covoiturage` |
| `POSTGRES_PASSWORD` | Mot de passe de la base | `covoiturage` |
| `POSTGRES_PORT` | Port PostgreSQL (hôte) | `5432` (exposé en `5433` via docker-compose) |
| `DB_HOST` | Hôte de la base de données | `covoiturage-db` (docker) ou `localhost` |
| `DB_PORT` | Port de connexion à la base | `5432` |
| `DB_NAME` | Nom de la base de données | `covoiturage` |
| `DB_USER` | Utilisateur de connexion Spring | `covoiturage` |
| `DB_PASSWORD` | Mot de passe de connexion Spring | `covoiturage` |
| `APP_PORT` | Port interne Spring Boot | `8080` (exposé sur `8081` sur l'hôte) |
| `SPRING_PROFILES_ACTIVE` | Profil Spring actif | `dev` |
| `TZ` | Fuseau horaire de l'application | `Africa/Casablanca` |

---

## Démarrage Rapide

### Avec Docker & Docker Compose (Recommandé)

1. **Construire et lancer l'application, Elasticsearch, Kibana et Filebeat** :
   ```bash
   docker compose up -d --build
   ```
   L'application tourne en mode développement : le conteneur `app` utilise
   l'étape `dev` du `Dockerfile` (Maven + JDK), monte `./src` et exécute
   `mvn spring-boot:run`. Aucune compilation sur la machine hôte n'est
   nécessaire, et **Spring Boot DevTools est actif** (redémarrage automatique
   dès que les classes sont recompilées). Filebeat transfère automatiquement
   `/var/log/covo/app.log` vers Elasticsearch dans les index
   `covoiturage-app-*`.

2. **Vérifier l'état des conteneurs** :
   ```bash
   docker compose ps
   ```

3. **Accéder aux services** :
   - **API Backend** : [http://localhost:8081](http://localhost:8081)
   - **PostgreSQL** : `localhost:5433` (identifiants définis dans `.env`)
   - **Elasticsearch** : [http://localhost:9200](http://localhost:9200)
   - **Kibana** : [http://localhost:5601](http://localhost:5601)
   - Dans Kibana, crée une data view `covoiturage-app-*` pour consulter les logs.
     Elasticsearch et Kibana sont configurés sans authentification pour le
     développement local et leurs ports sont liés à `127.0.0.1`.

4. **Après une modification du code Java** — recompiler et redémarrer :
   ```bash
   docker compose restart app
   ```
   Ou déclencher uniquement la recompilation (DevTools redémarre seul) :
   ```bash
   docker compose exec app mvn -q compile
   ```

5. **Consulter les logs** :
   ```bash
   docker compose logs -f app
   ```
   Pour vérifier l'expédition et l'indexation :
   ```bash
   docker compose logs -f filebeat
   curl "http://localhost:9200/covoiturage-app-*/_search?pretty"
   ```

6. **Arrêter les conteneurs** :
   ```bash
   docker compose down
   ```

7. **Repartir d'une base vierge** (supprime aussi le volume PostgreSQL) :
   ```bash
   docker compose down -v
   ```

8. **Image de production** (jar + JRE, sans DevTools) :
   ```bash
   docker build --target runtime -t covoiturage:prod .
   ```

---

### En Local (Maven)

1. **Démarrer uniquement la base de données PostgreSQL** :
   ```bash
   docker compose up -d db
   ```

2. **Lancer l'application Spring Boot** :
   ```bash
   ./mvnw spring-boot:run
   ```

---

### Authentification de l'API

Dans Postman, sélectionnez **Basic Auth** pour les routes protégées. Utilisez
l'adresse e-mail et le mot de passe d'un compte `UserAccount` enregistré dans
PostgreSQL. Spring Security charge le compte par e-mail et vérifie le mot de
passe haché avec BCrypt. Les rôles donnent les autorités `ROLE_DRIVER` et
`ROLE_PASSENGER`. Seules les routes sous `/api/auth/**` sont publiques.
Envoyez les identifiants à chaque requête : l'API ne crée pas de session.
Utilisez HTTPS si vous accédez à l'API en dehors de votre machine.

L'inscription est publique. Utilisez les exemples de la
[collection Postman](postman/Covoiturage.postman_collection.json) :

| Route | Champs JSON requis |
|---|---|
| `POST /api/auth/register/driver` | `firstName`, `lastName`, `email`, `phone`, `licenseNumber`, `password` |
| `POST /api/auth/register/passenger` | `firstName`, `lastName`, `email`, `phone`, `password` |

Le mot de passe doit faire au moins 8 caractères et au plus 72 octets en UTF-8.
La route détermine le rôle (`DRIVER` ou `PASSENGER`). Une inscription réussie
renvoie `201` avec le profil, sans mot de passe ni hachage. Une adresse déjà
utilisée renvoie `409` et une demande invalide renvoie `400`.
Les anciens `POST /api/drivers` et `POST /api/passengers` sont retirés.
Les profils installés avant l'inscription ne reçoivent pas automatiquement de compte.

Dans Postman, envoyez dans l’ordre les requêtes de la collection
**Covoiturage Auth** : inscription conducteur (`201`), inscription passager
(`201`), puis vérification de Basic Auth avec des identifiants valides (`200`),
absents (`401`) et incorrects (`401`). Il n’y a pas de route de connexion
séparée : les identifiants sont vérifiés sur la recherche de trajets protégée.
Pour rejouer les inscriptions, changez les e-mails et le numéro de permis.
Actualisez les deux en-têtes `Authorization` avec `Basic ` suivi de
`email:motDePasse` encodé en Base64. Utilisez un mot de passe différent pour
le scénario d’échec.

---

## Modèle de Données

```mermaid
classDiagram
    class User {
        <<abstract>>
        -Long id
        -String firstName
        -String lastName
        -String email
        -String phone
    }

    class Driver {
        -String licenseNumber
    }

    class Passenger

    class UserAccount {
        -Long id
        -String email
        -String passwordHash
        -UserRole role
    }

    class UserRole {
        <<enumeration>>
        DRIVER
        PASSENGER
    }

    class Vehicle {
        -Long id
        -String brand
        -String model
        -String licensePlate
        -String color
        -Integer passengerCapacity
    }

    class Trip {
        -Long id
        -String departureCity
        -String arrivalCity
        -LocalDateTime departureDate
        -Integer offeredSeats
        -TripStatus status
        -List~StopPoint~ stopPoints
    }

    class StopPoint {
        -Long id
        -String city
        -Integer stopOrder
        -LocalDateTime passingTime
        -BigDecimal priceFromDeparture
    }

    class Reservation {
        -Long id
        -String boardingPoint
        -String dropOffPoint
        -Integer numberOfSeats
        -BigDecimal totalAmount
        -LocalDateTime reservationDate
        -ReservationStatus status
    }

    User <|-- Driver
    User <|-- Passenger

    UserAccount "0..1" -- "0..1" Driver : profile
    UserAccount "0..1" -- "0..1" Passenger : profile

    Driver "1" -- "0..*" Vehicle : owns
    Driver "1" -- "0..*" Trip : drives
    Vehicle "1" -- "0..*" Trip : used_for
    Trip "1" *-- "2..*" StopPoint : contains
    Trip "1" -- "0..*" Reservation : has
    Passenger "1" -- "0..*" Reservation : books
```

> **`User` est une classe `@MappedSuperclass`** : elle ne crée pas de table.
> Ses attributs sont hérités par `Driver` et `Passenger` (ils ne sont donc pas
> répétés ici), et physiquement dupliqués dans les colonnes de `drivers` et
> `passengers`. Seul `Driver` ajoute `licenseNumber`.
>
> **`UserAccount`** est l'entité d'authentification (table `user_accounts`) :
> e-mail unique, mot de passe haché (`password_hash`), rôle `UserRole.DRIVER` ou
> `UserRole.PASSENGER`, et lien `@OneToOne` vers le profil correspondant.
> L’inscription assigne le rôle et le profil ensemble.

---

## Structure du Projet

```text
covoiturage/
├── compose.yml              # Application, PostgreSQL, Elasticsearch, Kibana, Filebeat
├── Dockerfile               # Image Docker pour le déploiement du conteneur Spring Boot
├── .env.example             # Modèle des variables d'environnement
├── pom.xml                  # Dépendances Maven et configuration du build
├── docker/filebeat/         # Configuration d'expédition des logs vers Elasticsearch
├── documents/               # Documentation et brief fonctionnel
│   ├── brief-*.pdf
│   └── shema.txt
└── src/
    ├── main/
    │   ├── java/com/youcode/covoiturage/
    │   │   ├── CovoiturageApplication.java
    │   │   ├── entity/      # Entités JPA (User, Driver, Passenger, UserAccount, Vehicle, Trip, etc.)
    │   │   └── enums/       # Énumérations métier (UserRole, TripStatus, ReservationStatus)
    │   └── resources/
    │       ├── application.properties
    │       └── application-dev.properties
    └── test/                # Tests unitaires et d'intégration
```
