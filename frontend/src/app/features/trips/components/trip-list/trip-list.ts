import { Component, inject, OnInit } from '@angular/core';
import { TripService } from '../../../../core/services/trip.service';
import { TripCard } from '../trip-card/trip-card';

@Component({
  selector: 'app-trip-list',
  imports: [TripCard],
  templateUrl: './trip-list.html',
  styleUrl: './trip-list.css',
})
export class TripList implements OnInit {
  protected readonly tripService = inject(TripService);

  ngOnInit(): void {
    this.tripService.load();
  }
}
