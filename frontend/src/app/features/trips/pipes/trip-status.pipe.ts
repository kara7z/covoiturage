import { Pipe, PipeTransform } from '@angular/core';
import type { TripStatus } from '../../../core/models/trip.model';

const statusLabels: Record<TripStatus, string> = {
  PUBLISHED: 'Available',
  FULL: 'COMPLET',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
};

@Pipe({ name: 'tripStatus' })
export class TripStatusPipe implements PipeTransform {
  transform(status: TripStatus): string {
    return statusLabels[status];
  }
}
