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

@Injectable({ providedIn: 'root' })
export class TripService {
  private readonly http = inject(HttpClient);
  private readonly destroyRef = inject(DestroyRef);
  private readonly state = signal<TripListState>({ status: 'idle' });

  readonly loading = computed(() => this.state().status === 'loading');
  readonly error = computed(() => {
    const state = this.state();
    return state.status === 'error' ? state.message : null;
  });
  readonly trips = computed(() => {
    const state = this.state();
    return state.status === 'success' ? state.trips : [];
  });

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
