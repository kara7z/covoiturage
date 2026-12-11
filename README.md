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
| `POSTGRES_PORT` | Port PostgreSQL (hôte) | `5432` |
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

1. **Construire et lancer les conteneurs (Base de données + Application)** :
   ```bash
   docker compose up -d --build
   ```
   L'application tourne en mode développement : le conteneur `app` utilise
   l'étape `dev` du `Dockerfile` (Maven + JDK), monte `./src` et exécute
   `mvn spring-boot:run`. Aucune compilation sur la machine hôte n'est
   nécessaire, et **Spring Boot DevTools est actif** (redémarrage automatique
   dès que les classes sont recompilées).

2. **Vérifier l'état des conteneurs** :
   ```bash
   docker compose ps
   ```

3. **Accéder aux services** :
   - **API Backend** : [http://localhost:8081](http://localhost:8081)
   - **PostgreSQL** : `localhost:5432` par défaut (identifiants définis dans `.env`)
   - **Elasticsearch** : [http://localhost:9200](http://localhost:9200)
   - **Kibana** : [http://localhost:5601](http://localhost:5601)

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
   Les logs fichier sont structures en JSON; Filebeat les envoie dans
   Elasticsearch sous `covoiturage-app-*`. Kibana est disponible sur
   `http://localhost:5601`; les evenements d'audit exposent notamment
   `event.action`, `environment`, `userId`, `userRole`, `endpoint`,
   `httpStatus`, `tripId` et `reservationId`.
   Les recherches Kibana et les scenarios de verification sont documentes dans
   [documents/observability.md](documents/observability.md); les objets Kibana
   peuvent etre importes depuis `documents/covoiturage-observability.ndjson`.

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
├── compose.yml              # Configuration Docker Compose (App + PostgreSQL)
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
