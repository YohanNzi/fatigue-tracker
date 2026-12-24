import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { provideRouter } from '@angular/router';

import { AircraftDetailComponent } from './aircraft-detail.component';

describe('AircraftDetailComponent', () => {
  let fixture: ComponentFixture<AircraftDetailComponent>;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AircraftDetailComponent],
      providers: [provideRouter([]), provideNoopAnimations(), provideHttpClient(), provideHttpClientTesting()]
    });
    fixture = TestBed.createComponent(AircraftDetailComponent);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  function select(id: number) {
    fixture.componentRef.setInput('id', id);
    fixture.detectChanges();
    return {
      aircraft: http.expectOne(`/api/aircraft/${id}`),
      fatigue: http.expectOne(`/api/aircraft/${id}/fatigue`),
      readings: readingsRequest(id, 0)
    };
  }

  function readingsRequest(id: number, page: number): TestRequest {
    return http.expectOne((r) => r.url === `/api/aircraft/${id}/readings` && r.params.get('page') === `${page}`);
  }

  /** Répond comme un serveur lent ; sans effet si la requête a été annulée. */
  function respond(request: TestRequest, body: object): void {
    if (!request.cancelled) {
      request.flush(body);
    }
  }

  const aircraft = (id: number) => ({ id, registration: `F-${id}`, model: 'Rafale', flightHours: 10 });
  const fatigue = (id: number) => ({
    aircraftId: id, fatigueIndex: id, readingsCount: 1, computedAt: null, maintenanceAlert: false, computed: true
  });
  const readings = (id: number) => ({
    content: [{ id, aircraftId: id, recordedAt: '2026-12-01T10:00:00Z', cycles: 1, maxLoadFactor: 2, flightHours: 1 }],
    page: { size: 5, number: 0, totalElements: 20, totalPages: 4 }
  });

  it('garde le second appareil affiché quand les réponses du premier arrivent en retard', () => {
    const first = select(1);
    const second = select(2);
    respond(second.aircraft, aircraft(2));
    respond(second.fatigue, fatigue(2));
    respond(second.readings, readings(2));

    respond(first.aircraft, aircraft(1));
    respond(first.fatigue, fatigue(1));
    respond(first.readings, readings(1));

    const component = fixture.componentInstance;
    expect(component.aircraft()?.registration).toBe('F-2');
    expect(component.fatigue()?.aircraftId).toBe(2);
    expect(component.readings()[0].aircraftId).toBe(2);
  });

  it('garde la dernière page demandée quand la précédente arrive en retard', () => {
    const { aircraft: a, fatigue: f, readings: firstPage } = select(1);
    respond(a, aircraft(1));
    respond(f, fatigue(1));

    fixture.componentInstance.onPage({ pageIndex: 1, pageSize: 5, length: 20 });
    respond(readingsRequest(1, 1), { ...readings(1), content: [{ ...readings(1).content[0], id: 101 }] });
    respond(firstPage, readings(1));

    expect(fixture.componentInstance.readings()[0].id).toBe(101);
  });
});
