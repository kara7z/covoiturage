import { Component } from '@angular/core';
import { TripList } from './features/trips/components/trip-list/trip-list';
import { Header } from './shared/components/header/header';

@Component({
  imports: [Header, TripList],
  selector: 'app-root',
  templateUrl: './app.html',
})
export class App {}
