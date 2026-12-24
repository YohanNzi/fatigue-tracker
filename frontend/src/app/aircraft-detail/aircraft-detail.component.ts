import { CommonModule } from '@angular/common';
import { Component, Input, OnDestroy, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatIconModule } from '@angular/material/icon';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { Subscription } from 'rxjs';

import { FatigueApiService } from '../services/fatigue-api.service';
import { AircraftResponse, FatigueStatusResponse, FlightReadingResponse } from '../models/fatigue.models';

/**
 * Détail appareil : caractéristiques + état de fatigue + relevés de vol paginés
 * côté serveur (le back renvoie une page à la fois via {@code PagedModel} ; le
 * {@code MatPaginator} pilote directement les appels API).
 * <p>
 * Piloté par l'entrée {@code id} : alimentée automatiquement depuis le paramètre de
 * route {@code /aircraft/:id} (via {@code withComponentInputBinding}) en page dédiée,
 * ou liée en {@code [id]} quand le composant est <b>embarqué</b> sous la vue Flotte
 * (dashboard master-détail sur une seule page). {@code embedded} masque alors le
 * lien « retour ».
 */
@Component({
    selector: 'app-aircraft-detail',
    imports: [
        CommonModule,
        RouterLink,
        MatTableModule,
        MatPaginatorModule,
        MatCardModule,
        MatChipsModule,
        MatIconModule,
        MatButtonModule,
        MatProgressBarModule
    ],
    templateUrl: './aircraft-detail.component.html',
    styleUrl: './aircraft-detail.component.scss'
})
export class AircraftDetailComponent implements OnDestroy {
  private readonly api = inject(FatigueApiService);

  /** Requêtes en cours, annulées au changement d'appareil ou de page : une réponse tardive n'écrase rien. */
  private aircraftRequests = new Subscription();
  private readingsRequest?: Subscription;

  @Input() embedded = false;

  aircraftId!: number;

  readonly aircraft = signal<AircraftResponse | null>(null);
  readonly fatigue = signal<FatigueStatusResponse | null>(null);
  readonly readings = signal<FlightReadingResponse[]>([]);
  readonly totalReadings = signal(0);
  readonly pageSize = signal(5);
  readonly pageIndex = signal(0);
  readonly loadingReadings = signal(true);
  /** Erreurs séparées : l'appareil introuvable n'a pas la même issue qu'un échec de relevés. */
  readonly aircraftError = signal<string | null>(null);
  readonly readingsError = signal<string | null>(null);

  readonly displayedColumns = ['recordedAt', 'cycles', 'maxLoadFactor', 'flightHours'];

  /** Lié au paramètre de route :id (page dédiée) ou en [id] (embarqué sous la Flotte). */
  @Input()
  set id(value: string | number | undefined) {
    const parsed = Number(value);
    if (value === undefined || value === null || Number.isNaN(parsed) || parsed === this.aircraftId) {
      return;
    }
    this.aircraftId = parsed;
    this.pageIndex.set(0);
    this.loadAll();
  }

  ngOnDestroy(): void {
    this.aircraftRequests.unsubscribe();
    this.readingsRequest?.unsubscribe();
  }

  private loadAll(): void {
    this.aircraftRequests.unsubscribe();
    this.aircraftRequests = new Subscription();
    this.aircraftError.set(null);
    this.aircraft.set(null);
    this.fatigue.set(null);
    this.aircraftRequests.add(
      this.api.getAircraft(this.aircraftId).subscribe({
        next: (aircraft) => this.aircraft.set(aircraft),
        error: (err) =>
          this.aircraftError.set(
            err.status === 404
              ? 'Cet appareil est introuvable : il a peut-être été retiré de la flotte. Choisissez-en un autre dans la liste.'
              : 'Impossible de charger cet appareil : serveur injoignable. Réessayez dans quelques secondes.'
          )
      })
    );
    this.aircraftRequests.add(
      this.api.getAircraftFatigue(this.aircraftId).subscribe({
        next: (fatigue) => this.fatigue.set(fatigue),
        error: () => this.fatigue.set(null)
      })
    );
    this.loadReadings();
  }

  loadReadings(): void {
    this.loadingReadings.set(true);
    this.readingsError.set(null);
    this.readingsRequest?.unsubscribe();
    this.readingsRequest = this.api.getReadings(this.aircraftId, this.pageIndex(), this.pageSize()).subscribe({
      next: (page) => {
        this.readings.set(page.content);
        this.totalReadings.set(page.page.totalElements);
        this.loadingReadings.set(false);
      },
      error: (err) => {
        console.error('Chargement des relevés échoué', err);
        this.readings.set([]);
        this.readingsError.set('Impossible de charger les relevés : serveur injoignable.');
        this.loadingReadings.set(false);
      }
    });
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.loadReadings();
  }
}
