import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideTransloco } from '@jsverse/transloco';
import { of } from 'rxjs';
import { describe, expect, it } from 'vitest';
import CommitteePage from './committee.page';

describe('committee page', () => {
  it('shows the committee, finds a resident and gives them a tag', () => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
        provideTransloco({ config: { availableLangs: ['en'], defaultLang: 'en' }, loader: class { getTranslation() { return of({}); } } }),
      ],
    });
    const http = TestBed.inject(HttpTestingController);
    const f = TestBed.createComponent(CommitteePage);
    f.detectChanges();
    http.expectOne((r) => r.params.get('role') === 'RESIDENT').flush([
      { id: 7, name: 'Asha Patil', committeeTitle: 'SECRETARY' },
      { id: 8, name: 'Rohan Shah', committeeTitle: null },
    ]);
    f.detectChanges();
    const el = f.nativeElement as HTMLElement;
    expect(el.textContent).toContain('Asha Patil');
    expect(el.querySelector('.tag')!.getAttribute('data-title')).toBe('SECRETARY');
    expect(el.textContent).not.toContain('Rohan Shah');

    const find = el.querySelector('input')!;
    find.value = 'rohan';
    find.dispatchEvent(new Event('input'));
    f.detectChanges();
    el.querySelector<HTMLButtonElement>('.person')!.click();
    f.detectChanges();
    http.expectOne((r) => r.params.get('memberId') === '8').flush([]);
    [...el.querySelectorAll('button')].find((b) => b.textContent!.includes('committeeTitle.CHAIRMAN'))!.click();
    const put = http.expectOne((r) => r.method === 'PUT' && r.url.endsWith('/users/8/committee'));
    expect(put.request.body).toEqual({ title: 'CHAIRMAN' });
    put.flush({ id: 8, name: 'Rohan Shah', committeeTitle: 'CHAIRMAN' });
    f.detectChanges();
    expect(el.querySelector('.tag')!.getAttribute('data-title')).toBe('CHAIRMAN');
  });
});
