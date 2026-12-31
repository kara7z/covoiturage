import type { Driver } from './driver.model';
import type { StopPoint } from './stop-point.model';
import type { Vehicle } from './vehicle.model';

export type TripStatus = 'PUBLISHED' | 'FULL' | 'COMPLETED' | 'CANCELLED';

export interface Trip {
  id: number;
  departureCity: string;
  arrivalCity: string;
  departureDate: string;
  price: number;
  remainingSeats: number;
  status: TripStatus;
  stopPoints: StopPoint[];
  driver: Driver;
  vehicle: Vehicle;
}
