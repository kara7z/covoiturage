import { Component } from '@angular/core';
import { TripList } from './trips/trip-list';

@Component({
  imports: [TripList],
  selector: 'app-root',
  styleUrl: './app.css',
  templateUrl: './app.html',
})
export class App {}
