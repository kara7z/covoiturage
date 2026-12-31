import { DatePipe, DecimalPipe, NgClass } from '@angular/common';
import { Component, input } from '@angular/core';
import type { Trip } from '../../../../core/models/trip.model';
import { TripStatusPipe } from '../../pipes/trip-status.pipe';

@Component({
  selector: 'app-trip-card',
  imports: [DatePipe, DecimalPipe, NgClass, TripStatusPipe],
  templateUrl: './trip-card.html',
  styleUrl: './trip-card.css',
})
export class TripCard {
  readonly trip = input.required<Trip>();
}
