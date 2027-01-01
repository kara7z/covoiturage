import { HttpClient } from '@angular/common/http';
import { computed, DestroyRef, inject, Injectable, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { map } from 'rxjs';
import { environment } from '../../../environments/environment';
import type { Trip } from '../models/trip.model';

interface TripResponse extends Omit<Trip, 'driver' | 'vehicle'> {
  driverName: string;
  vehicleBrand: string;
  vehicleModel: string;
}

type TripListState =
  | { status: 'idle' | 'loading' }
  | { status: 'success'; trips: readonly Trip[] }
  | { status: 'error'; message: string };

const emptyFilters = { departureCity: '', arrivalCity: '' };

function normalizeCity(city: string): string {
  return city.trim().toLowerCase();
}

function matchesRoute(trip: Trip, departureCity: string, arrivalCity: string): boolean {
  let foundDeparture = false;

  for (const stop of trip.stopPoints) {
    const city = normalizeCity(stop.city);
    if (foundDeparture && (!arrivalCity || city === arrivalCity)) {
      return true;
    }
    if (!departureCity || city === departureCity) {
      foundDeparture = true;
    }
  }

  return false;
}

@Injectable({ providedIn: 'root' })
export class TripService {
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);
  private readonly state = signal<TripListState>({ status: 'idle' });
  private readonly selectedCities = signal(emptyFilters);

  readonly filters = this.selectedCities.asReadonly();
  readonly loading = computed(() => this.state().status === 'loading');
  readonly error = computed(() => {
    const state = this.state();
    return state.status === 'error' ? state.message : null;
  });
  readonly trips = computed(() => {
    const state = this.state();
    return state.status === 'success' ? state.trips : [];
  });
  readonly cityOptions = computed(() => {
    const cities = new Map<string, string>();
    for (const trip of this.trips()) {
      for (const stop of trip.stopPoints) {
        const key = normalizeCity(stop.city);
        if (!cities.has(key)) {
          cities.set(key, stop.city);
        }
      }
    }
    return Array.from(cities.values()).sort((first, second) => first.localeCompare(second));
  });
  readonly filteredTrips = computed(() => {
    const trips = this.trips();
    const { departureCity, arrivalCity } = this.filters();
    if (!departureCity && !arrivalCity) {
      return trips;
    }

    const departure = normalizeCity(departureCity);
    const arrival = normalizeCity(arrivalCity);
    return trips.filter((trip) => matchesRoute(trip, departure, arrival));
  });

  setDepartureCity(departureCity: string): void {
    this.selectedCities.update((filters) => ({ ...filters, departureCity }));
  }

  setArrivalCity(arrivalCity: string): void {
    this.selectedCities.update((filters) => ({ ...filters, arrivalCity }));
  }

  resetFilters(): void {
    this.selectedCities.set(emptyFilters);
  }

  load(): void {
    if (this.loading()) {
      return;
    }

    this.state.set({ status: 'loading' });
    this.http
      .get<TripResponse[]>(`${environment.apiBaseUrl}/trajets`)
      .pipe(
        map((response) =>
          response.map(({ driverName, vehicleBrand, vehicleModel, ...trip }): Trip => ({
            ...trip,
            driver: { name: driverName },
            vehicle: { brand: vehicleBrand, model: vehicleModel },
          })),
        ),
        takeUntilDestroyed(this.destroyRef),
      )
      .subscribe({
        next: (trips) => this.state.set({ status: 'success', trips }),
        error: () =>
          this.state.set({
            status: 'error',
            message: 'We couldn’t load the trips. Please try again.',
          }),
      });
  }
}
