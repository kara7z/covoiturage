import { Pipe, PipeTransform } from '@angular/core';
import { TripStatus } from './trip.models';

const statusLabels: Record<TripStatus, string> = {
  PUBLISHED: 'Available',
  FULL: 'COMPLET',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
};

@Pipe({ name: 'tripStatusLabel' })
export class TripStatusLabel implements PipeTransform {
  transform(status: TripStatus): string {
    return statusLabels[status];
  }
}
