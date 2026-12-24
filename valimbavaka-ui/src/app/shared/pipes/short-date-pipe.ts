import { Pipe, PipeTransform } from '@angular/core';
import { formatDay } from '../utils/format-date';

/** Date `JJ/MM/AAAA` d'une date ISO `AAAA-MM-JJ`. */
@Pipe({ name: 'shortDate' })
export class ShortDatePipe implements PipeTransform {
  transform(isoDate: string): string {
    return formatDay(isoDate);
  }
}
