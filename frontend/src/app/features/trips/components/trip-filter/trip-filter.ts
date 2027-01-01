import { Component, input, output } from '@angular/core';

@Component({
  selector: 'app-trip-filter',
  templateUrl: './trip-filter.html',
  styleUrl: './trip-filter.css',
})
export class TripFilter {
  readonly cities = input.required<readonly string[]>();
  readonly departureCity = input.required<string>();
  readonly arrivalCity = input.required<string>();

  readonly departureCityChange = output<string>();
  readonly arrivalCityChange = output<string>();
  readonly resetFilters = output<void>();
}
