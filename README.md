# Plateforme de Covoiturage

[![Build and publish](https://github.com/kara7z/covoiturage/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/kara7z/covoiturage/actions/workflows/ci.yml)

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
  - [Public trip list](#public-trip-list)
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
| `POSTGRES_PASSWORD` | Mot de passe PostgreSQL pour Docker Compose | Obligatoire |
| `POSTGRES_PORT` | Port PostgreSQL (hôte) | `5433` |
| `DB_HOST` | Hôte de la base de données | `db` (Docker) ou `localhost` |
| `DB_PORT` | Port de connexion à la base | `5432` |
| `DB_NAME` | Nom de la base de données | `covoiturage` |
| `DB_USER` | Utilisateur de connexion Spring | `covoiturage` |
| `DB_PASSWORD` | Mot de passe de connexion Spring | Défini par `POSTGRES_PASSWORD` dans Compose |
| `APP_HOST_PORT` | Port HTTP exposé sur l’hôte par Docker Compose | `8081` |
| `FRONTEND_PORT` | Port HTTP du frontend Angular sur l’hôte | `4200` |
| `APP_PORT` | Port Spring Boot en lancement local (Compose utilise `8080` en interne) | `8080` |
| `JWT_SECRET` | Secret de signature JWT ; fournissez au moins 32 octets aléatoires | Obligatoire |
| `ACCESS_TOKEN_EXPIRATION_MS` / `REFRESH_TOKEN_EXPIRATION_MS` | Durée de vie des jetons en millisecondes | `900000` / `604800000` |
| `SPRING_PROFILES_ACTIVE` | Profil Spring ; `dev` charge les données de démonstration existantes | Aucun |
| `TZ` | Fuseau horaire de l'application | `Africa/Casablanca` |

---

## Démarrage Rapide

### Avec Docker & Docker Compose (Recommandé)

1. **Préparer `.env`** : copiez `.env.example`, puis remplacez les valeurs d’exemple du mot de passe PostgreSQL et du secret JWT. Ne commitez pas `.env`.

2. **Construire et lancer les conteneurs (PostgreSQL + API Spring Boot + frontend Angular)** :
   ```bash
   docker compose up -d --build
   ```
   L’API attend que PostgreSQL soit prêt. Nginx sert le frontend Angular et transmet les requêtes `/api/` à Spring Boot.

3. **Vérifier l'état des conteneurs** :
   ```bash
   docker compose ps
   ```

4. **Accéder aux services** :
   - **Frontend Angular** : [http://localhost:4200](http://localhost:4200)
   - **API Backend** : [http://localhost:8081](http://localhost:8081)
   - **PostgreSQL** : `localhost:5433` par défaut (identifiants définis dans `.env`)

5. **Reconstruire après une modification du code** :
   ```bash
   docker compose up -d --build app       # Java
   docker compose up -d --build frontend  # Angular
   ```

6. **Consulter les logs** :
   ```bash
   docker compose logs -f app
   ```

7. **Arrêter les conteneurs** :
   ```bash
   docker compose down
   ```

8. **Repartir d'une base vierge** (supprime aussi le volume PostgreSQL) :
   ```bash
   docker compose down -v
   ```

9. **Image de production** (jar + JRE, sans DevTools) :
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
   export DB_PORT=5433
   # Export DB_PASSWORD and JWT_SECRET using the values configured in .env.
   ./mvnw spring-boot:run
   ```

---

### Authentification de l'API

Les routes métier protégées utilisent un **Access Token JWT** dans
`Authorization: Bearer <accessToken>`. Les routes d'authentification publiques
sont l'inscription, la connexion, le renouvellement et la déconnexion. L'API
n'utilise pas de session serveur.

| Route | Corps JSON | Résultat |
|---|---|---|
| `POST /api/auth/login` | `{"email":"...","password":"..."}` | `200` avec `accessToken`, `refreshToken`, `tokenType` et `expiresIn` |
| `POST /api/auth/refresh` | `{"refreshToken":"..."}` | `200` avec deux nouveaux jetons; l'ancien refresh token devient inutilisable |
| `POST /api/auth/logout` | `{"refreshToken":"..."}` | `204`; le refresh token est révoqué |

L'Access Token expire après 15 minutes par défaut. Le Refresh Token expire après
7 jours et est stocké en base uniquement sous forme de hachage. Chaque
renouvellement remplace le Refresh Token; utilisez toujours le nouveau.
Un Refresh Token n'est pas accepté comme Bearer Token.

Les durées et la clé de signature peuvent être configurées dans l'environnement :
`ACCESS_TOKEN_EXPIRATION_MS`, `REFRESH_TOKEN_EXPIRATION_MS` et `JWT_SECRET`.
Remplacez la clé locale par une valeur aléatoire forte avant tout déploiement.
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

Importez la collection **Covoiturage Auth** pour l'API locale sur
`http://localhost:8081`. Inscrivez un conducteur et un passager dans **Auth**,
puis suivez **Vehicles**, **Trips** et **Reservations**.
Les corps JSON contiennent des exemples prêts à modifier. Copiez les identifiants
et jetons directement dans l'URL, le corps JSON ou l'onglet **Authorization**
selon la description de chaque requête. La collection couvre
la rotation, la déconnexion et les réponses `401` et `403`. Gardez le test du
jeton expiré dans **Auth** pour la fin. Les vérifications d'accès aux ressources
d'un autre compte du même rôle sont couvertes par les tests MockMvc.

### Public trip list

`GET /api/trajets` requires no bearer token. It returns HTTP `200` and an array
of persisted trips ordered by departure date and ID (`[]` when there are none).

| JSON fields | Meaning |
|---|---|
| `id`, `departureCity`, `arrivalCity`, `departureDate` | Trip ID, endpoints, and local departure date and time (ISO 8601, no offset) |
| `price`, `remainingSeats`, `status` | Full-route fare per seat in DH, offered seats minus confirmed seats (minimum zero), and the backend status (`PUBLISHED`, `FULL`, `COMPLETED`, or `CANCELLED`) |
| `driverName`, `vehicleBrand`, `vehicleModel` | Display fields for the trip detail screen |
| `stopPoints` | Stops in ascending `stopOrder`, with `id`, `tripId`, `city`, local `passingTime`, and cumulative `priceFromDeparture` in DH |

The frontend can render the detail screen from the selected list item and calculate
the segment fare as `(drop-off priceFromDeparture - pickup priceFromDeparture) × seats`.
The existing `/api/trips/search` and `/api/trips/{id}` routes still require authentication.

---

## Simulated payments

All four endpoints require a passenger Bearer token. Payments use the reservation’s stored amount in DH, with two decimal places. There is no real payment provider and the API does not accept card details.

| Method | Endpoint | Behavior |
|---|---|---|
| `POST` | `/api/payments` | Submit `{"reservationId": 42, "mode": "CARTE"}` (or `ESPECES`). The owner of a confirmed reservation receives `201` and a `PAYE` payment. |
| `GET` | `/api/payments/{id}` | Retrieve one payment as its owner. |
| `GET` | `/api/payments/my-payments?page=0&size=20` | List your payments, newest first. Returns `content` and `page` metadata. |
| `POST` | `/api/payments/{id}/refund` | After cancellation, refund a `PAYE` payment and return `200` with `REMBOURSE`. |

Errors use the existing API format: `400` for invalid input, `401` for a missing or invalid token, `403` for role or ownership restrictions, `404` for a missing reservation/payment, and `409` for a duplicate payment or a state that does not allow the action.

To run the ten validation scenarios, import the [Postman collection](postman/Covoiturage.postman_collection.json) and run **Brief 3 — Payment validation** in the Collection Runner. It registers disposable accounts, creates the trip and reservations, and checks the responses in order. Set `paymentBaseUrl` if the API runs on a different port. The payment classes are shown in the [UML diagram](documents/payment-class-diagram.svg).

## Continuous integration and Docker Hub

Run `./mvnw verify` locally. It runs the unit, MVC, repository, and integration tests and generates the payment coverage report at `target/site/jacoco/index.html`. The build requires at least 81% JaCoCo instruction coverage for the payment package.

The [GitHub source repository](https://github.com/kara7z/covoiturage) runs the [GitHub Actions workflow](https://github.com/kara7z/covoiturage/actions/workflows/ci.yml) on pushes and pull requests and provides the report as the `payment-jacoco` artifact. After verification succeeds on a push to `main`, it builds the Docker image and pushes two tags: `latest` and the full commit SHA.

Set the repository variable `DOCKERHUB_IMAGE` to the image name (`<namespace>/<repository>`) and the GitHub Actions secrets `DOCKERHUB_USERNAME` and `DOCKERHUB_TOKEN`. Use a Docker Hub access token with write permission, not the account password. Once the first publish succeeds, the image is at `https://hub.docker.com/r/<namespace>/<repository>/tags`.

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
        -boolean enabled
    }

    class RefreshToken {
        -Long id
        -String tokenHash
        -Instant expiresAt
        -boolean revoked
        -Instant createdAt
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

    class TripStatus {
        <<enumeration>>
        PUBLISHED
        FULL
        COMPLETED
        CANCELLED
    }

    class ReservationStatus {
        <<enumeration>>
        CONFIRMED
        CANCELLED
    }

    User <|-- Driver
    User <|-- Passenger
    UserAccount "0..1" -- "0..1" Driver : driver profile
    UserAccount "0..1" -- "0..1" Passenger : passenger profile
    UserAccount "1" -- "0..*" RefreshToken : refresh tokens
    UserAccount ..> UserRole
    Driver "1" -- "0..*" Vehicle : owns
    Driver "1" -- "0..*" Trip : drives
    Vehicle "1" -- "0..*" Trip : used for
    Trip "1" *-- "2..*" StopPoint : stop points
    Trip "1" -- "0..*" Reservation : reservations
    Passenger "1" -- "0..*" Reservation : books
    Trip ..> TripStatus
    Reservation ..> ReservationStatus
```

[Télécharger le diagramme en SVG](documents/shema.svg).

> **`User` est une classe `@MappedSuperclass`** : elle ne crée pas de table.
> Ses attributs sont hérités par `Driver` et `Passenger` (ils ne sont donc pas
> répétés ici), et physiquement dupliqués dans les colonnes de `drivers` et
> `passengers`. Seul `Driver` ajoute `licenseNumber`.
>
> **`UserAccount`** est l'entité d'authentification (table `user_accounts`) :
> e-mail unique, mot de passe haché (`password_hash`), rôle `UserRole.DRIVER` ou
> `UserRole.PASSENGER`, et lien `@OneToOne` vers le profil correspondant.
> L’inscription assigne le rôle et le profil ensemble.
> Un compte peut avoir plusieurs `RefreshToken` ; chaque jeton appartient à un seul
> compte et seule son empreinte est stockée.

---

## Structure du Projet

```text
covoiturage/
├── docker-compose.yml       # Configuration Docker Compose (App + PostgreSQL)
├── Dockerfile               # Image Docker pour le déploiement du conteneur Spring Boot
├── .env.example             # Modèle des variables d'environnement
├── pom.xml                  # Dépendances Maven et configuration du build
├── documents/               # Documentation et brief fonctionnel
│   ├── brief-*.pdf
│   ├── shema.txt            # Modèle de données (texte)
│   └── shema.svg            # Diagramme de classes exporté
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
