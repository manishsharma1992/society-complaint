import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { expect, it } from 'vitest';
import { StaffStars } from '../../shared/staff-stars';
import { RateWork } from './rate-work';

it('sends the chosen stars, shows them, and refreshes the average beside the name', () => {
  TestBed.configureTestingModule({
    providers: [
      provideHttpClient(),
      provideHttpClientTesting(),
      provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
    ],
  });
  const http = TestBed.inject(HttpTestingController);
  const name = TestBed.createComponent(StaffStars);
  name.componentRef.setInput('userId', 3);
  const f = TestBed.createComponent(RateWork); // the last one created stays in the document, which submitting needs
  f.componentRef.setInput('complaintId', 7);
  f.componentRef.setInput('mine', true);
  f.detectChanges();
  name.detectChanges();
  const el = f.nativeElement as HTMLElement;
  http.expectOne((r) => r.url.endsWith('/staff-ratings')).flush([]);
  http.expectOne((r) => r.url.endsWith('/complaints/7/rating')).flush({ stars: null, comment: null, ratedAt: null, mayRate: true });
  f.detectChanges();
  name.detectChanges();
  expect(name.nativeElement.textContent).toBe('');

  const send = el.querySelector<HTMLButtonElement>('button[type=submit]')!;
  expect(send.disabled).toBe(true);
  el.querySelectorAll<HTMLInputElement>('input[type=radio]')[3].click();
  f.detectChanges();
  send.click();
  const put = http.expectOne((r) => r.method === 'PUT');
  expect(put.request.body).toEqual({ stars: 4, comment: null });
  put.flush({ stars: 4, comment: null, ratedAt: '2026-12-24T06:00:00Z', mayRate: true });
  http.expectOne((r) => r.url.endsWith('/staff-ratings')).flush([{ staffId: 3, averageStars: 4.4444, ratings: 9 }]);
  f.detectChanges();
  name.detectChanges();

  expect(el.textContent).toContain('★★★★☆');
  expect(el.querySelector('form')).toBeNull();
  expect(name.nativeElement.textContent).toContain('★ 4.4 (9)');
  http.verify();
});
