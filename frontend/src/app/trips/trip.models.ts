export type TripStatus = 'PUBLISHED' | 'FULL' | 'COMPLETED' | 'CANCELLED';

export interface PointArret {
  id: number;
  tripId: number;
  city: string;
  stopOrder: number;
  passingTime: string;
  priceFromDeparture: number;
}

export interface Conducteur {
  name: string;
}

export interface Vehicule {
  brand: string;
  model: string;
}

export interface Trajet {
  id: number;
  departureCity: string;
  arrivalCity: string;
  departureDate: string;
  price: number;
  remainingSeats: number;
  status: TripStatus;
  stopPoints: PointArret[];
  driver: Conducteur;
  vehicle: Vehicule;
}
