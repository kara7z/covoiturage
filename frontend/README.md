# Frontend

This project was generated using [Angular CLI](https://github.com/angular/angular-cli) version 22.3.2.

## Development server

Start the Spring Boot API on `http://localhost:8081` by following the
[project setup](../README.md#démarrage-rapide). Then, from `frontend/`, run:

```bash
npm ci
npm start
```

Open `http://localhost:4200/`. `ng serve` forwards `/api` requests to Spring
Boot using `proxy.conf.json`. If the API uses a different port, update that
file and restart Angular. If the Docker frontend is already using port 4200,
run `npm start -- --port 4201` instead.

The list loads the [public trip API](../README.md#public-trip-list) and shows an
empty state when the database has no trips.

## Project structure

- `src/app/core/models/`: one file per trip, stop, driver, and vehicle model.
- `src/app/core/services/`: `TripService` handles HTTP and trip-list state.
- `src/app/features/trips/`: trip components and the trip status pipe. Trip filters
  and trip details belong here as they are implemented.
- `src/app/shared/components/`: reusable UI, starting with the application header.
- `src/environments/environment.ts`: the frontend uses a relative `/api` base URL
  in both local development and Docker.

## Code scaffolding

Angular CLI includes powerful code scaffolding tools. To generate a new component, run:

```bash
ng generate component component-name
```

For a complete list of available schematics (such as `components`, `directives`, or `pipes`), run:

```bash
ng generate --help
```

## Building

To build the project run:

```bash
ng build
```

This will compile your project and store the build artifacts in the `dist/` directory. By default, the production build optimizes your application for performance and speed.

## Running unit tests

To execute unit tests with the [Vitest](https://vitest.dev/) test runner, use the following command:

```bash
ng test
```

## Running end-to-end tests

For end-to-end (e2e) testing, run:

```bash
ng e2e
```

Angular CLI does not come with an end-to-end testing framework by default. You can choose one that suits your needs.

## Additional Resources

For more information on using the Angular CLI, including detailed command references, visit the [Angular CLI Overview and Command Reference](https://angular.dev/tools/cli) page.
