import { DatePipe, DecimalPipe, NgClass } from '@angular/common';
import { Component, input } from '@angular/core';
import { Trajet } from './trip.models';
import { TripStatusLabel } from './trip-status-label';

@Component({
  selector: 'app-trip-card',
  imports: [DatePipe, DecimalPipe, NgClass, TripStatusLabel],
  templateUrl: './trip-card.html',
  styleUrl: './trip-card.css',
})
export class TripCard {
  readonly trip = input.required<Trajet>();
}
